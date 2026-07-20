# Self-review and known limitations

A staff-engineer pass over this repo's own code: what is weak, what would
be refactored next, and which edge cases are knowingly unhandled. Ordered
by how much each item would matter in production.

## The biggest gap: nothing ever ran on a device

Every behavioral claim rests on 63 JVM tests plus successful compilation.
The Navigation 3 wiring, the entry-scoped SavedStateHandle path (verified
by inspecting decorator bytecode, not by rotating a phone), predictive
back, snackbar timing, IME interactions: none observed on hardware or an
emulator. The test strategy was a stated constraint (no instrumented
tests), but honesty requires the distinction: the domain and state holders
are TESTED; the UI shell is merely COMPILED.

## Design choices that would not survive production review

- **The fake is the shipped data source, knobs and all.** searchCallCount
  and failuresRemaining exist for tests but ride in the release APK. A real
  app would split the fake used by tests from a demo data source, or gate
  the knobs behind a debug build type.
- **The screens are triplicated on purpose, and it hurts.** Three
  near-identical ~250-line screen files exist so each variant's diff is
  self-contained. The moment this stops being a teaching repo, a shared
  CatalogScaffold(state-projection, event-sink) collapses ~500 lines.
- **The retry pipeline is copy-pasted three times.** The
  retryWhen/catch/onStart block is identical in all variants. Deliberate
  (each variant reads standalone), but the domain layer could own a
  `Flow<T>.retryingOn(backoff)` operator and each variant would keep only
  its trigger wiring.
- **The MVI intent log grows without bound.** A long session accumulates
  every keystroke's QueryChanged forever. Production would ring-buffer it
  or record it only in debug builds; the memory cost is real and the tests
  never run long enough to feel it.
- **module-wide isReturnDefaultValues.** Needed because compose-runtime's
  Android artifact calls android.util.Log on the JVM, but it silences ALL
  unmocked android.* calls in every test, which can hide a real mistake. A
  cleaner cut: move domain + molecule runtime to a pure JVM module where
  the flag is unnecessary. That refactor is also the door to making the
  reducer and presenter reusable outside Android.

## Unhandled edge cases, admitted

- **Toggling a favorite OFF still says "Favorite saved".** The message does
  not distinguish add from remove; the checklist never demanded it and no
  variant bothered. A product would.
- **ExponentialBackoff has no jitter and no delay cap.** Fine against a
  fake; against a real backend under incident, synchronized clients without
  jitter are a thundering herd. The KDoc says so, the code does not do so.
- **Favorites die with the process.** Documented divergence of the fake,
  but it means checklist item 8 (restoration) covers only the query;
  restoring the full user state would need persistence the repo never adds.
- **Detail lookups cannot fail.** getCatalogItem has no failure injection,
  so the detail screens have no error state; a slow or failing lookup shows
  an eternal spinner in every variant.
- **Variant C's event channel is UNLIMITED.** Chosen so trySend never drops
  (milestone 3's lesson), but a wedged presenter under an event-spamming UI
  grows the buffer without bound. Molecule-style designs usually accept a
  bounded buffer plus suspension instead.
- **Timing constants are load-bearing in tests.** DEBOUNCE_AND_A_TICK =
  301 and the 500+999 backoff walk are duplicated across three test files
  and break together if anyone tunes the debounce. Extracting a shared
  test-timing object was skipped and shows.
- **rememberSaveable(enum) in the shell** relies on the default
  autosaver's treatment of Serializable; a custom Saver would be explicit,
  three lines longer, and immune to that assumption.

## What each variant taught against expectations

- Variant A needed the MOST test choreography (dispatcher swap, collector
  on an UnconfinedTestDispatcher, WhileSubscribed warm-up) for the same
  assertions B reads off state.value; the paved road is smooth to build on
  and bumpy to test around.
- Variant B's replay test found no bug here, but writing it forced the
  discovery that replayability and process-death restoration are unrelated
  properties, which the comparison table now states outright.
- Variant C's worst bug never shipped: the leaked global snapshot write
  observer that poisoned OTHER tests. It is documented in the host test
  because the failure mode (cross-test poisoning through a global registry)
  is invisible until test ordering shifts.

## If this repo got one more week

1. A tiny instrumented smoke test per variant (open, search, favorite,
   rotate), accepting the JUnit4 dependency in an androidTest source set
   that the main constraint kept out.
2. The pure-JVM module split described above.
3. A fourth chapter: the same feature on Circuit or with the real Molecule
   library, measured against the same checklist, so the hand-rolled
   variants can be compared against their industrial versions.
