# Rendering and navigation v7

Baseline PR 75 merge, release build 814 was still running when development began.

## Native rendering
- Actual Blender triangle data from CI is displayed in an isolated GLES 2.0 surface, with an explicit depth buffer, perspective camera, directional shading and touch orbit. Render only on demand; no continuous animation, additional driving-map GL context or asset network dependency. Rendering Lab remains an opt-in stationary test, cool-device policy. The driving map retains its previously tested mesh-derived sprite.
- MapLibre 13.7.1 experimental plugin API needs a distinct plugin-enabled SDK artifact and native integration: https://maplibre.org/maplibre-native/android/examples/data/rendering-engine/ . MapLibre native model discussion: https://github.com/maplibre/maplibre-native/issues/2806 . Do not claim world-depth map model integration until a backend-specific custom layer is built and tested.
- Live source AGSL lens in the Rendering Lab draws its own grid and labels, refracts the actual RenderNode via RuntimeShader/RenderEffect, and responds to drag input with a lens toggle. Foreground controls are separate. No screenshot/pixel readback, no per-frame bitmap copies. Existing map texture experiment now shares its shader setup. Android source: https://developer.android.com/develop/ui/views/graphics/agsl/using-agsl . App-wide live map backdrop remains open.
- Motion guidance from Tivollem and LottieFiles: clear interaction, restrained visual density, no ambient loops and separate foreground labels; reuse existing palette and performance safety policy.

## Reliability
- Route matcher does not favor strongly opposite local heading over a comparably close aligned global segment. Existing progress tracker still controls maneuver advancement. Test overlapping return legs.
- Distinct accurate on-route fixes can cancel a queued automatic reroute retry after rejoining retained route. In-flight requests unaffected. Tests cover duplicate timestamps, bad fixes and long gaps.
- Follow camera recovers actual offscreen trusted marker, with coordinate guards.
- Media metadata and state access fail independently rather than one broken controller invalidating all candidates.
- External notification parsing isolates malformed provider data; no fabricated route geometry.
- Android Auto caps native rendering by host virtual-display reported refresh and memory/power policy.
- Reset poor/good cadence evidence during low-refresh budgets. Tests cover thermal cap transition.

CI required, plus actual phone/head-unit tests for GLES context lifetime, shader compilation and visual effect, navigation accuracy and skip controls. No new dependency, signing or OTA workflow changes. No sustained refresh-rate claim without measurement.
