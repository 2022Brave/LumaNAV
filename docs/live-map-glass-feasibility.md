# Live map refraction feasibility

Current NativeMapLibreView uses a texture-backed Android MapView, embedded in Compose. The opticalGlass modifier renders its own layer and can sample only an explicitly provided bitmap. RuntimeShader does not automatically sample sibling views or the MapLibre framebuffer. A live window screenshot or continuous texture readback risks expensive synchronization, stale route pixels, memory pressure and regressions after HUD/AOD transitions.

For this release retain analytical glass on map overlays, with readable foreground content and no capture. A separate prototype should evaluate GPU-local composition of a bounded map region, protected by the hardware/thermal policy and disabled during active guidance until validated. Measure frame pacing, latency, memory, battery, and transition stability on Samsung, OPPO and older Android devices. No live map refraction or benchmark result is claimed here.
