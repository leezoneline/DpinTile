# Changelog

## 1.0.3 — 2026-12-30

- Confirm live MiLink Camera 5 frames before reporting success.
- Request USB PD renegotiation after a tile or app session ends on yingtian. USB data and charging can briefly disconnect.
- Add manually confirmed black-screen recovery that restarts the Xiaomi display service and Android zygote. Save work before use.
- Give debug builds their own package and tile label.

## 1.0.2 — 2026-12-27

- Share one trigger across UI and tile, detach destroyed listeners, bound shell execution and skip redundant tile updates.

## 1.0.1 — 2026-12-26

- Trigger success now requires a fresh `Preview started` log or an active Camera 5 stream with frames; `mDpInMonitorMode=true` alone is no longer enough.
- Waits up to 30 seconds (plus a camera-state fallback) for DP-in preview readiness after reboot, avoiding false success/black screen when Camera provider or displayfeature is not ready.
- Updated UI status strings and README for the stricter success check.

## 1.0.0 — 2026-12-26

- First public release.
- Quick Settings tile and in-app button to re-enter DP-in on Xiaomi Pad 9 Pro Max (yingtian) without replugging USB-C.
- Adaptive launcher icon, dedicated tile icon, Chinese/English UI strings.
- Dynamic lookup of `com.milink.service` uid (no hard-coded 10150).
- Trigger script verifies `mDpInMonitorMode=true` before reporting success.
