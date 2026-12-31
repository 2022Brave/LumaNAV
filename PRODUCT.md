# LumaNAV — product contract

LumaNAV (com.lumanav.navigation) is a navigation-first, native Android automotive companion. It is not LumaOS, LumaFIN or a replacement for a vehicle's safety systems. Its identity is calm, precise, map-led and recognizably Luma.

## Non-negotiables
- Exactly six primary modules: Drive, Maps, Music, HUD, AOD, Settings. No Cockpit, Apps, Vehicle, Pulse, Voice or MORE tabs. Home is a separate optional launcher Activity; Android Auto is a separate host experience.
- Luma Glass is the approved Drive layout. The map dominates active navigation. Home's approved large-tile layout does not justify bulky Drive layouts.
- Accurate, fresh, provider-attributed guidance outranks ornament. One guidance owner; explicit resume; no invented road, speed limit, lane, ETA, route, climate or sensor data. Third-party notifications are partial indications, not route geometry.
- Google SDK navigation is provider-authoritative; maintain legal notices and attribution. API key presence does not establish production eligibility. Confirm Google commercial authorization, settings, billing and signing SHA-1 restrictions before production use. Never commit credentials.
- Native phone/tablet and head-unit Home, and Android Auto projection, remain distinct. The Palm Bay diagnostics report SDK 28, 1280x800 at 60 Hz, roughly 4 GB RAM and no Android-visible sensors; never infer API 30 from the marketing string.
- Never claim a successful build proves road accuracy, capability, signed publication or physical acceptance. Keep release signing, OTA integrity and rollback path intact.

## Engineering priorities
P0 provider routing, search, GPS freshness, lifecycle, voice, route/arrival and real Indian junction tests; P1 compact Drive/Maps, universal music, mirrored HUD, OLED AOD; P2 Home, host surface, media, read-only OBD capability; P3 native visual craft and precision motion; P4 capability-adaptive frame timing, thermal, memory and battery. Physical vehicle testing must be done safely, with a passenger or while parked. No scheduled automation without explicit user request.

Existing details: [project inventory](PROJECT_INVENTORY.md), [Google integration](docs/google-navigation-integration.md), [field validation](docs/navigation-field-validation.md), [journey recovery](docs/journey-resilience.md), [device compatibility](docs/device-compatibility.md).
