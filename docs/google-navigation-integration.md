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
  AAR and exposed through the route screen's Checks → Legal notices button. Builds fail if those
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
The native route-matching optimization from PR #101 is incorporated alongside these checks.

## References

- https://developers.google.com/maps/documentation/navigation/android-sdk/android-studio-setup
- https://developers.google.com/maps/documentation/navigation/android-sdk/kotlin-compatibility-migration
- https://developers.google.com/maps/documentation/navigation/android-sdk/release-notes
- https://developers.google.com/maps/documentation/navigation/android-sdk/route
- https://developers.google.com/maps/documentation/navigation/android-sdk/nav-map-interactions-best-practices

## v3.5.2 validation tools

While parked, choose a destination using Maps search and open Google navigation.
Open **Checks** before starting guidance or after Stop. The panel reports
whether the build has a configured key (never its value), Google Play services
availability, whether the SDK returned a map object or reported a completed
render, valid destination coordinates, route session phase and the current
SDK result message. A rendering callback is historical evidence for that
screen, not proof of continuous tile rendering. The independent GPS check
reports recent device fixes with Android-reported horizontal accuracy; it
rejects invalid, stale, future, out-of-order and mock fixes and is unsubscribed
when closed or backgrounded. It retains no coordinates. It is not Google's
road-snapped location or proof of navigation accuracy.

The first-use information notice appears independently of the SDK's unmodified
terms acceptance. Google Places is still not integrated: Photon/saved-place
search supplies coordinates. Physical validation must still be performed on
the Samsung, OPPO and Palm Bay. Commercial eligibility is a separate
prerequisite: the [Navigation SDK policies](https://developers.google.com/maps/documentation/navigation/android-sdk/policies)
limit use to commercial applications. A working key, displayed map or
successful route does not establish eligibility or consent.
