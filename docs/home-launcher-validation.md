# LumaNAV Home — initial launcher release

## Scope
- The normal app icon and six existing modules remain unchanged.
- Home is a separate Android task and can be previewed without replacing the
  existing launcher. In LumaNAV Settings, expand **Optional Car Launcher** and
  tap **Open LumaNAV Home**.
- In Home, open the top-right settings icon and choose **Set as default Home**.
  Android decides which app is granted the role. Older systems open system
  Home selection instead. **Choose or restore default Home** returns to system
  settings. Some OEMs may restrict this capability. No auto-boot receiver,
  silent default override, accessibility automation or Android Auto interception.
- Three-column landscape grid, two columns on compact widths, scroll fallback.
  Five persistent Home styles (Liquid Glass, Retro, Minimalist, Material
  Expressive, Adaptive Music). This is Home styling, not an app-wide theme
  rewrite. Adaptive Music uses actual MediaSession artwork accent when
  available; cyan otherwise. It uses static gradients, not blur/refraction or
  expensive animation on the head unit.
- Phone uses the system dialer. Park & Cameras opens a user-selected installed
  app only; no OEM reverse-camera, CANbus, climate/TPMS or hardware control.
  All Apps queries launchable activities with Android package visibility.
- Media controls use the existing MediaSession bridge with explicit permission
  and supported transport actions. No media polling when Home is backgrounded.
- Vehicle page shows Bluetooth presence, permission, enabled state and actual
  paired-device names. v3.5.3 adds an experimental, explicit one-shot Classic
  ELM/OBD-II probe; see [reader validation](obd-reader-probe.md). It never
  invents telemetry and does not poll in the background.
- Home requests no location permission, displays GPS provider enablement only,
  and does not collect GPS coordinates. Main still owns native navigation.

## Acceptance checklist (parked first)

| Check | Palm Bay API 28 (1280 x 800) | S24+ / OPPO | Status |
|---|---|---|---|
| Preview opens, 6 tiles fit, labels and touch targets readable | Required | Required | Not physically tested |
| Home selection, Home key, reboot, restore original launcher | Required | Optional | Not physically tested |
| Settings fallback if firmware blocks role | Required | Required | Not physically tested |
| Navigation tile opens Maps; active Google route can be resumed without losing destination | Required | Required | Not physically tested |
| Phone, installed apps, selected camera/parking app, Back and orientation | Required | Required | Not physically tested |
| Media title / previous / play / next, Bluetooth and steering-wheel keys | Required | Required | Not physically tested |
| Bluetooth permission denial, disabled adapter and paired reader readiness | Required | Required | Not physically tested |
| All five styles survive process death, rotation and theme selection | Required | Required | Not physically tested |

Actual maximum refresh rate, frame pacing, CPU/GPU load and battery/thermal
performance still require device measurements. Do not infer them from a build pass.
