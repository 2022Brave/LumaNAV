# Native polish v5 (OTA 780 follow-up)

## Resource use

- Lottie Android: https://github.com/airbnb/lottie-android and https://github.com/airbnb/lottie/blob/master/android-compose.md . Pinned lottie-compose 6.6.7 (Apache 2.0). Original local checkmark vector JSON, one-shot on actual OTA download readiness, static fallback and reduced motion. No external images or animations. Splash unchanged.
- Blender Python API: https://docs.blender.org/api/3.6/bpy.ops.export_scene.html . Original low-poly vehicle generator in tools/blender/generate_luma_vehicle.py, GLB export with triangle budget. Blender execution/export and live renderer integration not verified. MapLibre native custom layer and plugin docs: https://maplibre.org/maplibre-native/android/examples/plugin-api/ . Do not assume GL JS model APIs are Android APIs. Existing screen-space marker remains authoritative.
- Android RenderEffect: https://developer.android.com/reference/android/graphics/RenderEffect . Refine feathering of existing live-texture preview; RenderNode input is not arbitrary window backdrop. No production map distortion, readback or screenshots introduced.
- Typography discovery: https://www.1001fonts.com/artificial-intelligence-fonts.html ; https://www.awwwards.com/awwwards/collections/free-fonts/ ; https://www.fontspace.com/category/ai (not accessible during review); https://www.fontshare.com/ (catalog requires JS); https://www.magnific.com/fonts . Fontshare distinguishes OFL and proprietary freeware: https://fontshare.com/licenses/sil-ofl . Keep existing bundled Space Grotesk and Inter; use tabular number features for distance and trip instruments. No new font files or unverified redistribution rights.
- Native motion: consistent axis-neutral compositor scale and opacity for rapid orientation reversal, retaining movable map composition and reduced-motion behavior.

## Reliability changes

- Reconcile full Android notification snapshots and actual post/remove events; preserve unrelated guidance/media on transient binder snapshot failure. Clear cache on disconnect. Tests cover missing snapshots and event races. No external route shape synthesized.
- Prefer actually playing sessions to buffering sessions. Do not retry a transport action after either half of a verified global key event was sent.
- Android Auto rebuilds virtual display on DPI change and uses course-based arrow if trusted bearing exists. Dot fallback remains. Existing power/thermal caps retained.

## Validation gates

CI compilation/unit tests; real OTA ready animation (including reduced motion and parse failure); playback controls with multiple players, Android 11 and 13+; transient notification failure and explicit removal; repeated rotations; real MapLibre preview and head-unit DPI/surface recreation. Verify actual model export and renderer integration separately. Measure frame pacing and thermal behavior rather than claim sustained 120 Hz. No paid subscription, signing or OTA workflow changes.
