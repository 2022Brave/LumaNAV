# Rendering lab

Settings → Display & Performance → Rendering lab & diagnostics. Collect/copy explicitly; reports are local process counters, device model, display policy, battery level/temperature, and optional window-frame timing. No coordinates or media metadata. FrameMetrics reports application-window durations, not native map FPS. The 10-second sample exists only in the foreground Settings lab.

The experimental lens uses Android 13 RenderEffect on a dedicated MapLibre TextureView, with a bounded centre refraction region and no bitmap readback. It is off by default and limited to a 30 FPS demo map. A successful effect request is not proof that the OEM composites the texture correctly. Compare the same demo with lens off/on; close it if blank. The preview cannot open during navigation or without stationary live GPS, and is removed when the quality/safety gate changes.

Do not use this as a driving test. Real-world frame pacing, power use, device compatibility, and black-frame recovery remain unverified. Counters show style readiness, errors, timeouts and automatic retries; a ready style does not prove visible pixels. No live refraction is enabled in Drive, Maps, HUD or AOD.

References: https://developer.android.com/develop/ui/views/graphics/agsl/using-agsl and https://developer.android.com/reference/android/view/Window.OnFrameMetricsAvailableListener.
