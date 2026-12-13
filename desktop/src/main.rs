#![cfg_attr(all(windows, not(debug_assertions)), windows_subsystem = "windows")]

mod config;
mod store;
mod tunnel;

use slint::{ComponentHandle, ModelRc, SharedString, VecModel};
use std::collections::VecDeque;
use std::sync::mpsc::Sender;
use std::sync::{Arc, Mutex};
use std::time::Instant;
use tunnel::{Cmd, Event, State, Stats};

slint::include_modules!();

const GIB: f64 = 1024.0 * 1024.0 * 1024.0;
const HISTORY: usize = 60;

struct AppState {
    data: store::Data,
    tx: Sender<Cmd>,
    state: State,
    active_id: Option<String>,
    connected_at: Option<Instant>,
    last: Stats,
    down_bps: u64,
    up_bps: u64,
    down_hist: VecDeque<u64>,
    up_hist: VecDeque<u64>,
    edit_id: Option<String>,
    toast_gen: u32,
    unsaved_ticks: u32,
}

type Shared = Arc<Mutex<AppState>>;

// ───────────────────────── formatting ─────────────────────────

fn fmt_bytes(b: u64) -> String {
    const U: [&str; 5] = ["B", "KB", "MB", "GB", "TB"];
    let mut v = b as f64;
    let mut i = 0;
    while v >= 1024.0 && i < U.len() - 1 {
        v /= 1024.0;
        i += 1;
    }
    if i == 0 {
        format!("{} {}", b, U[0])
    } else {
        format!("{:.2} {}", v, U[i])
    }
}

fn fmt_speed(bps: u64) -> String {
    format!("{}/s", fmt_bytes(bps))
}

fn fmt_clock(secs: u64) -> String {
    format!("{:02} : {:02} : {:02}", secs / 3600, (secs % 3600) / 60, secs % 60)
}

/// Builds SVG path data (viewbox 300×100) for a speed history.
fn spark(h: &VecDeque<u64>, max: u64, close: bool) -> String {
    if h.len() < 2 {
        return "M 0 100".into();
    }
    let max = max.max(1) as f64;
    let step = 300.0 / (HISTORY as f64 - 1.0);
    let offset = (HISTORY - h.len()) as f64 * step;
    let mut s = String::new();
    for (i, v) in h.iter().enumerate() {
        let x = offset + i as f64 * step;
        let y = 100.0 - (*v as f64 / max) * 82.0 - 8.0;
        s.push_str(if i == 0 { "M " } else { " L " });
        s.push_str(&format!("{x:.1} {y:.1}"));
    }
    if close {
        s.push_str(&format!(" L 300 100 L {offset:.1} 100 Z"));
    }
    s
}

// ───────────────────────── UI sync ─────────────────────────

fn selected(s: &AppState) -> Option<&store::Tunnel> {
    let id = s.data.selected.as_deref();
    s.data
        .tunnels
        .iter()
        .find(|t| Some(t.id.as_str()) == id)
        .or_else(|| s.data.tunnels.first())
}

fn refresh(ui: &App, s: &AppState) {
    let connected = s.state == State::Connected;
    ui.set_status(match s.state {
        State::Disconnected => 0,
        State::Connecting => 1,
        State::Connected => 2,
        State::Disconnecting => 3,
    });
    ui.set_status_text(
        match s.state {
            State::Disconnected => "Disconnected",
            State::Connecting => "Connecting…",
            State::Connected => "Connected",
            State::Disconnecting => "Disconnecting…",
        }
        .into(),
    );
    let secs = s.connected_at.filter(|_| connected).map(|t| t.elapsed().as_secs()).unwrap_or(0);
    ui.set_timer_text(fmt_clock(secs).into());
    ui.set_down_text(fmt_speed(s.down_bps).into());
    ui.set_up_text(fmt_speed(s.up_bps).into());
    let max = s.down_hist.iter().chain(s.up_hist.iter()).copied().max().unwrap_or(1);
    ui.set_spark_line(spark(&s.down_hist, max, false).into());
    ui.set_spark_fill(spark(&s.down_hist, max, true).into());
    ui.set_spark_up(spark(&s.up_hist, max, false).into());

    let sel = selected(s);
    ui.set_has_selected(sel.is_some());
    ui.set_selected_name(sel.map(|t| t.name.clone()).unwrap_or_default().into());
    ui.set_endpoint(sel.and_then(|t| config::endpoint_of(&t.conf)).unwrap_or_default().into());
    if let Some(t) = sel {
        let has_quota = t.quota_bytes > 0;
        ui.set_has_quota(has_quota);
        let frac = if has_quota { (t.used_bytes as f64 / t.quota_bytes as f64).clamp(0.0, 1.0) } else { 0.0 };
        ui.set_quota_frac(frac as f32);
        ui.set_quota_level(if frac >= 1.0 { 2 } else if frac >= 0.8 { 1 } else { 0 });
        ui.set_quota_text(
            if !has_quota {
                format!("Used so far: {}", fmt_bytes(t.used_bytes))
            } else if t.used_bytes >= t.quota_bytes {
                "Volume limit reached".to_string()
            } else {
                format!(
                    "{} left of {}",
                    fmt_bytes(t.quota_bytes - t.used_bytes),
                    fmt_bytes(t.quota_bytes)
                )
            }
            .into(),
        );
        let today = s.data.usage.get(&store::today()).copied().unwrap_or([0, 0]);
        ui.set_today_text(format!("Today: {}", fmt_bytes(today[0] + today[1])).into());
    }

    let items: Vec<ConfigItem> = s
        .data
        .tunnels
        .iter()
        .map(|t| {
            let mut sub = config::endpoint_of(&t.conf).unwrap_or_default();
            if t.quota_bytes > 0 {
                if !sub.is_empty() {
                    sub.push_str(" · ");
                }
                sub.push_str(&fmt_bytes(t.quota_bytes.saturating_sub(t.used_bytes)));
                sub.push_str(" left");
            }
            ConfigItem {
                id: t.id.as_str().into(),
                name: t.name.as_str().into(),
                sub: sub.into(),
                selected: Some(t.id.as_str()) == sel.map(|x| x.id.as_str()),
                active: connected && s.active_id.as_deref() == Some(t.id.as_str()),
            }
        })
        .collect();
    ui.set_configs(ModelRc::new(VecModel::from(items)));

    // Usage page.
    let days = store::last_days(7);
    let totals: Vec<u64> = days
        .iter()
        .map(|(k, _)| s.data.usage.get(k).map(|u| u[0] + u[1]).unwrap_or(0))
        .collect();
    let peak = totals.iter().copied().max().unwrap_or(0).max(1);
    let n = days.len();
    let bars: Vec<DayBar> = days
        .iter()
        .enumerate()
        .map(|(i, (_, name))| DayBar {
            label: (*name).into(),
            frac: totals[i] as f32 / peak as f32,
            today: i + 1 == n,
        })
        .collect();
    ui.set_bars(ModelRc::new(VecModel::from(bars)));
    let rows: Vec<DayRow> = days
        .iter()
        .enumerate()
        .rev()
        .map(|(i, (k, _))| DayRow { label: k.as_str().into(), total: fmt_bytes(totals[i]).into() })
        .collect();
    ui.set_rows(ModelRc::new(VecModel::from(rows)));
    let today = s.data.usage.get(&store::today()).copied().unwrap_or([0, 0]);
    ui.set_usage_today(fmt_bytes(today[0] + today[1]).into());
    ui.set_usage_down(fmt_bytes(today[0]).into());
    ui.set_usage_up(fmt_bytes(today[1]).into());
}

fn toast(ui: &App, st: &Shared, msg: impl Into<SharedString>) {
    ui.set_toast(msg.into());
    let gen = {
        let mut s = st.lock().unwrap();
        s.toast_gen = s.toast_gen.wrapping_add(1);
        s.toast_gen
    };
    let w = ui.as_weak();
    let st = st.clone();
    slint::Timer::single_shot(std::time::Duration::from_millis(3500), move || {
        if st.lock().unwrap().toast_gen == gen {
            if let Some(ui) = w.upgrade() {
                ui.set_toast("".into());
            }
        }
    });
}

// ───────────────────────── backend events ─────────────────────────

fn on_event(ui: &App, st: &Shared, ev: Event) {
    match ev {
        Event::State(state) => {
            {
                let mut s = st.lock().unwrap();
                s.state = state;
                match state {
                    State::Connected => {
                        s.connected_at = Some(Instant::now());
                        s.last = Stats::default();
                    }
                    State::Disconnected => {
                        s.connected_at = None;
                        s.active_id = None;
                        s.down_bps = 0;
                        s.up_bps = 0;
                        s.down_hist.clear();
                        s.up_hist.clear();
                        store::save(&s.data);
                    }
                    _ => {}
                }
            }
            refresh(ui, &st.lock().unwrap());
        }
        Event::Stats(now) => {
            let mut limit_hit = false;
            {
                let mut s = st.lock().unwrap();
                let drx = now.rx.saturating_sub(s.last.rx);
                let dtx = now.tx.saturating_sub(s.last.tx);
                s.last = now;
                s.down_bps = drx;
                s.up_bps = dtx;
                s.down_hist.push_back(drx);
                s.up_hist.push_back(dtx);
                while s.down_hist.len() > HISTORY {
                    s.down_hist.pop_front();
                    s.up_hist.pop_front();
                }
                let u = s.data.usage.entry(store::today()).or_insert([0, 0]);
                u[0] += drx;
                u[1] += dtx;
                if let Some(id) = s.active_id.clone() {
                    if let Some(t) = s.data.tunnels.iter_mut().find(|t| t.id == id) {
                        t.used_bytes += drx + dtx;
                        limit_hit = t.quota_bytes > 0 && t.used_bytes >= t.quota_bytes;
                    }
                }
                s.unsaved_ticks += 1;
                if s.unsaved_ticks >= 15 {
                    s.unsaved_ticks = 0;
                    store::save(&s.data);
                }
                if limit_hit {
                    let _ = s.tx.send(Cmd::Disconnect);
                }
            }
            refresh(ui, &st.lock().unwrap());
            if limit_hit {
                toast(ui, st, "Volume limit reached — disconnected.");
            }
        }
        Event::Error(msg) => toast(ui, st, msg),
    }
}

// ───────────────────────── actions ─────────────────────────

fn new_id() -> String {
    let n = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_nanos())
        .unwrap_or(0);
    format!("{n:x}")
}

fn add_config(ui: &App, st: &Shared, name: String, text: String) -> bool {
    match config::parse(&text) {
        Err(e) => {
            toast(ui, st, format!("Invalid config: {e}"));
            false
        }
        Ok(_) => {
            {
                let mut s = st.lock().unwrap();
                let id = new_id();
                s.data.tunnels.push(store::Tunnel {
                    id: id.clone(),
                    name: if name.trim().is_empty() { "Config".into() } else { name },
                    conf: text,
                    ..Default::default()
                });
                s.data.selected = Some(id);
                store::save(&s.data);
            }
            refresh(ui, &st.lock().unwrap());
            true
        }
    }
}

fn import_file(ui: &App, st: &Shared) {
    let Some(path) = rfd::FileDialog::new().add_filter("WireGuard config", &["conf", "txt"]).pick_file() else {
        return;
    };
    match std::fs::read_to_string(&path) {
        Ok(text) => {
            let name = path.file_stem().map(|s| s.to_string_lossy().to_string()).unwrap_or_default();
            if add_config(ui, st, name, text) {
                ui.set_page(1);
            }
        }
        Err(e) => toast(ui, st, format!("Cannot read file: {e}")),
    }
}

fn toggle(ui: &App, st: &Shared) {
    let state = st.lock().unwrap().state;
    match state {
        State::Connected => {
            let _ = st.lock().unwrap().tx.send(Cmd::Disconnect);
        }
        State::Disconnected => {
            let (cfg, id) = {
                let s = st.lock().unwrap();
                let Some(t) = selected(&s) else { return };
                if t.quota_bytes > 0 && t.used_bytes >= t.quota_bytes {
                    drop(s);
                    toast(ui, st, "Volume limit reached for this config.");
                    return;
                }
                (config::parse(&t.conf), t.id.clone())
            };
            match cfg {
                Ok(c) => {
                    let mut s = st.lock().unwrap();
                    s.active_id = Some(id);
                    let _ = s.tx.send(Cmd::Connect(Box::new(c)));
                }
                Err(e) => toast(ui, st, format!("Invalid config: {e}")),
            }
        }
        _ => {}
    }
}

fn open_folder() {
    let dir = store::dir();
    #[cfg(windows)]
    let _ = std::process::Command::new("explorer").arg(dir).spawn();
    #[cfg(not(windows))]
    let _ = std::process::Command::new("xdg-open").arg(dir).spawn();
}

#[cfg(windows)]
fn ensure_admin() {
    if is_elevated::is_elevated() {
        return;
    }
    if let Ok(exe) = std::env::current_exe() {
        // Triggers the UAC prompt; the elevated copy takes over.
        let _ = runas::Command::new(exe).gui(true).status();
    }
    std::process::exit(0);
}

fn main() -> Result<(), slint::PlatformError> {
    #[cfg(windows)]
    ensure_admin();

    let ui = App::new()?;
    let data = store::load();
    let theme = match data.theme.as_str() {
        "system" => 0,
        "light" => 1,
        _ => 2,
    };
    ui.global::<Pal>().set_theme_mode(theme);
    ui.set_version(env!("CARGO_PKG_VERSION").into());

    // The state needs the command sender, the sender needs the event callback
    // (which needs the state), so start with a dummy channel and swap it in.
    let (dummy_tx, _dummy_rx) = std::sync::mpsc::channel::<Cmd>();
    let st: Shared = Arc::new(Mutex::new(AppState {
        data,
        tx: dummy_tx,
        state: State::Disconnected,
        active_id: None,
        connected_at: None,
        last: Stats::default(),
        down_bps: 0,
        up_bps: 0,
        down_hist: VecDeque::new(),
        up_hist: VecDeque::new(),
        edit_id: None,
        toast_gen: 0,
        unsaved_ticks: 0,
    }));

    let (tx, handle) = {
        let w = ui.as_weak();
        let st2 = st.clone();
        tunnel::spawn(move |ev| {
            let st3 = st2.clone();
            let _ = w.upgrade_in_event_loop(move |ui| on_event(&ui, &st3, ev));
        })
    };
    st.lock().unwrap().tx = tx.clone();
    refresh(&ui, &st.lock().unwrap());

    ui.on_toggle({
        let (w, st) = (ui.as_weak(), st.clone());
        move || toggle(&w.unwrap(), &st)
    });
    ui.on_select({
        let (w, st) = (ui.as_weak(), st.clone());
        move |id| {
            let ui = w.unwrap();
            if st.lock().unwrap().state != State::Disconnected {
                toast(&ui, &st, "Disconnect first to switch config.");
                ui.set_page(0);
                return;
            }
            st.lock().unwrap().data.selected = Some(id.to_string());
            store::save(&st.lock().unwrap().data);
            refresh(&ui, &st.lock().unwrap());
        }
    });
    ui.on_open_edit({
        let (w, st) = (ui.as_weak(), st.clone());
        move |id| {
            let ui = w.unwrap();
            let mut s = st.lock().unwrap();
            let Some(t) = s.data.tunnels.iter().find(|t| t.id == id.as_str()).cloned() else { return };
            s.edit_id = Some(t.id.clone());
            ui.set_edit_name(t.name.as_str().into());
            let gb = t.quota_bytes as f64 / GIB;
            ui.set_edit_quota(if t.quota_bytes == 0 { "".into() } else { format!("{}", (gb * 100.0).round() / 100.0).into() });
            ui.set_page(4);
        }
    });
    ui.on_save_edit({
        let (w, st) = (ui.as_weak(), st.clone());
        move || {
            let ui = w.unwrap();
            let name = ui.get_edit_name().to_string();
            let quota_txt = ui.get_edit_quota().to_string();
            let quota: f64 = if quota_txt.trim().is_empty() { 0.0 } else { quota_txt.trim().replace(',', ".").parse().unwrap_or(-1.0) };
            if quota < 0.0 {
                toast(&ui, &st, "Volume limit must be a number.");
                return;
            }
            {
                let mut s = st.lock().unwrap();
                let id = s.edit_id.clone();
                if let Some(t) = s.data.tunnels.iter_mut().find(|t| Some(&t.id) == id.as_ref()) {
                    if !name.trim().is_empty() {
                        t.name = name.trim().to_string();
                    }
                    t.quota_bytes = (quota * GIB) as u64;
                }
                store::save(&s.data);
            }
            refresh(&ui, &st.lock().unwrap());
            ui.set_page(1);
        }
    });
    ui.on_delete_edit({
        let (w, st) = (ui.as_weak(), st.clone());
        move || {
            let ui = w.unwrap();
            {
                let mut s = st.lock().unwrap();
                let Some(id) = s.edit_id.clone() else { return };
                if s.state != State::Disconnected && s.active_id.as_deref() == Some(id.as_str()) {
                    drop(s);
                    toast(&ui, &st, "Disconnect before deleting this config.");
                    return;
                }
                s.data.tunnels.retain(|t| t.id != id);
                if s.data.selected.as_deref() == Some(id.as_str()) {
                    s.data.selected = None;
                }
                store::save(&s.data);
            }
            refresh(&ui, &st.lock().unwrap());
            ui.set_page(1);
        }
    });
    ui.on_reset_usage({
        let (w, st) = (ui.as_weak(), st.clone());
        move || {
            let ui = w.unwrap();
            {
                let mut s = st.lock().unwrap();
                let id = s.edit_id.clone();
                if let Some(t) = s.data.tunnels.iter_mut().find(|t| Some(&t.id) == id.as_ref()) {
                    t.used_bytes = 0;
                }
                store::save(&s.data);
            }
            refresh(&ui, &st.lock().unwrap());
            toast(&ui, &st, "Used volume reset.");
        }
    });
    ui.on_import_file({
        let (w, st) = (ui.as_weak(), st.clone());
        move || import_file(&w.unwrap(), &st)
    });
    ui.on_submit_paste({
        let (w, st) = (ui.as_weak(), st.clone());
        move || {
            let ui = w.unwrap();
            let text = ui.get_paste_text().to_string();
            if add_config(&ui, &st, "Pasted config".into(), text) {
                ui.set_paste_text("".into());
                ui.set_page(1);
            }
        }
    });
    ui.on_theme_changed({
        let st = st.clone();
        move |i| {
            let mut s = st.lock().unwrap();
            s.data.theme = ["system", "light", "dark"][(i.clamp(0, 2)) as usize].to_string();
            store::save(&s.data);
        }
    });
    ui.on_open_folder(open_folder);

    // Tick the clock every second even between stats events.
    let clock = slint::Timer::default();
    clock.start(slint::TimerMode::Repeated, std::time::Duration::from_secs(1), {
        let (w, st) = (ui.as_weak(), st.clone());
        move || {
            if let Some(ui) = w.upgrade() {
                let s = st.lock().unwrap();
                if s.state == State::Connected {
                    let secs = s.connected_at.map(|t| t.elapsed().as_secs()).unwrap_or(0);
                    ui.set_timer_text(fmt_clock(secs).into());
                }
            }
        }
    });

    // Disconnect cleanly (adapter removed) before the window closes.
    ui.window().on_close_requested({
        let st = st.clone();
        let mut handle = Some(handle);
        move || {
            let _ = tx.send(Cmd::Quit);
            if let Some(h) = handle.take() {
                let _ = h.join();
            }
            store::save(&st.lock().unwrap().data);
            slint::CloseRequestResponse::HideWindow
        }
    });

    ui.run()
}
