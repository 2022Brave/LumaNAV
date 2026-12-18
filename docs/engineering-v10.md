# Route, media and host reliability follow-up (after development build 839)

This batch deliberately keeps the six phone modules, native arrow and forward-only route glow unchanged.

- Dense straight route geometry can now supply bounded direction evidence across vertices. A five-point corridor around the chosen match must have four consistent, nondegenerate chords. Bends, endpoints, uncertain heading and nearby maneuvers remain conservative. This is not lane-level or vertically separated road identification.
- Road speed-limit and road-structure data are independently tracked. A partial exact-shape reply can receive the existing single delayed retry; a partial retry does not erase other valid coverage. Coverage reaching the destination does not force a premature refresh. An explicitly tagged bridge-to-non-bridge-ramp transition near the selected maneuver can now produce an exit hint. No limits or flyover/surface assignments are fabricated.
- External notification parsing requires journey cues for distance. Explicit metres remaining are converted to kilometres; compact hour/minute durations are not interpreted as metres. A transient listener snapshot retry can be scheduled again on a later notification event.
- The media ticker and notification/permission refresh use one displayed session snapshot and owner. Session ranking reads each controller state once per selection pass. There is no global media-key injection or new permission.
- Android Auto checks its existing five-second thermal/frame budget even when the phone navigation snapshot is unchanged; identical snapshots do not redraw geometry.
- Existing signing, OTA workflow, dependencies, and host validation remain unchanged.

## Validation
The regression suite covers dense straight geometry vs bends, destination-tail coverage, and ambiguous notification distances. GitHub CI must compile, run unit tests and verify signing. On-device checks remain necessary: S24+, Find X10, Blaupunkt Palm Bay 1000; expressway/junction runs including missed turns, true external notification formats, playback across apps, and sustained temperature/frame cadence while stationary and moving. A passing CI job is not evidence of measured FPS, actual posted limits, or host compatibility.
