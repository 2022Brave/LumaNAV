# Recording stabilization (build 606 follow-up)

- Prefer fresh satellite fixes; network/cached positions are approximate fallback only. Request GPS every second without minimum distance and slower network fallback. Register available providers even if disabled initially. Reset speed smoothing across long gaps; preserve strict speed accuracy rules. No synthetic speed.
- Fix dark map layer matching against upstream OpenFreeMap dark style highway_* IDs. Keep map and route cyan, grey fallback, directional marker only on live reliable travel bearing. Longer camera transition; no predicted position. Keep attribution visible in separate corners when reserved space is requested.
- Drive, HUD and AOD: larger navigation indicators, more stable cyan accent, no inactive media strip, wider HUD media, portrait media title room. Existing user settings and six modules retained.
- External notification summary supports km and miles, no reconstructed external geometry. Remaining distance still unavailable if source does not expose it.
- Device checklist: parked, low-speed traffic, GPS/network callbacks, tunnels, location disabled/enabled, Samsung/OPPO, short landscape and portrait, map attribution, paused/active sessions, GPS battery/thermal impact. UI and runtime MapLibre symbol require hardware verification; existing thermal policy unchanged.
