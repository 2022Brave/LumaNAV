# LumaNAV Android Auto integration checkpoint

Phone development baseline: v2.6.0, commit `91866d42bfa8ac3ae01913c3bebfbd91f7a6c598`. The active phone branch contains no Car App service or automotive manifest descriptor. Existing projection branch `branding/lumanav-android-auto` (8728e16d569672766a49773f8bb26bd603c6c7fd) contains a separate CarNavigationBridge, CarMapSurfaceRenderer and LumaNavCarAppService. Its legacy service includes an AutoDrive simulation path; do not import it as live navigation or merge the old branch wholesale. PR #7 is a separate older UI branch, not an approved integration PR.

Integration order on a dedicated branch from the verified current phone base:
1. Reconcile current AndroidX Car App Library dependencies and manifest declarations against current Android Auto host requirements. Review host validation, intent ingress, app category and permissions. No permissive production host validator.
2. Publish read-only snapshots of current authoritative ViewModel route, fresh GPS, maneuvers, ETA and remaining distance. Reject invalid or stale positions. No second navigation engine or simulated live location. Route requests and stop callbacks return to the authoritative runtime via lifecycle-safe events.
3. Port surface rendering and navigation templates only after reviewing lifecycle, attribution, host restrictions, mirrored/normal layouts, foreground services and surface release. Keep phone OTA identity and signing unchanged.
4. Unit-test snapshot/source validity, stop/restart/reconnect, and process death. Compile the isolated integration branch and use Desktop Head Unit before testing the Blaupunkt Palm Bay 1000. Physical head unit and Android Auto host validation are release gates; this document does not implement or certify Android Auto.

Phone diagnostics in v2.7.0 measure MapLibre render-completion callbacks only in active measured camera animation windows and retain a small process-local aggregate. They do not measure displayed FPS, GPU utilization, battery drain or thermal performance; use device tests.
