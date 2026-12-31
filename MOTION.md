# Precision motion

Motion communicates a state change, origin, hierarchy, gesture or progress. It never delays new manoeuvres or hides critical information.

Use existing LumaMotionTiming, LumaContinuityMotion and Compose native animation APIs. Standard premium curve: cubic-bezier(0.22, 1, 0.36, 1). Existing timing reference: 120 ms feedback, 280 ms contextual transition, 420 ms continuity and 160 ms settle. Shorten or snap when functionally required. Springs only for user-driven spatial settling, no gratuitous bounce. Retarget from current visual value; do not queue stale GPS numbers. Use same-place tabular digits/NumberFlow-inspired transitions for noncritical stable data. Speed/turn/alerts must show authoritative data promptly, no animated intermediate fake readings.

Keep map surfaces mounted; transitions should not force another map renderer or recreate SDK Navigator. Prefer transforms and draw-local state over relayout/recomposition; origin-aware search opens from actual affordance; map controls remain operable. No WebView/React animation runtime. Honor system animation scale/reduced motion, refresh modes, memory and thermal state. Head unit defaults to minimum effects and stable frame pacing; modern tablets/phones get advanced shaders only when supported. Display refresh is not evidence of achieved animation fps.

Measure before claiming improvement: startup, frame time/jank, CPU/GPU, memory, thermal, battery, sustained route + music. Test portrait/landscape, keyboard, high font scale, TalkBack and reduced motion.
