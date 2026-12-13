# Cockpit Studio B2
- Shared bounded 220ms artwork transition in Music, Drive mini-player, Wireframe HUD; neutral placeholder for missing external art, reduced-motion bypass; larger artwork where space permits.
- Strengthen supplied-artwork optical sampling only on eligible GPU surfaces; cap refraction at 14px, chroma at 1.6px and sampling area at 1.25M px. Existing quality policy unchanged; live-map refraction still parked lab only, not production.
- Persist left/center/right gauge placement for Wireframe HUD. Arc Gauge unaffected.
- Home widget adapts to host dimensions: transport-only narrow, compact title + transport, expanded artist + shortcuts. Retain existing media dispatch through Activity. Resize callbacks and metadata change deduplication avoid per-position refresh; launcher limits apply.
- Verify real devices, shader rendering, layouts and widget resize behavior before declaring polished. No paid APIs, extra permissions or signing changes.
