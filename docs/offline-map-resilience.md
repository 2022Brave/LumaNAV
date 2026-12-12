# Offline map resilience

- Normal MapLibre ambient cache is configured once at app startup (64 MiB maximum requested; not a guaranteed cache size or download). Provider resource expiry still applies.
- Attempt the selected remote style first, allowing cached resources to load. If no style loads and an error or timeout occurs, use a local black style with only genuine in-memory route and position overlays. The route-only state is explicitly labelled; it is not a road map. A partial loaded style is retained.
- Foreground connectivity changes permit one automatic retry on reconnection; manual retries require validated internet. No offline routing or map region download yet.
- Map diagnostic counters distinguish route-only requests, successful style initialization and reconnect retries. They do not prove visible pixels.
- OpenFreeMap terms updated 2026-11-24 permit user-initiated region downloads within 3,000 tiles, 50 MB and four parallel requests with a unique app User-Agent. Before region downloads ship, verify enforcement including concurrent resource requests, response sizes and cancellation, plus attribution. Do not use public OSM raster tile bulk downloads.
- References: https://openfreemap.org/tos/ ; https://maplibre.org/maplibre-native/android/api/-map-libre%20-native%20-android/org.maplibre.android.offline/-offline-manager/set-maximum-ambient-cache-size.html
- Physical test: start a route online, turn on airplane mode, pan cached/uncached areas, move between Drive/Maps/HUD/AOD, restore connectivity, and confirm that any route-only display is labelled and returns to the base map. Test cold-start without internet. The current journey checkpoint stores destinations, not route geometry, so a new process cannot recover a route without network access.
