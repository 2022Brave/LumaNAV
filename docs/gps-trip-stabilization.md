# GPS and trip continuity stabilization

- Both Drive orientations require reliable speed before displaying speed or an overspeed accent.
- GPS restart invalidates previous navigation and trip fix evidence and resets status/altitude. Late reverse-geocode responses cannot replace the label while GPS is unavailable.
- Trip recording uses distinct monotonic stop samples spanning 90 seconds. Missing or unreliable speed, a gap over 15 seconds, or movement resets stop evidence. Explicit ViewModel cleanup still finalizes trips. Distance intentionally excludes stationary jitter and unobserved gaps, so poor reception can undercount.
- Verify on device: tunnel, location permission revoke/regrant, resumed route, slow traffic and sustained parking, both Drive orientations. Existing local trip history format is unchanged. No claim of measured GPS accuracy or OEM validation.
