# Android Auto migration and physical validation
Inspected 2026-12-14. Phone baseline 46168b6bae75cb9b1ebbca973409c3ea5f828b7a (OTA 2.5.0 / 628).
Legacy projection branch branding/lumanav-android-auto: 8728e16d569672766a49773f8bb26bd603c6c7fd.
GitHub comparison: 87 commits ahead, 205 behind, diverged. Do not merge wholesale.
Existing car components include CarMapSurfaceRenderer, CarNavigationBridge, CarNavigationNotificationController,
CarNavigationStopReceiver, CarNavigationVoiceGuidance, LumaNavCarAppService and CarNavigationEventQueueTest.
The bridge exposes a process-local StateFlow snapshot and single-consumer command queues.

## Porting gates
1. Isolate integration from current phone baseline; selectively port car components and manifest/Gradle dependencies, not old OTA workflows/version/signing.
2. Keep the phone ViewModel as sole navigation owner; adapt fresh-fix, route provenance, progression, interruption and arrival policies.
3. Review service lifecycle, bounded command handling, process recreation, permission denial and stop/resume; verify host template/surface lifecycle.
4. Run isolated CI; validate connection and reconnection on Blaupunkt Palm Bay 1000 before phone OTA publication.
5. On Galaxy S24+ and OPPO Find X10, compare parked and passenger-operated road tests: GPS/heading, stale fixes, wrong turns, route resumption, media, Bluetooth, thermal and battery measurements.

The v2.6.0 phone batch does not enable Android Auto or modify the legacy branch.
