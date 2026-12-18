# Drive layout gallery

Settings → Drive & HUD → Drive layout, or tap the layout icon on the live Drive map.  Select one of six persistent layouts:
- Precision (unchanged existing default, analog or digital)
- Luma Arc (split analog/digital instrument with map, turn and media)
- Luma Horizon (upper digital guidance ribbon on expansive map)
- Luma Sport (map plus dedicated digital instrument panel and speed band)
- Luma Glass (floating optical speed and guidance islands on native map)
- Luma Zen (minimal low ribbon and uncluttered upper map)

The settings thumbnails are original schematics. The real layouts share the existing Android Compose components, Space Grotesk instrument typography, Electric Cyan/AMOLED palette, Liquid Glass optics and Luma Continuity Motion. These are original native designs: the project does not bundle web UI or import proprietary dashboard artwork. Precision users retain their existing preference and analog/digital control. The three digital-first designs intentionally use digital speed.

No new navigation engine, map renderer, media service, dependencies, signing configuration or modules. Only one existing movable native map slot is placed in each layout; remaining route progress and external/uncertain guidance still use the existing source of truth. A short/narrow form factor uses the compact Horizon ribbon temporarily without changing the stored selection. Landscape idle sizing uses available space, not a device-model whitelist. Native backdrop refraction is still gated by the existing supported platform/quality policy; other devices use the lighter layered equivalent.

Regression tests cover migration, layout constraint fallback and distinct instrument proportions. Validate on real portrait, rotated phone/tablet, wide Android 11 head unit and enlarged font scale; especially map attribution, 3-digit speeds, lane and ETA readability, media controls, and absence of overlapping touch regions. CI does not replace devices or prove sustained 120 Hz performance.

## Shared immersive inactivity mode

All six Drive layouts use one six-second foreground timer in portrait and landscape. After inactivity, app rail/dock, layout chooser and Android system bars hide; current instruments, live map and active media remain. Touch restores normal chrome without consuming the map/control gesture. An open layout menu, update dialog, held pointer, splash, background or departure from Drive prevents immersion. System-bar swipe remains available using Android's transient-bar behavior. Drive has no GPS/stationary requirement for this mode. Test the transition, touch-to-wake, gestures, font scaling, and media/route continuity on phones and the Android 11 head unit.
