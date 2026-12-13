//! Persistent app data (JSON in %APPDATA%\WgDesktop).

use serde::{Deserialize, Serialize};
use std::collections::BTreeMap;
use std::path::PathBuf;

#[derive(Serialize, Deserialize, Clone, Default)]
pub struct Tunnel {
    pub id: String,
    pub name: String,
    /// Full `.conf` text.
    pub conf: String,
    /// Optional volume limit in bytes (0 = unlimited).
    #[serde(default)]
    pub quota_bytes: u64,
    #[serde(default)]
    pub used_bytes: u64,
}

#[derive(Serialize, Deserialize, Clone, Default)]
pub struct Data {
    #[serde(default)]
    pub tunnels: Vec<Tunnel>,
    #[serde(default)]
    pub selected: Option<String>,
    /// "system" | "light" | "dark"
    #[serde(default = "dark")]
    pub theme: String,
    #[serde(default)]
    pub minimize_to_tray: bool,
    /// "YYYY-MM-DD" → [rx, tx]
    #[serde(default)]
    pub usage: BTreeMap<String, [u64; 2]>,
}

fn dark() -> String {
    "dark".into()
}

pub fn dir() -> PathBuf {
    let base = std::env::var_os("APPDATA")
        .or_else(|| std::env::var_os("HOME"))
        .map(PathBuf::from)
        .unwrap_or_else(std::env::temp_dir);
    let d = base.join("WgDesktop");
    let _ = std::fs::create_dir_all(&d);
    d
}

fn file() -> PathBuf {
    dir().join("data.json")
}

pub fn load() -> Data {
    std::fs::read_to_string(file())
        .ok()
        .and_then(|s| serde_json::from_str(&s).ok())
        .unwrap_or_else(|| Data { theme: dark(), ..Default::default() })
}

pub fn save(d: &Data) {
    if let Ok(s) = serde_json::to_string_pretty(d) {
        let tmp = file().with_extension("tmp");
        if std::fs::write(&tmp, s).is_ok() {
            let _ = std::fs::rename(tmp, file());
        }
    }
}

/// Today's date as YYYY-MM-DD (UTC; good enough for daily buckets).
pub fn today() -> String {
    let secs = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_secs())
        .unwrap_or(0);
    day_key(secs / 86_400)
}

pub fn day_key(days_since_epoch: u64) -> String {
    // Howard Hinnant's civil-from-days.
    let z = days_since_epoch as i64 + 719_468;
    let era = z.div_euclid(146_097);
    let doe = z.rem_euclid(146_097);
    let yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365;
    let y = yoe + era * 400;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
    let mp = (5 * doy + 2) / 153;
    let d = doy - (153 * mp + 2) / 5 + 1;
    let m = if mp < 10 { mp + 3 } else { mp - 9 };
    let y = if m <= 2 { y + 1 } else { y };
    format!("{y:04}-{m:02}-{d:02}")
}

/// Last `n` days (oldest first) as (date key, short weekday name).
pub fn last_days(n: u64) -> Vec<(String, &'static str)> {
    const NAMES: [&str; 7] = ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"];
    let now = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_secs() / 86_400)
        .unwrap_or(0);
    (0..n)
        .rev()
        .map(|i| {
            let d = now.saturating_sub(i);
            (day_key(d), NAMES[((d + 4) % 7) as usize])
        })
        .collect()
}

#[cfg(test)]
mod tests {
    #[test]
    fn civil_dates() {
        assert_eq!(super::day_key(0), "1970-01-01");
        assert_eq!(super::day_key(19_723), "2024-01-01");
        assert_eq!(super::day_key(20_800), "2026-12-13");
    }
}
