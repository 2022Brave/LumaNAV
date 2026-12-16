# Tivollem motion design resource adoption

Source: https://tivollem.com/res/9qagqmj/guide (reviewed December 16, 2026).
Primary implementation reference: https://github.com/LottieFiles/motion-design-skill/blob/main/skills/motion-design/SKILL.md (MIT) and its director/context-adaptation.md.

LumaNAV applies the premium, low-density motion personality, bounded responsive timing, faster dismissal, and reduced-motion/power fallbacks. The existing signature Laminar easing is retained; duration choices are adapted for automotive readability rather than copying a generic video timeline. New timing policy: quick 120 ms, standard 280 ms, reveal 420 ms, exit 160 ms. OTA progress and release-notes reveal/dismiss use these timings; completion Lottie is static under constrained conditions. Orientation chrome uses a small, opaque transform only; no duplicated map or repeated animation loop. Critical navigation text and control availability remain independent of motion.

Guide triage: three.js, GSAP and Motion are reference candidates for off-device motion/lighting studies; they are web libraries, not Android runtime dependencies. Shap-E is an offline experimental asset candidate, not needed for the already generated Blender mesh. AffectUI is a React workflow-status reference, not installed. Remotion/HyperFrames suit product demos rather than driving UI. Codex/plugins, image/speech skills, Figma, Hatch Pet, game studio, Sora sample, openai.fm, Whisper and Apps SDK are not needed for this Android update. No external animation assets, API calls or paid dependencies added.

CI verifies timing unit tests; visual acceptance requires checking OTA ready, notes expand/collapse, reduced motion, battery saver, thermal constraints and repeated portrait/landscape changes. Current implementation does not certify actual refresh rate, live 3D mesh or arbitrary backdrop optics.
