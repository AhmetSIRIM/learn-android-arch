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
| TODO | filled in as the milestones land | | |

## References

- [Android architecture guide](https://developer.android.com/topic/architecture)
- [build-your-own-x](https://github.com/codecrafters-io/build-your-own-x)
