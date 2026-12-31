# Native reference audit: LumaNAV
Reviewed upstream README, license and representative source/instructions, not copied runtime code. Licenses below are repository-level observations; recheck individual files and notices before reuse. This batch adopts principles only; no web runtime or new third-party dependency.

| Resource | License observed | Reviewed source / adaptation |
|---|---|---|
| [Impeccable](https://github.com/pbakaus/impeccable) | Apache-2.0 | skill/reference/audit.native.md, android.md, critique-rubric.md: native accessibility, appearance, performance, conformance, adaptivity. Web browser detector cannot validate Compose. |
| [Taste Skill](https://github.com/Leonxlnx/taste-skill) | MIT | skills/taste-skill/SKILL.md: deliberate art direction, no copied template or browser hooks |
| [Unslop Anything](https://github.com/erkamyaman/unslop-anything) | MIT | skills/unslop-anything/SKILL.md: fix task/interaction defects before decoration |
| [UI Skills](https://github.com/ibelick/ui-skills) | MIT | src/ui/playbook/spring-vs-ease-demo.tsx; README migration to ibelick/skills; choose ease vs spring by task |
| [UI/UX Pro Max](https://github.com/nextlevelbuilder/ui-ux-pro-max-skill) | MIT | .claude/skills/ui-ux-pro-max/SKILL.md: tokens, target sizes, contrast and discipline |
| [Hallmark](https://github.com/Nutlope/hallmark) | MIT | skills/hallmark/SKILL.md: hard visual quality floor and single hierarchy |
| [Make Interfaces Feel Better](https://github.com/jakubkrehel/make-interfaces-feel-better) | MIT | skills/make-interfaces-feel-better/SKILL.md: optical alignment, hit areas, small meaningful corrections |
| [LottieFiles Motion Design Skill](https://github.com/LottieFiles/motion-design-skill) | MIT | skills/motion-design/SKILL.md: timing and meaning, not ornamental motion |
| [NumberFlow](https://github.com/barvian/number-flow) | MIT | packages/number-flow/src/index.ts and formatter.ts: keyed place-value digits, stable symbols; adopt for noncritical labels only |
| [Motion](https://github.com/motiondivision/motion) | MIT | packages/motion-dom/src/animation/generators/spring.ts: interruption-aware native spring, not bounce by default |
| [Bézier Easing](https://github.com/gre/bezier-easing) | MIT | src/index.js: precise curve; Compose CubicBezierEasing already appropriate |
| [Torph](https://github.com/lochie/torph) | MIT | packages/torph/src/lib/text-morph/plugins/numbers.ts: place value and retargeting, no false speed readings |
| [GSAP Skills](https://github.com/greensock/gsap-skills) | MIT for skills | skills/gsap-performance/SKILL.md: draw/compositor transforms; GSAP runtime separate license, not used |
| [Embla](https://github.com/davidjerleke/embla-carousel) | MIT | packages/embla-carousel/src/components/ScrollBody.ts: gesture settle; native pager |
| [Paper Shaders](https://github.com/paper-design/shaders) | Apache-2.0 | fluted-glass.ts, shader-mount.ts: bounded pixel budget and static-loop stop; native AGSL only on supported hardware |
| [Liquid Glass React](https://github.com/rdev/liquid-glass-react) | MIT | src/shader-utils.ts: signed distance and edge refraction concept; do not transplant WebGL |
| [React Bits](https://github.com/DavidHDev/react-bits) | MIT + Commons Clause | GlassSurface.tsx: material/refs concept only; restriction makes direct code adoption inappropriate without further review |
| [Lucide](https://github.com/lucide-icons/lucide) | ISC and upstream notices | icons/navigation.svg: consistent 24 px geometry, native original vector paths; no asset copied |
| [D3 Shape](https://github.com/d3/d3-shape) | ISC | src/arc.js: parametric arcs; use native Canvas/Path |
| [Cult UI](https://github.com/nolly-studio/cult-ui) | MIT | apps/www/registry/default/ui/dynamic-island.tsx: compact context, no copy of proprietary interface |
| [affectUI](https://github.com/flohoeller/affectui) | MIT | motion/number-ticker.tsx: stable numeric transitions, irrelevant React UI not adopted |
| [Animate UI](https://github.com/imskyleen/animate-ui) | MIT + Commons Clause | packages/react/src/primitives/radix-ui/collapsible/collapsible.tsx: semantics and motion; reference only |

Previously shared public-apis repository is a directory, not one licensed navigation feed. Do not replace navigation/GPS or add indiscriminate network dependencies from it; individually verify provider terms, provenance, latency, availability and safety.
