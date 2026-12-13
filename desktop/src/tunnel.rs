//! Tunnel backend. On Windows it drives the official WireGuard NT driver
//! (wireguard.dll, embedded in the exe); on other OSes a harmless simulator
//! is used so the UI can be developed and tested anywhere.

use crate::config::ParsedConfig;
use std::sync::mpsc::{self, Receiver, RecvTimeoutError, Sender};
use std::time::Duration;

#[derive(Clone, Copy, PartialEq, Eq, Debug)]
pub enum State {
    Disconnected,
    Connecting,
    Connected,
    Disconnecting,
}

#[derive(Clone, Copy, Default, Debug)]
pub struct Stats {
    pub rx: u64,
    pub tx: u64,
    #[allow(dead_code)]
    pub handshake: bool,
}

pub enum Cmd {
    Connect(Box<ParsedConfig>),
    Disconnect,
    Quit,
}

pub enum Event {
    State(State),
    Stats(Stats),
    Error(String),
}

/// Starts the backend thread. `emit` is called from that thread.
pub fn spawn(emit: impl Fn(Event) + Send + 'static) -> (Sender<Cmd>, std::thread::JoinHandle<()>) {
    let (tx, rx) = mpsc::channel::<Cmd>();
    let handle = std::thread::Builder::new()
        .name("tunnel".into())
        .spawn(move || run(rx, emit))
        .expect("spawn tunnel thread");
    (tx, handle)
}

fn run(rx: Receiver<Cmd>, emit: impl Fn(Event)) {
    let mut session: Option<imp::Session> = None;
    loop {
        let cmd = match rx.recv_timeout(Duration::from_secs(1)) {
            Ok(c) => Some(c),
            Err(RecvTimeoutError::Timeout) => None,
            Err(RecvTimeoutError::Disconnected) => break,
        };
        match cmd {
            Some(Cmd::Connect(cfg)) => {
                if session.is_some() {
                    continue;
                }
                emit(Event::State(State::Connecting));
                match imp::connect(&cfg) {
                    Ok(s) => {
                        session = Some(s);
                        emit(Event::State(State::Connected));
                    }
                    Err(e) => {
                        emit(Event::Error(e));
                        emit(Event::State(State::Disconnected));
                    }
                }
            }
            Some(Cmd::Disconnect) => {
                if let Some(s) = session.take() {
                    emit(Event::State(State::Disconnecting));
                    drop(s);
                }
                emit(Event::State(State::Disconnected));
            }
            Some(Cmd::Quit) => {
                drop(session.take());
                break;
            }
            None => {
                if let Some(s) = &session {
                    emit(Event::Stats(s.stats()));
                }
            }
        }
    }
}

#[cfg(windows)]
mod imp {
    use super::*;
    use std::os::windows::process::CommandExt;
    use std::process::{Command, Stdio};

    static DLL: &[u8] = include_bytes!("../assets/wireguard.dll");
    const IFACE: &str = "WgDesktop";
    const NO_WINDOW: u32 = 0x0800_0000;

    pub struct Session {
        adapter: wireguard_nt::Adapter,
    }

    fn netsh(args: &[&str]) {
        let _ = Command::new("netsh")
            .args(args)
            .creation_flags(NO_WINDOW)
            .stdin(Stdio::null())
            .stdout(Stdio::null())
            .stderr(Stdio::null())
            .status();
    }

    fn dll_path() -> Result<std::path::PathBuf, String> {
        let dir = crate::store::dir().join("bin");
        std::fs::create_dir_all(&dir).map_err(|e| e.to_string())?;
        let p = dir.join("wireguard.dll");
        let same = std::fs::metadata(&p).map(|m| m.len() == DLL.len() as u64).unwrap_or(false);
        if !same {
            std::fs::write(&p, DLL).map_err(|e| format!("cannot extract driver: {e}"))?;
        }
        Ok(p)
    }

    pub fn connect(cfg: &ParsedConfig) -> Result<Session, String> {
        let path = dll_path()?;
        let wg = unsafe { wireguard_nt::load_from_path(&path) }
            .map_err(|e| format!("cannot load wireguard.dll: {e}"))?;
        let adapter = match wireguard_nt::Adapter::open(&wg, IFACE) {
            Ok(a) => a,
            Err(_) => wireguard_nt::Adapter::create(&wg, "WireGuard", IFACE, None)
                .map_err(|e| format!("cannot create adapter (run as administrator): {e}"))?,
        };
        let iface = wireguard_nt::SetInterface {
            listen_port: cfg.listen_port,
            public_key: None,
            private_key: Some(cfg.private_key),
            peers: vec![wireguard_nt::SetPeer {
                public_key: Some(cfg.peer_public_key),
                preshared_key: cfg.preshared_key,
                keep_alive: cfg.keepalive,
                allowed_ips: cfg.allowed_ips.clone(),
                endpoint: cfg.endpoint,
            }],
        };
        adapter.set_config(&iface).map_err(|e| format!("set_config: {e}"))?;
        adapter
            .set_default_route(&cfg.addresses, &iface)
            .map_err(|e| format!("routes: {e}"))?;
        adapter.up().map_err(|e| format!("adapter up: {e}"))?;

        if let Some(mtu) = cfg.mtu {
            netsh(&["interface", "ipv4", "set", "subinterface", IFACE, &format!("mtu={mtu}"), "store=active"]);
        }
        let mut first4 = true;
        let mut first6 = true;
        for d in &cfg.dns {
            let Ok(ip) = d.parse::<std::net::IpAddr>() else { continue };
            let (fam, first) = if ip.is_ipv4() { ("ip", &mut first4) } else { ("ipv6", &mut first6) };
            let ips = ip.to_string();
            if *first {
                netsh(&["interface", fam, "set", "dns", &format!("name={IFACE}"), "static", &ips, "primary"]);
                *first = false;
            } else {
                netsh(&["interface", fam, "add", "dns", &format!("name={IFACE}"), &ips, "index=2"]);
            }
        }
        Ok(Session { adapter })
    }

    impl Session {
        pub fn stats(&self) -> Stats {
            let c = self.adapter.get_config();
            match c.peers.first() {
                Some(p) => Stats { rx: p.rx_bytes, tx: p.tx_bytes, handshake: p.last_handshake.is_some() },
                None => Stats::default(),
            }
        }
    }

    impl Drop for Session {
        fn drop(&mut self) {
            let _ = self.adapter.down();
        }
    }
}

#[cfg(not(windows))]
mod imp {
    use super::*;
    pub struct Session {
        t: std::time::Instant,
    }
    pub fn connect(_cfg: &ParsedConfig) -> Result<Session, String> {
        std::thread::sleep(Duration::from_millis(900));
        Ok(Session { t: std::time::Instant::now() })
    }
    impl Session {
        pub fn stats(&self) -> Stats {
            let s = self.t.elapsed().as_secs();
            Stats { rx: s * 350_000 + (s % 7) * 90_000, tx: s * 60_000 + (s % 5) * 20_000, handshake: true }
        }
    }
}
