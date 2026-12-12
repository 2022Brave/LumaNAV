# Hardware readiness: scoped optics, controls, navigation and heat

- Advanced refraction remains a parked Android 13+ experiment: bounded 12 dp (max 32 px) edge displacement, subtle rim dispersion, no screenshots/readback, one delayed texture check, detach/resume cleanup. Verify actual AGSL compilation and texture sampling on the device; no production live-map lens yet.
- Prefer token-matched notification action, then advertised session command or scoped key, with verified global owner fallback. No second command after acceptance. Android does not acknowledge actual playback; test local, Spotify, YouTube Music and multiple sessions.
- Music uses a single-column fallback under 420 dp and reserves room for transport controls in split layout. Validate landscape, font scaling and head units.
- Navigation checks sample age at consumption and uses monotonic GPS sample timestamps for progress, arrival and reroute. No change to routing provider or claims of real traffic accuracy.
- Moderate thermal status caps map at 30 FPS and reduces motion, with existing delayed cooling recovery. This is a conservative policy, not measured battery savings. Missing display modes retain thermal/battery safety.
- Device protocol: while parked, Settings rendering lab on/off compare 10-second window timing and visual lens, then close lab. Test media play/pause/next/previous and app switch, GPS gap and route deviation, portrait and short landscape, battery saver and thermal behavior. Never operate test controls while driving.
