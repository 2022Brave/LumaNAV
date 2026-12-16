# LumaNAV native assets and reliability v6

Baseline: OTA 794.

- **Blender:** original generator exports GLB and the same triangulated mesh in JSON. Android development CI installs Blender on cache miss, generates both assets, validates the geometry and GLB header, and verifies that both are packaged in the APK. Cache keyed by generator source. The native marker projects the actual mesh into one cached 80×96 bitmap; it is not a live, depth-integrated map layer. The previous marker remains a fallback for local builds or unavailable assets. Blender could not be executed in this editing environment; CI is the first execution gate.
- **Font:** Manrope variable TTF, unmodified Git blob 75274da58537d6123b14f2cd0c355ad4681fc2b3, obtained from https://github.com/google/fonts/tree/main/ofl/manrope . Original SIL OFL 1.1 notice included in APK assets. New family used for secondary labels/body; original Space Grotesk retained for instruments; pre-26 fallback. Fontshare license reference: https://fontshare.com/licenses/sil-ofl . No proprietary freeware redistributed.
- **Lottie:** original local accent animation in legacy splash, follows existing 180 ms reveal, does not await composition or extend boot duration. Static canvas fallback, reduced-motion behavior preserved. Android 12+ platform splash unchanged. Reference https://github.com/airbnb/lottie/blob/master/android-compose.md .
- **Glass:** source-luminance-aware transmission in production artwork refraction. True arbitrary live-background sampling is not provided by a view RenderEffect; do not distort driving-map labels. Reference https://developer.android.com/develop/ui/views/graphics/agsl/using-agsl .
- **Media:** token-bound notification, verified system owner, scoped physical skip, then direct transport if prior paths reject; no automatic duplicate action after acceptance. Unit tests cover order.
- **External navigation:** bounded retry after a failed notification snapshot; no polling or fabricated geometry.
- **Continuity:** stable opacity and axis-neutral scale when chrome re-parents.
- **Android Auto:** ignore empty/out-of-range viewport rectangles during host resize.
- **Performance:** generated geometry bounded to 1200 triangles, cached screen-space render, no per-fix mesh rendering or extra GL context. Existing adaptive map/thermal budgets retained. Measure sustained frame rate and power on physical devices.

Development CI changes only concern asset generation/cache/validation; signing and OTA publication logic unchanged. Stable/local builds without generated assets retain fallback. Verify CI first, then real marker appearance, font fit, splash on API 30 and newer system splash, media transport across players, navigation notification recovery, orientation transitions, glass contrast, head-unit viewport and frame/thermal behavior. World-depth mesh, arbitrary live map backdrop refraction, external route geometry and measured 120 Hz remain open.
