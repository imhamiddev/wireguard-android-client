//! Parser for standard WireGuard `.conf` files.

use base64::{engine::general_purpose::STANDARD, Engine};
use ipnet::IpNet;
use std::net::{SocketAddr, ToSocketAddrs};

#[derive(Debug, Clone)]
pub struct ParsedConfig {
    pub private_key: [u8; 32],
    pub addresses: Vec<IpNet>,
    pub dns: Vec<String>,
    pub mtu: Option<u16>,
    pub listen_port: Option<u16>,
    pub peer_public_key: [u8; 32],
    pub preshared_key: Option<[u8; 32]>,
    pub allowed_ips: Vec<IpNet>,
    pub endpoint: SocketAddr,
    #[allow(dead_code)]
    pub endpoint_text: String,
    pub keepalive: Option<u16>,
}

fn key32(v: &str, what: &str) -> Result<[u8; 32], String> {
    let raw = STANDARD
        .decode(v.trim())
        .map_err(|_| format!("{what}: invalid base64"))?;
    <[u8; 32]>::try_from(raw.as_slice()).map_err(|_| format!("{what}: must be 32 bytes"))
}

fn nets(v: &str) -> Result<Vec<IpNet>, String> {
    v.split(',')
        .map(str::trim)
        .filter(|s| !s.is_empty())
        .map(|s| {
            if let Ok(n) = s.parse::<IpNet>() {
                return Ok(n);
            }
            // Bare address → host route.
            s.parse::<std::net::IpAddr>()
                .map(IpNet::from)
                .map_err(|_| format!("invalid address: {s}"))
        })
        .collect()
}

pub fn parse(text: &str) -> Result<ParsedConfig, String> {
    #[derive(PartialEq)]
    enum Sec {
        None,
        Iface,
        Peer,
    }
    let mut sec = Sec::None;
    let mut private = None;
    let mut addresses = Vec::new();
    let mut dns = Vec::new();
    let mut mtu = None;
    let mut listen_port = None;
    let mut peer_pub = None;
    let mut psk = None;
    let mut allowed = Vec::new();
    let mut endpoint_text = None;
    let mut keepalive = None;
    let mut peers = 0;

    for raw in text.lines() {
        let line = raw.split('#').next().unwrap_or("").trim();
        if line.is_empty() {
            continue;
        }
        if line.eq_ignore_ascii_case("[interface]") {
            sec = Sec::Iface;
            continue;
        }
        if line.eq_ignore_ascii_case("[peer]") {
            sec = Sec::Peer;
            peers += 1;
            if peers > 1 {
                return Err("only one [Peer] is supported".into());
            }
            continue;
        }
        let Some((k, v)) = line.split_once('=') else {
            return Err(format!("bad line: {line}"));
        };
        let (k, v) = (k.trim().to_ascii_lowercase(), v.trim());
        match (&sec, k.as_str()) {
            (Sec::Iface, "privatekey") => private = Some(key32(v, "PrivateKey")?),
            (Sec::Iface, "address") => addresses.extend(nets(v)?),
            (Sec::Iface, "dns") => dns.extend(
                v.split(',').map(|s| s.trim().to_string()).filter(|s| !s.is_empty()),
            ),
            (Sec::Iface, "mtu") => mtu = v.parse().ok(),
            (Sec::Iface, "listenport") => listen_port = v.parse().ok(),
            (Sec::Peer, "publickey") => peer_pub = Some(key32(v, "PublicKey")?),
            (Sec::Peer, "presharedkey") => psk = Some(key32(v, "PresharedKey")?),
            (Sec::Peer, "allowedips") => allowed.extend(nets(v)?),
            (Sec::Peer, "endpoint") => endpoint_text = Some(v.to_string()),
            (Sec::Peer, "persistentkeepalive") => keepalive = v.parse().ok(),
            _ => {}
        }
    }

    let endpoint_text = endpoint_text.ok_or("missing Endpoint")?;
    let endpoint = endpoint_text
        .to_socket_addrs()
        .map_err(|e| format!("cannot resolve {endpoint_text}: {e}"))?
        .next()
        .ok_or_else(|| format!("cannot resolve {endpoint_text}"))?;
    if addresses.is_empty() {
        return Err("missing Address".into());
    }
    if allowed.is_empty() {
        return Err("missing AllowedIPs".into());
    }
    Ok(ParsedConfig {
        private_key: private.ok_or("missing PrivateKey")?,
        addresses,
        dns,
        mtu,
        listen_port,
        peer_public_key: peer_pub.ok_or("missing peer PublicKey")?,
        preshared_key: psk,
        allowed_ips: allowed,
        endpoint,
        endpoint_text,
        keepalive,
    })
}

/// Endpoint host:port taken from raw text without resolving (for display).
pub fn endpoint_of(text: &str) -> Option<String> {
    text.lines().find_map(|l| {
        let (k, v) = l.split_once('=')?;
        (k.trim().eq_ignore_ascii_case("endpoint"))
            .then(|| v.split('#').next().unwrap_or("").trim().to_string())
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    const SAMPLE: &str = "[Interface]\nPrivateKey = yAnz5TF+lXXJte14tji3zlMNq+hd2rYUIgJBgB3fBmk=\nAddress = 10.0.0.2/32, fd00::2/128\nDNS = 1.1.1.1, 8.8.8.8\nMTU = 1380\n\n[Peer]\nPublicKey = xTIBA5rboUvnH4htodjb6e697QjLERt1NAB4mZqp8Dg=\nAllowedIPs = 0.0.0.0/0, ::/0\nEndpoint = 127.0.0.1:51820 # comment\nPersistentKeepalive = 25\n";

    #[test]
    fn parses_full_config() {
        let c = parse(SAMPLE).unwrap();
        assert_eq!(c.addresses.len(), 2);
        assert_eq!(c.dns, vec!["1.1.1.1", "8.8.8.8"]);
        assert_eq!(c.mtu, Some(1380));
        assert_eq!(c.keepalive, Some(25));
        assert_eq!(c.allowed_ips.len(), 2);
        assert_eq!(c.endpoint.port(), 51820);
    }

    #[test]
    fn rejects_bad_key_and_missing_fields() {
        assert!(parse(&SAMPLE.replace("yAnz5TF", "!!!")).is_err());
        assert!(parse("[Interface]\nAddress = 10.0.0.2/32\n").is_err());
        assert_eq!(endpoint_of(SAMPLE).as_deref(), Some("127.0.0.1:51820"));
    }
}
