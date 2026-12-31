# Design and engineering audit — 2026-12-31

## Reconciled baseline
Inspected development head ca76fa5cadf55c7f5c365d6b8467c30296328018, published development OTA v3.5.3 build #889 (run 52904758429, app commit f040b71af0104ffc6709a7c211ed7a3559e6f8f2). CI steps verified compile, unit tests, signed APK, configured key and release/manifest publication. Main is the default branch; feature/drive-smart-modules is the active development/OTA branch. Open legacy PRs #62, #7, #5, #4, #3, #2, #1 are not merged blindly; #62 conflicts and overlaps substantial subsequent navigation work.

Prior road recording findings were available as transcript/context (black map intervals, stale GPS, missing media, thin HUD/AOD, camera zoom); original video frames not available for fresh review. LumaSENSE reports confirmed head-unit SDK 28, 1280x800@60, ~3814 MiB RAM and no Android-visible sensors. S24+ report confirmed 120 Hz display mode; OPPO 144 Hz target is not measured here. User reported Google navigation working; this is not complete road validation. No new device or screenshot validation performed remotely.

| Area | Source-level evidence / baseline | Decision and remaining work |
|---|---|---|
| Product hierarchy | MainActivity uses six modules, Luma Glass Drive, separate Home and AA | Preserve; render actual screenshots both orientations |
| Map / route | Native forward cyan route and arrow; Google uses NavigationView | Keep SDK authoritative; test flyovers/parallel roads, route progress, GPS drift and camera on road |
| Maps | IME padding, origin-aware search and compact route content | Long destination, keyboard, landscape and large-font acceptance pending |
| SDK lifecycle | GoogleNavigator singleton, explicit Start, lifecycle callbacks; late failure could invalidate READY/GUIDING; native toggle stale | Batch fixes preparation fencing, timeout, idempotent ownership hand-off and recovery; provider UI unchanged |
| Music/HUD/AOD | Media session controls and immersive art; HUD vector manoeuvres, AOD shift | Bluetooth/steering wheel, legibility and wake/exit not physically verified; no fictitious art or data |
| Theme/geometry | Semantic theme palette exists; hardcoded accents and repeated gradients in Home/other screens | Audit per screen rather than recolor; Home grid intentional but not a template for every screen |
| Motion & perf | LumaMotionTiming / LumaContinuityMotion, map transitions avoid competing renderer; GlassQualityPolicy / DisplayPerformancePolicy | Retain native easing and low-fidelity fallback; measure frame pacing; no unverified 120/144 fps claims |
| Accessibility | Existing touch affordances / semantic labels; SDK four equal-width buttons may truncate at larger scale | Check 48 dp targets, TalkBack and text scaling; no screen-render evidence yet |
| Providers & eligibility | SDK/Places-related infrastructure, native search/routing fallback, signed key packaging | Cloud billing, commercial eligibility, package/SHA-1 restrictions require project-owner verification; no new paid provider calls added |

## Release acceptance
Functional batch: late SDK failure/timeout, double tap, permission denial/revocation, stop/arrival/return, process kill + explicit recalculate + Start, native/AA route ownership, rotation, network/GPS interruption. Inspect no backup of Google trip input, invalid/expired recovery no auto-route, no stale native route. Parked UI checks: Palm Bay API 28, S24+, OPPO, tablet; six tabs, dominant map, large font, IME, mirrored HUD, AOD, attribution, no duplicate instructions. Passenger-assisted road validation: flyover/service road, roundabout, U-turn, missed exit, highway exit, GPS dropout and reconnect. Measure real frame timing, memory, thermals and battery; do not equate display Hz with performance. CI, publication and physical acceptance are separate evidence.

Resources inspected and license decisions: [native reference audit](docs/design-resource-audit.md). Apply native review method rather than a web detector. No screenshots captured this batch; significant visual redesign remains pending.
