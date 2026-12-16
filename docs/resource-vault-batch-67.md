# Resource-driven native UI batch

Reviewed:
- https://github.com/motiondivision/motion and https://motion.dev/docs/react-transitions — value-specific transitions and physics-based springs. Original Compose implementation: independent fixed-layout slider visual scales; interrupted orientation settling.
- https://github.com/franciscop/ola — real-time numeric interpolation concept, used as design context for visual-state retargeting, not imported.
- https://github.com/pbakaus/impeccable — design critique and audit framework; applied to HUD primary/secondary hierarchy and preserving touch targets.
- https://scrolltide.co/shaders — public glass and lens visual descriptions only. Original native artwork shader edge feathering; no paid shaders or source copied.
- https://amirmushich.com/lab/liquid-glass/ — inaccessible in this review; no implementation attributed to it.

No third-party runtime, subscription, assets, or copied code added. Existing Compose and AGSL paths retained. Verify slider touch/accessibility and reduced motion, repeated rotations, native next-turn hierarchy and artwork glass on API 33+; assess GPU cost and frame pacing on physical devices. Native artwork sampling is not live map/window backdrop refraction. Full vertical road-level discrimination remains unresolved; contiguous ramp/bridge regression test guards misleading hints.
