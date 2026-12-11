# Final stabilization: device validation

CI checks deterministic policies, not actual driving or OEM media behavior.

- On OPPO, Samsung and an older supported Android: install OTA, verify signature continuity, portrait/landscape, large text, six modules and wake/recenter.
- Native routes: overlapping roads, tunnel, missed turn, delayed route response, arrival, pit stop and resumption, external guidance takeover and return. Verify no stale maneuver is presented as fresh.
- Test Spotify, YouTube Music, a local player and two competing media sessions; switch apps while playing, revoke notification access, and check play/pause/next/previous and seek when supported.
- Repeat Drive/HUD/AOD transitions and activity recreation; verify map visibility and retry after connectivity recovery. Capture logs if black frames persist.
- Measure real refresh, frame timing, battery and heat before claiming improvements.
- Live-map refraction remains a separate GPU integration experiment. No continuous map snapshot or window readback is introduced in stabilization; do not ship an unmeasured renderer in active guidance.
