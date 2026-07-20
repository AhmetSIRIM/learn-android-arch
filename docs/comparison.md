# Three architectures compared

One feature, three presentation architectures, one shared eight-point test
checklist (docs/design-note.md). Everything below is measured against the
same domain layer, the same fake repository, and the same feature contract,
so the differences are architectural, not accidental.

## The checklist, per variant

Every variant covers all eight items. Where the coverage LIVES differs, and
that is the finding.

| # | Checklist item | A: Official UDF | B: Hand-rolled MVI | C: Presenter-as-composable |
|---|---|---|---|---|
| 1 | Initial load | ViewModel test | store test | presenter test |
| 2 | Search success | ViewModel test | store test | presenter test |
| 3 | Empty result | ViewModel test | store test | presenter test |
| 4 | Error surfaced | ViewModel test | store test (+ reducer transition test) | presenter test |
| 5 | Retry with backoff | ViewModel test | store test | presenter test |
| 6 | Debounce | ViewModel test | store test | presenter test |
| 7 | Favorites merged | ViewModel test | store test (+ reducer test) | presenter test |
| 8 | Query restoration | ViewModel test (SavedStateHandle seam) | store test (SavedStateHandle seam) | host test (SavedStateHandle seam) |

## Test count and shape

| | A: Official UDF | B: MVI | C: Presenter |
|---|---|---|---|
| Tests | 13 | 18 | 15 |
| Files | CatalogViewModelTest (8), CatalogDetailViewModelTest (3), CatalogFavoriteMessageTest (2) | CatalogReducerTest (9), CatalogMviViewModelTest (9) | ComposePresenterRuntimeTest (4), CatalogPresenterTest (9), MoleculeCatalogViewModelTest (2) |
| Shape | Sociable ViewModel tests: virtual time + Main-dispatcher swap + collector choreography for the WhileSubscribed pipeline | Two tiers: PURE reducer tests (no coroutines, no time, plain function calls) plus loop tests like A's; the replay test folds the intent log and demands the current state back | Runtime-contract tests for the hand-rolled Molecule core, then checklist tests reading a hot StateFlow; NO Main dispatcher swap because there is no viewModelScope in the presenter |
| Cheapest test to write | none stands out | reducer transitions | reducer-free, but the runtime itself needed 4 tests A and B did not |

Shared foundation (16 tests: use case 4, fake repository 9, backoff 3) plus
one toolchain smoke test brings the suite to 63.

## Boilerplate and LOC (main / test)

| | A: Official UDF | B: MVI | C: Presenter |
|---|---|---|---|
| Main | 678 | 587 | 651 |
| Test | 364 | 302 | 372 |
| What the number hides | includes Navigation 3 wiring and a plain UI-state holder that B and C do not have | densest signal-to-line ratio, but every new capability costs an intent + a reducer branch + an effect arm | includes the 100-line hand-rolled runtime; with the real Molecule library the variant would be the SMALLEST |

LOC is close to a three-way tie; the real difference is WHERE complexity
sits. A spreads it across operators and framework seams, B concentrates it
in explicit types, C moves it into the Compose runtime and keeps the
presenter itself the most readable of the three.

## State restoration

| | A | B | C |
|---|---|---|---|
| Query survives process death | SavedStateHandle.getStateFlow drives the pipeline directly | SavedStateHandle written as an effect, read at store construction | SavedStateHandle bridged through initialQuery + onQueryChangedForSaving |
| Navigation survives process death | YES: @Serializable NavKeys, rememberNavBackStack persists the stack | NO: screen state lives in the store; reopens on the list | NO: same as B |
| The lesson | the framework path gives you the most for free | replayability and restoration are different properties; B has the first, not the second | the presenter cannot know about SavedStateHandle without losing platform independence; the host owns the bridge |

## One-off events

Milestone 3 demonstrated the Channel antipattern empirically: a JVM test
shows an event fired with no active collector is silently lost, then the
state-reduction refactor makes the same test prove delivery. All three
variants ship the conclusion, each in its own dialect: A holds
favoriteSavedMessage in UiState with an acknowledge method, B reduces
FavoriteToggled into the message field and clears it via an intent, C keeps
it as snapshot state inside the presenter. Nobody fires and forgets.

## Navigation

Deliberate asymmetry, kept on purpose: A uses Navigation 3 (library-backed,
predictive back, persisted stack, ViewModels scoped per entry via
decorators); B and C treat which-screen-is-showing as ordinary state (a
when expression, trivially testable on the JVM, replayable in B, but
nothing persists the stack and there are no transition animations). The
home shell itself navigates by state, so the asymmetry is visible INSIDE
one app.

## When each fits

- **A, Official UDF**: teams that want the paved road: framework-blessed
  patterns, hiring familiarity, Navigation 3 integration, docs to point at.
  The cost is that behavior lives diffusely in operator chains and seams.
- **B, hand-rolled MVI**: features where auditability of state transitions
  is worth ceremony: complex flows, undo/replay debugging, strict review
  culture. The reducer is the spec. Cost: every change touches three
  places, and naive teams drown in intent classes.
- **C, presenter-as-composable**: teams already fluent in Compose idioms
  who want presentation logic written in the same language as UI, with
  conditional state lifecycles (remember(id)) that A and B must hand-roll.
  Cost: the runtime magic must be understood by someone on the team; this
  repo's molecule package is that understanding, written down.

## Ecosystem, one paragraph each

**Slack Circuit** is the framework version of Variant C: presenters are
composables returning state, UIs are composables consuming it, and both are
bound by a pluggable Presenter/Ui factory pattern with its own navigation
and state-restoration story. Where our variant hand-wires one presenter
into one ViewModel, Circuit scales the same idea to an app-wide
architecture with code-gen, overlays, and test harnesses (its
`presenterTestOf` is our launchComposePresenter grown up).

**Decompose + MVIKotlin** (often paired) split the problem differently:
Decompose models the app as a tree of lifecycle-aware components that own
navigation and survive configuration changes without ViewModels, while
MVIKotlin supplies the store/reducer machinery inside each component. The
pair is Kotlin Multiplatform-first; the same component tree drives Android,
iOS, and desktop, which is the main reason teams accept its learning curve.

**Orbit MVI** is the pragmatist's MVI: it keeps the single-state,
intent-in/state-out discipline but replaces the hand-rolled loop with a
small DSL (`intent { reduce { } }`) on top of coroutines, and it embraces
side effects as a first-class channel rather than forcing everything into
state. Roughly, Orbit is our Variant B with the boilerplate factored into a
library and the strictness dialed one notch down.

**Square Workflow** is the historical ancestor: state machines composed
hierarchically, renderings emitted to a UI layer, actions fed back; it
proved the reducer-centric model at scale before Compose existed. Its ideas
(composable state machines, renderings as values) visibly seeded Circuit
and Molecule, but Workflow itself predates and does not depend on the
Compose runtime that makes Variant C's version of the idea so small.

## Why MVP and MVC are absent

MVP and MVC assume a view the presenter/controller can hold and drive
(interfaces full of `showLoading()`, `showItems(items)`). Two things ended
that era. First, neither pattern has a lifecycle-safe state holder:
presenters leak or lose state across configuration changes unless every
team reinvents retention, which is exactly what ViewModel standardized.
Second, unidirectional data flow replaced imperative view-driving: a view
that renders one immutable state cannot drift out of sync, and every
variant in this repo is UDF for that reason. Google's architecture-samples
repository, which once maintained MVP branches as first-class options, now
presents the ViewModel/UDF approach only; MVP/MVC remain worth READING as
history, but implementing them here would demonstrate patterns the
platform has deliberately moved past.
