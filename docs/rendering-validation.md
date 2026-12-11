# Rendering validation and limits

Adaptive keeps the fastest supported display refresh at the current resolution while capping MapLibre at 60 FPS. Maximum retains the highest supported mode and map cap subject to power/thermal protection. AOD uses at most 30 map FPS and discrete camera updates. Actual refresh is OEM controlled.

Device validation: repeat Drive → HUD → AOD → Drive transitions and lock/unlock on OPPO, Samsung and API 26–32 devices; record map failures, route/position recovery, map attribution, wake button, current display Hz, thermal status and frame pacing. Compare 20-minute journeys under matching brightness/network settings, record battery delta and thermal trend. Test battery saver and thermal recovery. AOD's pixel shift is discrete and remains active under reduced motion.

Live map optics: MapLibre's texture-backed view and Compose overlays do not share an automatic shader input. A whole-window PixelCopy or map snapshot loop would add CPU/GPU synchronization and stale-frame risk. The next experimental path is a bounded GPU-only render pass using a shared renderer, or explicit static snapshot for parked mode; neither is shipped here. No measured battery improvement, actual device refresh, live map refraction, or definitive resolution of silent blank frames is claimed.
