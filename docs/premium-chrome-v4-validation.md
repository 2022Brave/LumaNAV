# Premium chrome v4 validation

Baseline: development OTA 745. The six modules, signing, OTA workflow and Android Auto host contract remain unchanged.

## Reviewed resources and original native adaptations

- Motion layout animation (https://motion.dev/docs/react-layout-animations): use stable layout bounds and compositor transforms. Dock icon scale, fixed-size canvas lens and fixed-size OTA progress drawing.
- ScreenBench (https://github.com/xintu1314/screenbench): review a cohesive system across multiple screens. Centered 560dp maximum dock width on larger portrait layouts and the validation matrix below. Workbench not run in this batch.
- Remotion Sequence (https://www.remotion.dev/docs/sequence): staged timing from one timeline; independently revealed legacy logo, wordmark and short cyan line. Existing 180ms maximum animation is preserved; Android 12+ OS splash unchanged.
- Lottie Android (https://github.com/airbnb/lottie-android): reviewed native animation format and dependency requirements. No Lottie JSON asset or runtime added yet.
- affectUI (https://affectui.com), OrbUI (https://orbui.dev), Scrolltide (https://scrolltide.co/shaders), Impeccable (https://github.com/pbakaus/impeccable): public UI/motion/design references; no paid components copied. Dock surface lighter; update progress follows actual state rather than a perpetual decorative loop. Existing optical shader quality guard retained.
- Blender and Three.js (https://github.com/blender/blender, https://github.com/mrdoob/three.js): reviewed asset/rendering options. Existing native extrusions use a reused coordinate transform; no Blender-generated mesh or Three.js runtime integrated. Blender glTF manual inaccessible during review.

## Device checks (not yet executed)

| Configuration | Check |
|---|---|
| 320, 360, 411 dp phone portrait | six tabs remain reachable, active label legible; no clipped hit areas |
| 600/840 dp portrait tablet | centered capped dock, no unnecessary full-width chrome |
| Landscape phone and 1280x800 head unit | rail remains unchanged; map/HUD and music controls visible |
| RTL layout | moving horizontal selection lens follows mirrored cell order |
| API 30 Android 11 | staged splash, no added startup wait; reduced-motion instant reveal |
| API 31+ | platform splash behavior unchanged |
| API 33+ | layered glass on constrained profiles, optical quality remains capability-gated |
| OTA two releases with same version name | dismiss first; second build code can present independently |
| Download 0%, progress, 100%, ready | exact spoken and displayed progress, existing background download and install unchanged |
| Physical device frame trace | measure frame deadlines and thermal behavior, not infer sustained Hz from code |

No third-party runtime or paid assets introduced. Verify dock contrast over bright maps/artwork and actual animation quality before broad use. Full live-backdrop refraction, true mesh integration and Lottie assets remain future work.
