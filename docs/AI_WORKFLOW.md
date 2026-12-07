# AI Workflow Log

How this project was built with AI assistance: one short entry per slice. Decisions themselves live in `DECISIONS.md` (linked, not repeated). Approvals are the commits.

**Tools:** Claude (planning and spec, in a Claude Project) · Claude Code (implementation, guided by `CLAUDE.md`) · Codex (independent diff review, guided by `AGENTS.md`).

**Loop per slice:** plan mode → I approve or adjust the plan → agent implements → build + tests → Codex reviews the diff → I read every line → commit.

---

## Entry template

```
### Slice N: <name>
- Prompt: <the key prompt, one or two lines>
- Agent proposed: <summary of the plan / approach>
- My corrections: <what I changed, rejected or added, and why>
- Validation: <tests added/passing, Codex findings and what I did about them, manual checks>
- Commits: <hash(es)>
```

---

## Phase 0: Planning and spec (before any code)

- **Prompt:** Shared the challenge README, the dataset and recruiter guidance; asked for an approach and system design to discuss before building.
- **AI proposed:** native Compose with MVVM + UDF, a fake API behind an interface, the repository as single source of truth, an injected `Clock`, and a pure `BidValidator`. It profiled the full dataset with a script (time spread, null fields, increments, Buy Now gaps).
- **My corrections:**
  - Rejected a multiplatform reading of "desktop and mobile". The README lists per-stack examples, not a requirement to target several platforms.
  - Buy Now: chose buyer-first (a bid ≥ Buy Now becomes a confirmed purchase) over eBay-style hiding. Later changed sold lots to be **delisted** from the inventory.
  - Found a design gap: the countdown composable was the only thing that knew about expiry, yet sorting and bid availability depend on it. Moved status into the data layer, driven by an expiry ticker that only wakes up when the next auction ends.
  - Added the atomic mutations constraint (`Mutex` on the fake server, versioned updates in the repository) so a car can't be sold twice.
  - Rewrote `CLAUDE.md` principles to cover performance, not just readability.
- **Validation:** decisions checked against the dataset profile (e.g. the $500 increment matches every current bid; lot D-0042 identified as a Buy Now edge case).
- **Artifacts:** `SPEC.md`, `CLAUDE.md`, `AGENTS.md`, `DECISIONS.md`.

---

### Slice 0: Scaffold
- **Prompt:** Read CLAUDE.md and SPEC.md, propose a plan for slice 0 on top of the Android Studio project: files, catalog dependencies and versions, how to read `data/vehicles.json` from outside the Gradle root, and whether the existing `.gitignore` files cover build output.
- **Agent proposed:**
  - Hilt 2.61 + KSP 2.3.15, Navigation Compose 2.10.2 with type-safe routes, `hilt-lifecycle-viewmodel-compose` 1.4.0, Coil 3, kotlinx.serialization, and the test libraries (coroutines-test, Turbine). All versions checked against Maven.
  - `data/` is wired as an extra assets directory through `sourceSets`, with nothing copied.
  - Theme moved to `core/theme`, plus placeholder Inventory/Detail screens and a minimal `@HiltViewModel` that reads the route argument.
  - It flagged three things: a likely Kotlin 2.2 vs. newer-library metadata conflict, that `coil-network-okhttp` is a new artifact, and that placehold.co serves SVG by default.
- **My corrections:**
- **Validation:**
  - `assembleDebug`, `testDebugUnitTest` and `lintDebug` pass. Lint has warnings only: version notices for pins we chose on purpose, and unused template resources.
  - The APK contains `assets/vehicles.json`.
  - On an API 35 emulator: list → detail → rotate (the id survives) → back works, the placeholder color scheme is used (dynamic color off), and there are no crashes.
  - Coil 3.6.3 failed with a metadata error, so it was stepped back to 3.4.0 ([D10](DECISIONS.md#d10-kotlin-stays-on-the-agp-built-in-version-libraries-step-back-instead)).
  - Dynamic color: [D11](DECISIONS.md#d11-dynamic-color-off).
  - `git status --ignored` shows only `.gradle/`, `.idea/`, `build/`, `app/build/` and `local.properties` as ignored.
- **Commits:**

---

### Slice 1: Domain + data
- **Prompt:** Read CLAUDE.md and SPEC.md, propose a plan for slice 1 in two parts with a review stop between them: 1a domain (models, `BidValidator`, schedule normalizer, `Clock` + test clock) and 1b data (DTOs, mapper with the PNG image URL rewrite, `AuctionApi` + `FakeAuctionApi`, repository), with files, signatures and test cases mapped to SPEC §5.
- **Agent proposed:**
  - Domain split into `Vehicle` (doesn't change during an auction) and `Auction` (live, versioned), so the validator and the fake server only need the auction part. Reserve exposed only as `reserveStatus`.
  - The normalizer is a pure function that takes `now`, and it runs inside the fake server, which returns `endsAt` the way a real backend would.
  - Validator check order ([D12](DECISIONS.md#d12-bid-validation-order)); `Clock` as a `fun interface`, with a `TestClock` tied to the coroutine scheduler.
  - 1b: typed API failures inside `Result`, a versioned merge for every repository write (refreshes too), an expiry ticker that wakes only at the next `endsAt`, and a 50-coroutine stress test on real threads for the `Mutex`.
- **My corrections:**
- **Validation (1a):**
  - `assembleDebug` and `testDebugUnitTest` pass. 31 new tests: `BidValidatorTest` (17, including D-0042), `AuctionTest` (6), `AuctionScheduleNormalizerTest` (6, including Dec → Jan and DST), `TestClockTest` (2).
- **Validation (1b):**
  - `assembleDebug` and `testDebugUnitTest` pass. 44 new tests: `AuctionLotMapperTest` (11, including the full dataset read from test resources), `FakeAuctionApiTest` (17, including the concurrency cases and a 50-call stress test on real threads), `DefaultAuctionRepositoryTest` (16, including stale versions and expiry with no per-second emissions).
  - The first run had 8 repository test failures: the repository's `stateIn` ran on a standard test dispatcher, so state hadn't reached `lots.value` when the assertions ran. Fixed by giving the repository an unconfined scope in tests (no change to production code).
  - New decisions: [D14](DECISIONS.md#d14-the-fake-server-owns-end-times), [D15](DECISIONS.md#d15-simulated-network-500-ms-latency-no-random-failures), [D16](DECISIONS.md#d16-placeholder-images-are-requested-as-png).
- **Commits:**

---

### Slice 2: Inventory list, cards, countdown, loading/error
- **Prompt:** Read CLAUDE.md and SPEC.md, propose a plan for slice 2 covering US-1 and US-6: UiState/Action types, the ViewModel's flow pipeline, how the countdown ticks without recomposing the card, and the tests.
- **Agent proposed:**
  - `InventoryUiState` (Loading / Error / Content of `@Immutable` card models with typed raw values; formatting in the UI through `core/format`) and one `Retry` action. Retry needs no state of its own, because the repository goes back to Loading.
  - Pipeline: `repository.lots` → drop Sold → sort "ending soonest" → card models, `flowOn(Default)`, `stateIn(WhileSubscribed(5 s))`.
  - Countdown: the card passes only `endsAt` to `AuctionCountdown`, which reads the clock from `LocalClock` and ticks with `produceState`, waking only when its text can change ([D17](DECISIONS.md#d17-the-clock-reaches-composables-through-localclock), [D18](DECISIONS.md#d18-the-countdown-wakes-only-when-its-text-changes-and-rounds-up)). Status at zero still comes from the repository.
  - Also proposed: routing card clicks through a ViewModel event `Channel`, and a Compose stability config marking `Instant` stable.
- **My corrections:**
- **Validation:**
  - `assembleDebug`, `testDebugUnitTest` (97 tests, 22 new: `TimeLeftTest` 11, `FormattersTest` 2, `InventoryViewModelTest` 9 on a real repository + `FakeAuctionApi` in virtual time, including the 200-lot dataset, expiry re-sorting, no emissions between expiries, retry, delisting after Buy Now, a bid updating the card) and `lintDebug` pass.
  - `connectedDebugAndroidTest` on a Pixel 9 Pro API 35 emulator: `InventoryScreenTest` 5/5 (loading, error + Retry, expired badge replaces the countdown, card click, countdown ticks `00:10` → `00:09`). The tick test first failed: the effect starts one frame after composition, so a 1 s advance landed just short of the first tick. Fixed by advancing 1.5 s (the test was wrong, not the app).
  - Plan change during implementation: the plan said the countdown truncates. Ceiling rounding was used instead, so the text hits `00:00` exactly at `endsAt` and the tick schedule lines up with text changes ([D18](DECISIONS.md#d18-the-countdown-wakes-only-when-its-text-changes-and-rounds-up)).
  - Manual check on the emulator: 200 cards load after the spinner, and the first lot shows `10:00` in the urgent style. The "Reserve not met" badge was invisible (same color as the card) and was changed to `surface`.
  - Recomposition (Layout Inspector), pending: confirm the card's recomposition count stays flat while the countdown text increments. No stability config unless the card recomposes on ticks.
- **Commits:**

---

### Slice 3: Search, filters, sort
- **Prompt:** Read CLAUDE.md and SPEC.md, propose a plan for slice 3 (US-2): how filter state lives in `SavedStateHandle`, how it combines with the repository flow, how the search + filter bar stays pinned while scrolling, and the tests.
- **Agent proposed:**
  - A pure `InventoryFilters` model (query, make, model, body style, min/max price, sort) with `applyFilters`, sort comparators and `validatePriceRange`, all unit-testable without Android.
  - The whole filter object under one `SavedStateHandle` key as `Serializable`, combined with `repository.lots` on `Default`; the search text bypasses the thread hop ([D20](DECISIONS.md#d20-filters-live-in-savedstatehandle-as-one-serializable-object)).
  - The bar placed above the `LazyColumn` (pinned without `stickyHeader`), a divider shown via `derivedStateOf` once scrolled, and scroll-to-top only when the filters actually change (not on rotation).
  - Token search ("2021 civic"), filter options from all listed lots, make → model with the model cleared on a make change, chips with a one-tap ✕, "Clear all", and a "no matches" state with Clear filters.
  - Asked two questions: price filter UI, and where expired lots sort under non-default sorts.
- **My corrections:**
- **Validation:**
  - `assembleDebug`, `testDebugUnitTest` (128 tests, 31 new: `InventoryFiltersTest` 20, `InventoryViewModelTest` +10 including restore from `SavedStateHandle`, a bid re-sorting a price sort, a $20,500 bid removing a lot from a max-$20k filter, expiry under a price sort; `FormattersTest` +1) and `lintDebug` (0 errors, no new warnings) pass.
  - `connectedDebugAndroidTest`: `InventoryScreenTest` 10/10 (5 new: search input, chip ✕, Clear filters, price sheet min > max, bar stays pinned after scrolling to the end).
  - Manual check on the emulator: search "honda", the Under $10k preset, the selected chip label, and rotation keeping filters. Found and fixed: closing the price sheet returned focus to the search field and re-opened the keyboard.
  - Pending manual checks: fast typing in search (cursor stability), the min/max error on device, make → model menus.
  - Noted for slice 6 (US-7): in phone landscape, the pinned bar takes about half the height.
  - New decisions: [D20](DECISIONS.md#d20-filters-live-in-savedstatehandle-as-one-serializable-object), [D21](DECISIONS.md#d21-the-price-sheets-typed-values-are-a-local-draft); D19 extended.
- **Commits:**

---

### Extra: Scroll-to-top button on the inventory list
- **Prompt:** Add a FAB that returns to the top: shown only when the first visible item index is > 5 (`derivedStateOf`), with an enter/exit animation; tap → `animateScrollToItem(0)`; bottom content padding so the last card isn't covered; "Scroll to top" content description in `strings.xml`. One Compose UI test: hidden at the top, appears after scrolling, tapping returns to the first item.
- **Agent proposed:**
  - The FAB lives in `VehicleList` (a `Box` around the `LazyColumn`), not in the `Scaffold` slot, because the `LazyListState` is owned there and the button is meaningless without cards.
  - `derivedStateOf { firstVisibleItemIndex > 5 }`, so scrolling recomposes only when the threshold is crossed. `AnimatedVisibility` with fade + scale.
  - Bottom padding of 16 + 56 (FAB) + 16 dp, always applied, so content doesn't jump when the button appears.
  - A new `ic_arrow_upward` vector drawable, matching the existing icons (no icons dependency).
- **My corrections:**
- **Validation:**
  - `assembleDebug`, `testDebugUnitTest` pass.
  - `connectedDebugAndroidTest`: `InventoryScreenTest` all pass, including the new `scrollToTopButtonAppearsAfterScrollingAndReturnsToFirstCard`.
- **Commits:**

---

### Slice 4: Vehicle detail
- **Prompt:** Read CLAUDE.md and SPEC.md, propose a plan for slice 4 (US-3): UiState/Action types and how the ViewModel observes the lot by id (loading, not found, Expired with its outcome, Sold), a swipeable gallery with a page indicator and no new dependencies, the pinned bottom auction panel and what Bid / Buy Now do before slice 5, which slice 2 components are reused, two-pane readiness, and tests.
- **Agent proposed:**
  - `VehicleDetailUiState` (Loading / Error / NotFound / Content), built from `repository.lots` so the three non-content states stay distinct. It loads only if nothing is loaded yet ([D22](DECISIONS.md#d22-the-detail-screen-loads-the-lots-only-if-nobody-has-yet)).
  - A pure domain `Auction.outcome` for the SPEC §1 end states.
  - The gallery uses `HorizontalPager` from foundation, with Coil sized by layout, dots and a "2 / 5" chip as the only readers of the current page, and the content keyed by vehicle id.
  - The panel is `Scaffold.bottomBar`. Bid / Buy Now follow their final enabled and visible rules, but the Route passes no-op lambdas until slice 5.
  - Reuses `AuctionCountdown`, `ExpiredBadge`, `ReserveBadge`, `StatusBadge` and the formatters, and extracts `Vehicle.displayTitle`.
  - A stateless screen with a nullable `onBack` for a future detail pane.
- **My corrections:**
- **Validation:**
  - `assembleDebug`, `testDebugUnitTest` (142 tests, 14 new: `VehicleDetailViewModelTest` 8 on the real repository + `FakeAuctionApi` in virtual time, `AuctionTest` +5 outcomes, `FormattersTest` +1) and `lintDebug` (no new warnings) pass.
  - `connectedDebugAndroidTest` on a Pixel 10 Pro XL emulator: 22/22. `VehicleDetailScreenTest` is 11 new:
    - an open lot shows its price, countdown and enabled actions
    - Buy now is hidden without a price or once ended
    - an expired lot's outcome is shown and Place bid is disabled
    - a winning lot never says "Sold"
    - the bought confirmation
    - gallery swipe "1 / 3" → "2 / 3"
    - "No reported damage"
    - the grade is read as "Condition 4.2 out of 5" with no progress semantics
    - Retry
    - not found → Back
  - Plan change during implementation: `savedStateHandle.toRoute()` needs a real `Bundle`, so it fails in JVM tests. The ViewModel got an internal primary constructor taking `vehicleId`, and the `@Inject` constructor keeps `toRoute`. No Robolectric.
  - Removed `observeLot`; its 2 repository tests now read `lots` ([D22](DECISIONS.md#d22-the-detail-screen-loads-the-lots-only-if-nobody-has-yet)). Wording decision: [D23](DECISIONS.md#d23-sold-means-buy-now-only).
  - Pending manual checks: a lot expiring with the screen open, rotation (gallery page and scroll), phone landscape (the 4:3 gallery is tall there, noted for slice 6), and D-0042.
- **Commits:**

---

### Slice 5: Bidding + Buy Now
- **Prompt:** Read CLAUDE.md and SPEC.md. Propose a plan for slice 5: Bidding + Buy Now (US-4, US-5), including the ViewModel and Compose UI tests.
- **Agent proposed:**
  - The bid draft (amount, in flight, last error) and the Buy Now dialog state live in `VehicleDetailViewModel` and are `combine`d with `repository.lots`. `BidValidator` re-runs on every emission, so an open sheet turns into "ended" when the lot expires ([D24](DECISIONS.md#d24-the-bid-draft-lives-in-the-viewmodel-errors-show-where-the-buyer-is-looking)).
  - A `MeetsBuyNow` amount changes the submit button to "Buy now $X" and opens the confirmation with [Buy now] / [Edit bid]. It's never placed as a bid.
  - Bid errors show inline in the sheet; Buy Now results come as one-off events (snackbars). Double taps are guarded by an atomic in-flight flag.
  - Stateless `BidSheet` / `BuyNowDialog` in `feature/bidding`, rendered from state by the detail screen.
  - Asked two questions: what the quick chips add to, and how to cover the "disabled after the auction ends (FakeClock)" UI test when the repository's expiry ticker runs in real time on a device.
- **My corrections:**
- **Validation:**
  - `assembleDebug`, `testDebugUnitTest` (160 tests, 18 new: `VehicleDetailViewModelTest` +15 covering pre-fill, quick amounts, TooLow, InvalidIncrement, MeetsBuyNow → dialog → Edit bid, D-0042, the submit flow with its event, double submit, network failure, expiry with the sheet open, Buy Now success, Buy Now after expiry → not available, and a Buy Now network failure; `BidRulesTest` 3) and `lintDebug` (no warnings in changed files) pass.
  - `connectedDebugAndroidTest`: 37/37, 15 new: `BidSheetTest` 8, `BuyNowDialogTest` 3, `VehicleDetailScreenTest` +3, and `VehicleDetailBiddingFlowTest` 1 (real ViewModel + repository + fake server on the dataset: bid → panel shows $34,500 and 10 bids, plus the snackbar).
  - First unit run: 2 failures. With unconfined test dispatchers, the sheet closed one emission before the repository's update arrived. The final state was correct, so the tests now wait for the settled state (noted in D24).
  - SPEC updated: US-4 quick amounts ([D25](DECISIONS.md#d25-quick-bid-amounts-are-totals-below-buy-now)), and §5's Compose UI line now describes how expiry is covered.
  - Pending manual checks: bid and see the list update; D-0042 → purchase offer; Buy Now → bought, and the lot is gone from the list; keep the sheet open on the first lot until it expires (~10 min); rotate with the sheet open.
- **Commits:**


### Slice 6: Polish (branding, landscape, quick wins, README)
- **Prompt:** Read CLAUDE.md and SPEC.md. Propose a plan for slice 6, trimmed to these items in priority order: the OPENLANE palette (values given) with a contrast check for text on brand colors; landscape fixes for the pinned filter bar and the full-height detail gallery; `animateItem()` and 48 dp targets for the chip ✕; the README following SUBMISSION.md, with the challenge README moved to CHALLENGE.md. Out of scope: two-pane and US-8.
- **Agent proposed:**
  - Palette in `core/theme/`, plus neutral roles the given palette left unset (otherwise M3's lavender shows on cards and sheets). Auction colors in one `AuctionColors`, light only, system bars forced to dark icons. White outlined cards, solid status badges, a neutral "Reserve not met" ([D26](DECISIONS.md#d26-openlane-palette-light-only-auction-colors-defined-once)).
  - It confirmed every pair in the palette passes AA, and pointed out that the old Reserve-met badge put blue on `primaryContainer` (4.18:1).
  - A no-dependency `isCompactHeight()`. Inventory: one-row filter bar + an app bar that collapses on scroll. Detail: a side-by-side Row, with capping the gallery height as the fallback ([D27](DECISIONS.md#d27-short-windows-phone-landscape-get-their-own-layouts)).
  - The ✕ can't reach 48 dp inside a 32 dp chip, so a 48 dp target sits on top of it as a sibling ([D28](DECISIONS.md#d28-the-chips--gets-a-48-dp-target-by-sitting-on-top-of-the-chip)).
  - Asked: the extra roles, the card and badge style, Row vs. capped gallery, helper vs. `material3-adaptive`, and who writes the time spent and takes the screenshots.
- **My corrections:**
- **Validation:**
  - `assembleDebug`, `testDebugUnitTest` (163 tests, 3 new in `PaletteContrastTest`: every text pair ≥ 4.5:1, outline ≥ 3:1, and a guard that blue-on-container stays below AA) and `lintDebug` (same 17 pre-existing warnings, none new) pass.
  - `connectedDebugAndroidTest`: 38/38, 1 new (`activeChipClearTargetIsAtLeast48dp`). The existing ✕ test still passes against the overlay target.
  - Checked on a Pixel emulator (API 37) in both orientations:
    - Landscape: the search hint wrapped to two lines in the narrower field, so it's now a single line with an ellipsis.
    - Landscape: the app bar collapses on scroll, so the pinned chrome drops to about 20% of the screen.
    - Detail: the side-by-side layout fits.
    - The bid sheet fits with the keyboard closed. The emulator uses a hardware keyboard, so the soft-keyboard case wasn't reproduced. Both sheets now scroll as a safeguard.
  - Fresh-checkout check: the files a commit would contain, copied into an empty folder with no `local.properties`, build and pass their unit tests following only the README.
  - Process note: a `git stash` round-trip used to set up that check collided with the staged README rename. Nothing was lost (verified byte for byte against the stash), and the rename was re-staged.
  - Pending manual checks: soft keyboard in landscape on a device without a hardware keyboard; TalkBack on the chip ✕ ("Clear Make").
- **Commits:**

### Review round: Codex findings before submission
- **Prompt:** Fix the Codex review findings, one commit each where it makes sense: reject non-digit amounts with "Whole dollars only" instead of stripping them (with tests for `21500.00`, `-500` and an overlong value); make `gradlew` executable in git; close both the dialog and the sheet when a Buy Now from the sheet fails; turn seed read and decode failures into `Result.failure` (rethrowing cancellation); show the sheet's "auction ended" message from the auction state; fix and complete the README; then rerun everything and update the counts.
- **Codex found** (independent review of the committed code; no P0):
  - **P1:** the bid field stripped non-digits, so a pasted `21500.00` became a valid $2,150,000 bid in one tap. The price fields had the same flaw. A slice 5 test had locked the stripping in as intended behavior.
  - **P1:** `android/gradlew` was tracked as `100644`, so `./gradlew` fails on a clean macOS/Linux clone.
  - **P2:** a failed Buy Now started from the bid sheet closed only the dialog; the sheet could hide the error snackbar.
  - **P2:** asset read and JSON decode errors escaped `FakeAuctionApi.getLots()`, so the app could crash instead of showing Retry.
  - **P3:** with an empty amount, the open sheet never said the auction had ended. Plus README gaps: the CLI JDK requirement, images needing internet, and a garbled Buy Now sentence.
  - Concerns to verify, not fixed this round: stale Open state when returning to the app after expiry, the auction panel crowding the details at large font sizes in landscape, TalkBack on the ✕ targets, and the `@Immutable` UI models exposing `List`.
- **Agent did:**
  - Asked how to commit, since CLAUDE.md says I commit and slice 6 was still uncommitted. I committed slice 6 first, then the agent committed one fix at a time, staging only each fix's files.
  - Added one pure `parseWholeDollars` in `core/format/` (`Empty` / `Amount` / `Invalid`, ASCII digits only, up to 7 digits), used by both the bid sheet and the price sheet. Text stays as typed, and the submit button never shows an amount the buyer didn't type.
  - `getLots` catches only `IOException` and `SerializationException`, so cancellation and programming errors still propagate. Nothing is seeded on failure, so Retry reads the asset again.
  - Any failed purchase (not available or network) resets the bidding state, which closes the sheet too. The trade-off: a network error also discards the amount typed in the sheet.
  - `BidSheetUiState.isAuctionEnded` comes from `auction.outcome`. The ended message now takes priority over every other sheet message.
  - Found that I was already editing the README and changed only my working copy: the test counts, the D10 anchor, and a more accurate lint line. The README was left uncommitted for me.
- **My corrections:**
- **Validation:**
  - Clean `assembleDebug`, `testDebugUnitTest` (179 tests, 16 new: `MoneyInputTest` 6, `VehicleDetailViewModelTest` +5, `FakeAuctionApiTest` +4, `DefaultAuctionRepositoryTest` +1) and `lintDebug` (0 errors, the same 17 pre-existing warnings) pass.
  - `connectedDebugAndroidTest`: 42/42, 4 new (`BidSheetTest` +2: whole dollars only, ended with an empty amount; `InventoryScreenTest` +1: a decimal budget; `VehicleDetailBiddingFlowTest` +1: a failed Buy Now from the sheet on D-0042 from the real dataset).
  - The new flow test was run once with the fix reverted: it failed because the sheet was still open, so it does guard the bug.
  - Pending manual checks: background or lock the device across a lot's end time and return to its detail screen; landscape at maximum font size; TalkBack on the ✕ targets.
- **Commits:** `50fafed`, `1dca6db`, `f15da98`, `fb6d045`, `eed2e3b`. The README update is not committed yet.
