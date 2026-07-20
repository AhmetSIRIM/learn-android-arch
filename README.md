# learn-android-arch

One non-trivial Android feature implemented three ways, so the
presentation-architecture trade-offs become visible and measurable:

- **Variant A, official UDF**: what the current Android architecture guide
  and Now in Android prescribe (ViewModel + StateFlow + SavedStateHandle +
  Navigation 3).
- **Variant B, hand-rolled MVI**: sealed intents, a pure
  `reduce(state, intent)` function, one StateFlow exit, a replayable intent
  log.
- **Variant C, presenter-as-composable**: a Molecule-style presenter written
  as a `@Composable` function with no UI, on top of a tiny hand-rolled
  `launchMolecule` equivalent.

The shared feature is a searchable catalog with a detail screen: debounced
search, favorites merged into results, failure simulation with retry, and a
query that survives config change and process death. Rich on purpose; a
trivial feature would make the three variants cosmetic renames of each other.

## Mental model

All three variants are unidirectional data flow. They differ in WHERE the
state transition logic lives (ad hoc in ViewModel methods, in a pure reducer,
or in the Compose runtime's recomposition loop) and in WHAT the framework
gives you for free versus what you own.

## Suggested reading order

Read the PRs like chapters, each stacked on the previous one:

1. Foundation: design note, domain model, use case, fake repository, app shell.
2. Variant A: official UDF with Navigation 3.
3. Events versus state: the one-off event antipattern, demonstrated then fixed.
4. Variant B: hand-rolled MVI with a pure reducer.
5. Variant C: presenter-as-composable on a hand-rolled Molecule core.
6. Comparison: the three variants measured against the same test checklist.
7. Self-review and known limitations.

## Trade-offs

| Decision | Chosen | Alternative | Why |
|---|---|---|---|
| Module structure | single :app, packages per variant | multi-module | the lesson is presentation architecture; module graphs would dilute the diff |
| Test stack | JUnit 5 + Kotest assertions, JVM only | instrumented + Compose UI tests | UI tests are JUnit4-bound in current tooling; every state holder is JVM-testable instead |
| Data source | Fake repository with delay/failure knobs | real backend | deterministic loading, error, and retry states in both tests and the running app |
| Merge/order rule | in SearchCatalogUseCase | in each ViewModel | one business rule, three consumers; this is where a use case earns its keep |
| Debounce | per variant, in presentation | in the use case | reaction-to-typing is a UI concern; each variant shows its own idiom for time |
| One-off events | reduced into state (all variants) | Channel/SharedFlow events | milestone 3 demonstrates the dropped-event failure empirically, then fixes it |
| Navigation | Nav3 in Variant A, state-driven in B and C | one shared approach | the asymmetry is the lesson; see docs/comparison.md |
| DI | hand-wired AppGraph object | Hilt | two lines of wiring; a framework would hide what it automates |
| Molecule core | hand-rolled (~100 lines) | app.cash.molecule | seeing the Recomposer, frame clock, and snapshot system is the point of Variant C |

The full analysis, with per-variant test counts and LOC against the shared
checklist, lives in [docs/comparison.md](docs/comparison.md).

## References

- [Android architecture guide](https://developer.android.com/topic/architecture)
- [UI events (official guidance)](https://developer.android.com/topic/architecture/ui-layer/events)
- [ViewModel one-off event antipatterns (Manuel Vivo)](https://medium.com/androiddevelopers/viewmodel-one-off-event-antipatterns-16a1da869b95)
- [Navigation 3](https://developer.android.com/guide/navigation/navigation-3)
- [Molecule](https://github.com/cashapp/molecule)
- [Now in Android](https://github.com/android/nowinandroid)
- [build-your-own-x](https://github.com/codecrafters-io/build-your-own-x)
