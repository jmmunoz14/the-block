# CLAUDE.md

Guidance for AI coding agents working in this repo. Read `SPEC.md` before any change. It defines the scope, the assumptions and the acceptance criteria.

## Context
- OPENLANE take-home: the buyer side of a vehicle auction, native Android.
- This is a prototype in a 3–4 hour timebox. Prefer the simplest thing that meets `SPEC.md`.

## Engineering principles
- **Readable and maintainable first.** Code is reviewed and extended by humans, so it should be idiomatic and easy to navigate. Abstractions must earn their place. No cleverness for its own sake.
- **Correct and performant.** Simplicity never means ignoring performance. Follow the performance rules below.
- Every non-obvious decision should be explainable in one sentence. If it can't be, simplify it or document it in `docs/DECISIONS.md`.

## Stack
- Kotlin, Jetpack Compose, Material 3, single `app` module
- MVVM + Unidirectional Data Flow, Coroutines + Flow
- Hilt (DI), type-safe Navigation Compose, Coil (images), kotlinx.serialization (JSON)
- Tests: JUnit, kotlinx-coroutines-test, Turbine, Compose UI test. **Fakes over mocks.**
- `minSdk 27` (java.time needs 26+). Dependency versions live in `gradle/libs.versions.toml` only.
- **Don't add a dependency that isn't listed here without asking first.**

## Repo layout
```
/ (repo root)      CLAUDE.md, AGENTS.md, SPEC.md, README.md, CHALLENGE.md
  data/            vehicles.json (challenge dataset)
  docs/            DECISIONS.md, AI_WORKFLOW.md
  scripts/         challenge's data generator (not used by the app)
  android/         the Android (Gradle) project: open this folder in Android Studio
```

## Data
- Source of truth: `data/vehicles.json` at the repo root (don't copy or edit it). It's exposed to the app as an asset through `sourceSets`, pointing at the repo-root `data/` folder (one level above the Gradle root: `rootProject.file("../data")`).

## Architecture

```
FakeAuctionApi (assets JSON, delay, in-memory "server")  implements AuctionApi
        ↓ DTOs
DefaultAuctionRepository  implements AuctionRepository   ← single source of truth (StateFlow)
        ↓ domain models
ViewModels: combine repository flows + local UI state → StateFlow<UiState>
        ↓ UiState               ↑ Action
Composables (stateless; screen-level composable collects state)
```

Rules:
- **Single source of truth for auctions:** the repository holds the auction state in a `StateFlow`. Every screen observes it. Never copy vehicle/auction state into a ViewModel and mutate it there.
- `AuctionApi` is the network boundary (`suspend` functions). Swapping in a Retrofit implementation must not touch anything above the repository.
- Only interface what has (or will clearly have) more than one implementation or needs a fake in tests: `AuctionApi`, `AuctionRepository`, `Clock`. Nothing else.
- **Never call `System.currentTimeMillis()`, `Instant.now()` or similar directly.** Always use the injected `Clock`.
- Time has two separate concerns:
  - **Display** (every second): models store `endsAt: Instant` ("until when"). The remaining-time *text* is computed only inside the countdown composable, so only it recomposes on each tick.
  - **Status** (Open → Expired): derived in the data layer from `(endsAt, now)`. The repository combines its lots with an expiry ticker that emits `now` immediately and then **only at the next upcoming `endsAt`** (no per-second ticking). Every screen gets status from the repository, so sorting, badges and bid availability always agree.
- Normalization rules are in `SPEC.md`. Use `Instant`/`Duration` only and never do manual calendar math.
- In tests, the clock must follow the coroutine scheduler's virtual time (a test `Clock` that reads from `testScheduler.currentTime`), so `advanceTimeBy` moves `delay()` and "now" together.
- `BidValidator` is pure Kotlin (no Android imports) and returns a sealed result (`Valid`, `TooLow(min)`, `InvalidIncrement`, `AuctionEnded`, `MeetsBuyNow(price)`). The ViewModel uses it for instant feedback, and the fake API re-validates as the "server" authority.
- **Atomic auction mutations.** Bid and Buy Now must validate and update auction state as one atomic step. Concurrent requests must never overwrite newer state or allow more than one successful purchase of the same vehicle.
  - Server side (`FakeAuctionApi`): a `kotlinx.coroutines.sync.Mutex` wraps *validate + mutate* only. Simulated network `delay()` stays outside the lock.
  - The server increments a per-lot `version` on every mutation and returns the updated lot.
  - Client side (repository): apply results with `MutableStateFlow.update { }` (never read-then-assign), and only replace a lot when `incoming.version > current.version`, so a late response can't roll back newer state.
- Money is whole dollars as `Long`. Never `Double`. Formatting (CAD) lives in one place in `core/`.

## Packages

```
<base package>/
  core/        clock, money formatting, DI modules, theme, shared UI components
  data/        remote/ (AuctionApi, FakeAuctionApi, dto/), repository/, mapper/, schedule/ (normalizer)
  domain/      model/, bidding/ (BidValidator, BidRules)
  feature/
    inventory/ InventoryScreen, InventoryViewModel, InventoryUiState, InventoryAction, components/
    detail/    VehicleDetailScreen, VehicleDetailViewModel, ...UiState, ...Action, components/
    bidding/   BidSheet, BuyNowDialog (UI pieces used by detail)
```

## UDF conventions (every screen)
- `XUiState`: an immutable data class or sealed interface (`Loading` / `Error` / `Content`). It's the only thing the screen renders.
- `XAction`: a sealed interface for user intents. The ViewModel exposes a single `fun onAction(action: XAction)`.
- One-off events (snackbars, navigation after success) go through a `Channel` exposed as a `Flow`, never as state.
- Plain UI events with no logic (e.g. a card click that navigates) are handled in the Route directly. Channels are only for events the ViewModel decides on after logic or async work.
- Split each screen into `XRoute` (gets the ViewModel, collects with `collectAsStateWithLifecycle`) and `XScreen` (stateless; takes state + `onAction`). Provide `@Preview`s for `XScreen` and the key components.
- Keep filter/search state in `SavedStateHandle` so it survives rotation.

## Performance rules
- Never block the main thread: JSON parsing and normalization run on `Dispatchers.Default` (injected, so tests can replace it).
- `LazyColumn`/`LazyGrid` items always have stable `key`s (the vehicle id) and a `contentType` where relevant.
- UI state and models are immutable, so Compose can skip unchanged items. If the Compose compiler reports unstable parameters, prefer `@Immutable` first. `kotlinx.collections.immutable` is fine, but ask before adding it (dependency rule).
- `@Immutable` on UI state/models is fine. Don't add a Compose stability configuration file preemptively: measure recompositions first (Layout Inspector) and add it only for a measured problem.
- Isolate frequently changing state: the countdown ticks inside its own small composable. Use `derivedStateOf` for values derived from scroll state (e.g. a pinned header).
- Filtering and sorting happen in the ViewModel (off the UI thread for the full list), never inside composables.
- Images: Coil with sized requests and a placeholder. No full-size decoding for list thumbnails.

## Testing rules
- Every business rule in `SPEC.md` → a unit test (validator, normalizer, repository).
- ViewModels: tested with Turbine, `FakeAuctionApi`/fake repository and `FakeClock`.
- Compose UI tests cover the bid flow's critical states (button disabled when ended, price updates after a bid).
- Test names describe behavior: `` `bid below minimum returns TooLow with minimum amount` ``.

## Commands
Run from `android/`:
- Build: `./gradlew assembleDebug`
- Unit tests: `./gradlew testDebugUnitTest`
- UI tests (emulator required): `./gradlew connectedDebugAndroidTest`
- Lint: `./gradlew lintDebug`

## How to work in this repo
1. Work **one slice at a time** (see `SPEC.md` §4). Don't start the next slice unprompted.
2. Before writing code, propose a short plan: files to create/change, the approach, open questions. Wait for approval.
3. Keep diffs small and reviewable. No drive-by refactors or reformatting of unrelated code.
4. After implementing, run the build and unit tests and fix failures before reporting back.
5. End with a short summary: what changed, **why** (the reasoning behind each decision), and anything you weren't sure about.
6. Don't commit. Juan reviews and commits. Do suggest a commit message (imperative, ≤ 72 characters).
7. Draft the slice's entry for `docs/AI_WORKFLOW.md` using its template (prompt, proposal, validation). Leave "My corrections" for Juan to fill in. Put new decisions in `docs/DECISIONS.md` and link to them instead of repeating them.
8. If a decision isn't covered by `SPEC.md` or this file, ask. Don't guess.
9. Comments explain *why*, not *what*. No commented-out code, no TODOs without context.
