# CLAUDE.md — Recipe Explorer

An Android recipe browser (Kotlin, XML views, MVVM) on the DummyJSON recipes API, built as the Star Media Group Senior Mobile Developer practical test.

**Read `docs/PLAN.md` first.** It holds the locked stack, architecture, design system, features and the step list. The mockups linked there are the visual spec.

## Rules

- **Work step by step.** Do one plan step, then stop for the owner to test. Commit and push only after they approve. Never batch steps.
- **Layouts:** our own layouts are ConstraintLayout or LinearLayout only. Never FrameLayout or RelativeLayout. Framework views that are FrameLayouts internally are fine (FragmentContainerView, MaterialCardView, NestedScrollView).
- **Comments:** concise, and only for the non-obvious *why*.
- **Commits:** a title line (≤ 60 chars, imperative) and a description body (what and why).
- **Git identity:** repo-local `ajoshua738 <adrianjoshua738@gmail.com>`. Never change global git or gh config.
- **No new libraries** beyond the plan's list without asking.
- **Sticker views** (hard shadow drawn inside the view): set all four paddings explicitly, end and bottom larger by the shadow (`shadow_offset`), so content centres on the visible face. A side left unset takes the layer-list background's insets, shadow included.
- **UI:** colours from theme attributes, text from `TextAppearance.Recipe.*`, copy in `strings.xml`. No inline sizes, fonts or hex colours in layouts. Every server-backed view ships with its loading, empty and error states.
- **Data:** the UI observes Room only; the network writes into Room. Network calls go through `safeApiCall`.
- **Schema changes** need a Room migration and the exported schema in `app/schemas` (v2 added `cook_progress` and `completions`).
- **Shared empty states:** `ViewStateMessageBinding.show(...)` keeps `onAction` as its last parameter, so a trailing lambda is the main action.

## Commands

```bash
./gradlew assembleDebug        # build
./gradlew testDebugUnitTest    # unit tests
./gradlew lint                 # lint
./gradlew installDebug         # install on the running emulator
./gradlew connectedDebugAndroidTest  # Espresso UI tests (needs a running emulator)
```
