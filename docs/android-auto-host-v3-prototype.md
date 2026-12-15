# Isolated Android Auto host prototype

Base: verified phone v3.0.0, manifest commit 687aef4eaaa2cf0ffc63cdb7bcefcfd58037994e.
Ported host service, validated host allowlist (no allow-all), templated instructions,
host SurfaceCallback / VirtualDisplay / Presentation / MapLibre map, lifecycle cleanup,
read-only phone state access and explicit native stop command. No simulated locations,
no external route geometry, no additional location provider, no separate navigation engine.

The host requires the existing phone navigation owner to be alive. Cold-start/background
navigation ownership, host intent routing, full NavigationManager trip updates, cluster
support, reliable surface sizing and host identity compatibility remain development gates.
Test Desktop Head Unit and then Blaupunkt Palm Bay 1000 while parked. Keep draft isolated.
Do not merge or publish to phone OTA until CI, host lifecycle and physical validation pass.
