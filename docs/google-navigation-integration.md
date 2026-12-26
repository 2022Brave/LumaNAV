# Google Navigation SDK integration — first device build

This branch adds an opt-in Google route screen from the existing Maps tab. The
six primary tabs and Luma Glass remain intact. It does not yet replace the
Drive/HUD/AOD/Android Auto renderer or their guidance feed.

## Build configuration

- Pinned Navigation SDK **7.9.1**, Kotlin/Compose compiler **2.3.0**, existing
  AGP **9.1.1** and Gradle **9.3.1**. Desugaring uses `desugar_jdk_libs_nio:2.1.5`.
- The SDK bundles Google's map implementation. Exclude `play-services-maps`.
- Local developers put `MAPS_API_KEY` in gitignored `secrets.properties`.
  The checked-in `local.defaults.properties` contains an unusable placeholder.
- CI reads the encrypted Actions secret `MAPS_API_KEY`, creates a private local
  properties file without logging the key, and removes that file even on failure.
  Compile/test runs disable Gradle configuration caching. APKs still contain the
  Android API key: package/signing-certificate and API restrictions are required.
- A packaging check captures the merged manifest privately and verifies key
  injection without printing its value. Signing checks remain unchanged.
- Google Navigation vendor attribution files are extracted from the exact pinned
  AAR and exposed through the route screen's Legal button. Builds fail if those
  files cannot be found rather than shipping an empty legal notice.

## First device test

1. Install this branch's permanently signed CI APK on the Samsung first.
2. In Maps, select a search result or saved place. Tap **Google navigation**
   (also available on the fullscreen map).
3. The native journey is paused before the Google screen opens. Accept Google's
   own terms, grant precise location, and allow notifications if desired.
4. Confirm a real Google map and successful route calculation. Tap **Start**.
   No simulator or invented location is used.
5. Test voice, ETA, a safe wrong-turn reroute, rotation, background/screen-off
   behaviour, return from the notification, arrival, Stop, Back and reopening.
6. Repeat on OPPO. Test directly on Palm Bay only after checking working Google
   Play services. Android Auto projection is a separate follow-up.

SDK authorization requires Navigation SDK enabled with billing configured and
Android restrictions matching `com.lumanav.navigation` plus the **SHA-1 of the
actual installed signing certificate**. The workflow prints certificate
fingerprints, not API keys. Allow time for restriction changes to propagate.

The SDK handles route progress, rerouting, ETA and its own navigation UI in this
screen. Coordinates come from existing Photon/saved-place selection; Google
Places search is not added. Existing toll/highway/ferry preferences are passed
to Google. Switching to this screen leaves the original native journey paused;
returning does not automatically resume or silently switch routing providers.

The first test screen is deliberately opt-in. Further work is needed to share
Google's authoritative guidance with Luma Glass Drive, HUD, AOD and Android Auto,
and to assess supported arrow/polyline styling and measured device performance.
The open route-matching PR #101 is independent and is not merged by this branch.

## References

- https://developers.google.com/maps/documentation/navigation/android-sdk/android-studio-setup
- https://developers.google.com/maps/documentation/navigation/android-sdk/kotlin-compatibility-migration
- https://developers.google.com/maps/documentation/navigation/android-sdk/release-notes
- https://developers.google.com/maps/documentation/navigation/android-sdk/route
- https://developers.google.com/maps/documentation/navigation/android-sdk/nav-map-interactions-best-practices
