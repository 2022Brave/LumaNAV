# Navigation Intelligence A1

- Persist independent preferences for tolls, highways and ferries. Request Valhalla auto costing using use_tolls/use_highways/use_ferry = 0 only when enabled. These are best-effort preferences, not exclusions. With any preference enabled, do not silently fall back to unrestricted OSRM. Settings affect the next route request/reroute.
- Request turn_lanes and decode the documented Valhalla direction/valid/active bitmasks. Preserve lane order; omit malformed, unknown or unverified guidance. Show only for an accepted native maneuver within 300 m, clear on loss, external takeover and route changes. No camera or inferred lane positioning.
- Show lane strip in Maps, Drive portrait and compatible HUD guidance panels. Map marker selection no longer overwrites active guidance. Route-request status visible even before a route is available.
- Sources: https://valhalla.github.io/valhalla/api/route/api-reference/
- Deferred: alternative route selection needs independent geometry/progress ownership and safe selection UI; speed limits need verified road-level data; along-route POIs need bounded corridor search. Offline packs and live device validation are separate. Public endpoint feature support is not guaranteed.
