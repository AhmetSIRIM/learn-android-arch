# Design note: one feature, three presentation architectures

Status: accepted. Written before any variant code, so every variant is held
to the same contract instead of the contract drifting toward whichever
variant was built first.

## The feature

A searchable catalog of musical instruments with a detail screen.

- Search with debounce (300 ms); a blank query shows the full catalog.
- Each item has a favorite toggle. Favorite state MERGES into search
  results: favorites first (alphabetical), then the rest (alphabetical).
  State therefore has two sources to coordinate: the search results and the
  favorites set.
- The repository simulates failures; the UI offers retry, and retries back
  off exponentially.
- Loading, error, and empty states are all reachable.
- The search query survives configuration change AND process death.

The feature is rich on purpose. A trivial feature would make the three
variants cosmetic renames of each other; the differences only become visible
when state has multiple sources, a failure path, and a persistence
requirement.

## Screens

1. **Home**: lists the three variants; tapping one opens that variant's
   catalog screen. Pure shell, no business logic.
2. **Catalog** (per variant): search field, result list with favorite
   toggles, loading indicator, error state with retry button, empty state.
3. **Detail** (per variant): opened from a list item; shows the item and its
   favorite toggle.

## Canonical states

Every variant renders the same conceptual UI state, whatever shape its
holder gives it:

| State | Trigger | Visible |
|---|---|---|
| Loading | query changed (after debounce), retry | progress indicator |
| Content | search succeeded, at least one match | ordered list |
| Empty | search succeeded, zero matches | "no results" message |
| Error | search failed after retries exhausted or immediately surfaced | message + retry button |

Favorites render inside Content as a flag per row; toggling never destroys
the list.

## Canonical intents

The user can: change the query, toggle a favorite (list or detail), open an
item, navigate back, retry after an error. Variant B names these as a sealed
Intent hierarchy; Variants A and C express them as method or lambda calls.
The SET is identical across variants; only the encoding differs.

## Layer boundaries (the load-bearing decision)

- **Debounce is presentation.** How long to wait before reacting to
  keystrokes is a UI concern; a CLI front end would pick a different value
  (or none). Each variant implements its own debounce so the comparison
  shows how each architecture expresses time-based operators.
- **Merging and ordering are domain.** "Favorites first, then alphabetical"
  is a business rule that must hold on every front end, so it lives in
  SearchCatalogUseCase. This is where a use case earns its keep instead of
  being a passthrough; without this rule the use case would be ceremony.
- **Delay and failure are data.** FakeCatalogRepository owns simulated
  latency and failure injection so tests control them deterministically.
- **Retry policy is domain, retry TRIGGER is presentation.** The backoff
  schedule (base delay, factor, max attempts) is a policy value object all
  variants share; deciding when to resubscribe is each variant's job.

## Shared foundation (variant-agnostic)

- `CatalogItem`, `CatalogEntry` (item + isFavorite): the domain model.
- `CatalogRepository`: search (suspend, can throw) + favorites
  (Flow<Set<Id>>) + toggle.
- `SearchCatalogUseCase`: searches once per query, then re-orders as
  favorites change. One Flow out; errors propagate to the collector.
- `FakeCatalogRepository`: in-memory catalog, controllable delay,
  controllable failure injection. Named a Fake because it carries working
  logic, not canned answers.
- `ExponentialBackoff`: pure policy value (delays as a function of attempt).

## Shared test checklist

Identical for all variants so the comparison PR can cite numbers rather than
vibes. Each variant must cover:

1. Initial load shows the full catalog.
2. Successful search shows matching items.
3. A query with zero matches produces Empty.
4. A failing search produces Error.
5. Retry after error succeeds (backoff respected).
6. Query change is debounced (rapid typing = one search).
7. Favorite toggle merges into results: favorites first, then alphabetical.
8. The query is restored after recreation (process-death simulation).

## Constraints

- Local JVM tests only: JUnit 5 (Jupiter) + Kotest assertion DSL via the
  de.mannodermaus.android-junit5 plugin. Compose UI tests and instrumented
  tests are out of scope (JUnit4-bound in current tooling). Every
  ViewModel/reducer/presenter must be JVM-testable without Android framework
  classes.
- Single :app module; each variant in its own package. Multi-module is a
  deliberate scope cut.
- Minimal dependencies: coroutines, lifecycle/ViewModel, Navigation 3 (for
  Variant A only), Compose runtime. No DI framework; constructor wiring by
  hand shows what DI frameworks automate.

## Non-goals

- No real backend, no persistence beyond SavedState (favorites reset on
  process death; the query does not).
- No multi-module split, no DI framework, no Compose UI tests.
- MVP/MVC are documented in the comparison chapter but not implemented.
