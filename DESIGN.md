# LumaNAV design language

## Identity
AMOLED #000000 and Electric Cyan #00D9F5, with neutral graphite surfaces and readable light text. Cyan is a deliberate route/action accent, not a decoration everywhere. Semantic warning and error colors remain distinguishable without color alone. Keep provider-required map controls, attribution and turn guidance unobscured. Never restyle a Google proprietary UI by unsupported overlays. Use only SDK-supported options.

## Composition
- Drive: one dominant map, one immediately legible speed value, compact next-turn/remaining/ETA and media controls; no nested cards or duplicated route panels.
- Maps: origin-aware search, IME-safe suggestions, recents and saved places. Route controls appear only when relevant. Keep navigation surface stable across resize/rotation.
- Music: immersive album art, readable gradient scrim, appropriately sized actual transport controls. Unknown playback is not simulated.
- HUD: strong speed hierarchy, unambiguous arrows, mirror mode and no competing decorative data. AOD: dark, restrained, pixel-shifted, sparse and truthful.
- Home: distinct automotive launcher, approved six large destinations, capability-aware labels. Theme variants may use authentic Retro VFD geometry/type, restrained Material 3 Expressive forms or water/glass material where approved; not mere hue changes. Do not restore disallowed tabs or Drive layouts.
- Use 8 dp layout rhythm with 4 dp optical corrections. Make touch targets at least 48 dp; larger for driving. Respect system insets, font scaling, orientation and external display. Use typography with clear primary/secondary hierarchy, tabular digits where available, readable number units; test 3-digit speed, long destination names, translated strings and large fonts.
- Use vector paths/Material or project-consistent Lucide-inspired outline geometry; original native paths, semantic content descriptions, stable weight. Use arrows, not the rejected car mesh. For native maps, upcoming route prominent cyan, travelled route muted/thinner; SDK-specific styling only if supported.
- Glass is a material with contrast and depth, not stacked translucent cards. On constrained hardware use inexpensive opaque/translucent surfaces; AGSL only when measured, supported and safe. Do not fake true app-wide refraction.

Review [MOTION.md](MOTION.md), [ANTI_PATTERNS.md](ANTI_PATTERNS.md) and [DESIGN_AUDIT.md](DESIGN_AUDIT.md). No generic visual template or reuse of LumaOS dashboard compositions.
