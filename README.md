# The Block: buyer app (Android)

A native Android prototype of the buyer side of a vehicle auction. You can browse the 200-vehicle inventory, search and filter it, open a vehicle, place bids and use Buy Now. Countdowns run live, and lots switch to Expired on their own.

The original challenge brief is in [CHALLENGE.md](CHALLENGE.md).

<p align="center">
  <img src="docs/screenshots/inventory.png" alt="Inventory list with search, filter chips and vehicle cards" width="240" />
  <img src="docs/screenshots/detail.png" alt="Vehicle detail with photo gallery, specs and the pinned auction panel" width="240" />
  <img src="docs/screenshots/bid-sheet.png" alt="Bid sheet with minimum bid, amount field and quick amounts" width="240" />
</p>

## How to Run

**Requirements**

- Android Studio Rabbit 1 (tested). Any version that supports Android Gradle Plugin 9.4 should work. Its bundled JDK is enough when building from the IDE.
- Android SDK Platform 37, which Android Studio offers to install on first sync.
- An emulator or a device running Android 8.1 (API 27) or newer.
- An internet connection for the first Gradle sync (dependencies) and for the vehicle photos, which load from placeholder image URLs. Everything else, including the whole auction backend, runs offline inside the app.

**Android Studio**

1. Clone the repo.
2. In Android Studio, **File → Open** the **`android/`** folder, not the repo root. The Gradle project lives there.
3. Wait for Gradle sync, choose a device, and press **Run ▶** on the `app` configuration.

**Command line** (from `android/`)

You need `ANDROID_HOME` set (or an `sdk.dir` line in `android/local.properties`) and a JDK on your `PATH` (or `JAVA_HOME`) to launch Gradle. The easiest is Android Studio's bundled JDK. Gradle then uses the Java toolchain configured in `android/gradle/gradle-daemon-jvm.properties`.

```bash
# macOS / Linux
./gradlew assembleDebug                # build
./gradlew installDebug                 # install on the connected device/emulator
./gradlew testDebugUnitTest            # unit tests
./gradlew connectedDebugAndroidTest    # UI tests (needs a running emulator or device)
./gradlew lintDebug                    # lint
```

```powershell
# Windows (PowerShell)
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```

No backend server or API keys are needed. The app reads `data/vehicles.json` straight from the repo: Gradle adds the repo-root `data/` folder as an asset source, so the file is never copied.

## Time Spent

Roughly 5 hours of active work (the commit history spans a bit more, including breaks), plus about 40 minutes beforehand writing the spec and the agent setup files, and a final round of fixes from the independent code review.

That's past the suggested 3–4 hours, on purpose. I used AI agents (Claude Code to build, Codex to review) to implement each slice, but I reviewed every diff myself and made sure I understood each layer before moving on, since I'll be extending this code live. The extra time went into review and design decisions, not extra features: I kept the scope to the Must stories, and the Should items are listed below with how I'd build them. My pace also picked up a lot once the workflow settled in: the first slices took over an hour, the last ones about 35 minutes.

## Assumptions and Scope

The full list, with acceptance criteria, is in [SPEC.md §1](SPEC.md#1-assumptions-documented-product-decisions). The ones that shape the experience:

- **Auction times are rebased at launch.** The dataset has only start times, from months ago, so every auction runs 7 days and the schedule is shifted so the first lot ends ~10 minutes after launch, with roughly one more every hour. Each relaunch resets the demo. ([D3](docs/DECISIONS.md#d3-time-normalization))
- **Bidding:** a fixed $500 increment. The minimum is the current bid + $500, or the starting bid when there are no bids. Amounts are whole dollars only: input with decimals, signs or separators is rejected with an inline message, never silently rewritten. Money is stored as `Long` and shown in CAD. ([D5](docs/DECISIONS.md#d5-bidding-rules))
- **Reserve:** the status is shown (No reserve / Reserve not met / Reserve met), never the amount.
- **Buy Now is buyer-first.** A bid at or above the Buy Now price is never placed as a bid. Instead, the app offers to buy the vehicle at the Buy Now price, which is never higher than the bid. A purchase always needs confirmation and removes the lot from the inventory. ([D6](docs/DECISIONS.md#d6-buyer-first-buy-now-purchased-lots-are-delisted))
- **Ended auctions:** an expired lot stays listed with an _Expired_ badge and sorts last. The detail screen shows the outcome (won, reserve not met, no bids).
- **The price filter follows the live price,** so a lot can leave the filtered results after a bid pushes it past your maximum.
- **One local buyer, no accounts.** Bids live in memory and reset on relaunch.

**Out of scope** (per the challenge): auth, seller workflows, checkout and payments, admin.

## Stack

- **Frontend:** Kotlin, Jetpack Compose, Material 3. MVVM with unidirectional data flow, Coroutines + Flow, Hilt, type-safe Navigation Compose, Coil 3, kotlinx.serialization.
- **Backend:** none. An in-process `FakeAuctionApi` plays the server: it reads the JSON, adds latency, and validates and applies bids atomically. It sits behind the `AuctionApi` interface, so a Retrofit client could replace it without touching anything above the repository.
- **Database:** none. Auction state is held in memory by the repository, the single source of truth.

## What I Built

- **Inventory:** cards with photo, title, odometer, location, live price, bid count, countdown, reserve status and title warnings. Loading, error (with Retry), empty and no-matches states. Any load failure, including a missing or unreadable dataset, ends in the Retry state rather than a crash.
- **Search, filters and sort:** a text search plus make → model, price (presets or a custom range), body style, and four sort orders. The filter bar stays pinned, and filters survive rotation and process death.
- **Vehicle detail:** a swipeable photo gallery, specs, condition, damage notes and dealership. A pinned auction panel shows price, time left, reserve and the actions.
- **Bidding:** a bid sheet with the minimum-bid hint, quick amounts, inline validation (whole dollars, $500 steps, minimum bid) and a submit state that guards against double taps. If the auction ends while the sheet is open, it says so and disables bidding.
- **Buy Now:** a confirmation dialog. A purchase delists the lot. If a purchase fails (for example, the auction ended in the meantime), the overlays close and the reason is shown.
- **Live time:** countdowns tick inside their own small composable, so a card never recomposes for a tick. Lots flip to Expired at their end time across every screen, without a refresh and without per-second work in the data layer.
- **Polish:** the OPENLANE palette, contrast-checked to WCAG AA. Dedicated phone-landscape layouts, 48 dp touch targets, TalkBack labels, and animated list changes.

## Notable Decisions

The full log is in [docs/DECISIONS.md](docs/DECISIONS.md), and how AI was used slice by slice is in [docs/AI_WORKFLOW.md](docs/AI_WORKFLOW.md).

- **The repository is the single source of truth.** Every screen observes one `StateFlow` of lots, so a bid shows up in the list and on the detail screen at once, with no state copied into ViewModels. ([D2](docs/DECISIONS.md#d2-fake-api-behind-an-interface-the-repository-is-the-single-source-of-truth))
- **Two kinds of time.** The display countdown ticks every second inside one composable. Status (Open → Expired) comes from the data layer, which wakes only at the next auction's end time, so sorting, badges and bid availability always agree. ([D4](docs/DECISIONS.md#d4-two-kinds-of-time-display-vs-status), [D18](docs/DECISIONS.md#d18-the-countdown-wakes-only-when-its-text-changes-and-rounds-up))
- **Atomic auction mutations.** The fake server validates and applies each bid or purchase under a mutex and bumps a per-lot version. The client only accepts newer versions, so concurrent bids can't both win, two Buy Now calls can't both succeed, and a late response can't roll back newer state. ([D7](docs/DECISIONS.md#d7-atomic-auction-mutations))
- **An injected clock everywhere.** Nothing reads the system time directly. Tests run on virtual time, so "advance 10 minutes, the lot expires" runs instantly and deterministically.
- **No Paging 3.** 200 local items don't need it, and `PagingData` snapshots fight live bid updates. ([D8](docs/DECISIONS.md#d8-no-paging-3))
- **Fakes over mocks** in tests, and a single `BidValidator` shared by the UI (instant feedback) and the fake server (the authority). ([D9](docs/DECISIONS.md#d9-testing-with-fakes-over-mocks), [D12](docs/DECISIONS.md#d12-bid-validation-order))
- **Landscape without a two-pane layout.** Short windows get a one-row filter bar with a collapsing app bar, and a side-by-side detail screen. ([D27](docs/DECISIONS.md#d27-short-windows-phone-landscape-get-their-own-layouts))
- **Separate builder and reviewer agents.** Claude Code implemented each slice; Codex reviewed independently. That review caught a bug the builder's own tests had locked in: pasting `21500.00` into the bid field stripped the period and produced a $2,150,000 bid. Input is now rejected instead of rewritten. ([AI_WORKFLOW.md](docs/AI_WORKFLOW.md))

## Testing

- **Unit tests (179)**, JVM only, with fakes and virtual time:
  - Bid validator and bid rules, including the D-0042 edge case where the minimum bid already equals Buy Now.
  - Whole-dollar input validation (decimals, signs, overlong values are rejected).
  - Schedule normalizer, including the Dec → Jan rollover.
  - Mapper.
  - Fake API concurrency: two simultaneous Buy Now calls, equal bids racing, a bid racing a purchase.
  - Fake API load failures (unreadable or invalid dataset) surface as errors, not crashes.
  - Repository: version ordering, expiry ticking only at end times.
  - Both ViewModels with Turbine.
  - Filters, formatters and countdown formatting.
  - Palette contrast.
- **Compose UI tests (42)**, on an emulator:
  - Inventory states, search, filter chips (including the 48 dp ✕ target), pinned bar and scroll-to-top.
  - Detail states and outcomes.
  - Bid sheet and Buy Now dialog, including a failed purchase started from the bid sheet.
  - An end-to-end bid on the real dataset: the panel price and bid count update.
- `lintDebug` passes with no errors. Most remaining warnings are notices about newer dependency versions, pinned on purpose to stay compatible with Kotlin 2.2 ([D10](docs/DECISIONS.md#d10-kotlin-stays-on-the-agp-built-in-version-libraries-step-back-instead)); the rest are leftovers from the project template (unused resources, a redundant manifest label).
- **Manual checks:** portrait and landscape on a Pixel emulator, rotation with sheets open, a lot expiring with the detail screen open, a fresh clone built by following only this README.

## What I'd Do With More Time

- **List-detail two-pane layout** for tablets, foldables and large landscape windows (US-7 "Should"). The detail screen is already stateless with an optional back action, ready to sit in a pane.
- **"My bids"** (US-8): a "You're leading" badge and a filter for lots I bid on.
- **Dark theme.** The palette is centralized, so this is mostly a second color scheme plus a contrast pass.
- **Outbid simulation:** the fake server occasionally places competing bids.
- **Watchlist**, and a **"My purchases"** screen for lots bought with Buy Now.
- **Persistence** with Room, so bids survive a relaunch.
- **A real backend:** a Retrofit `AuctionApi`, with websocket updates for live prices.
- **Server-side paging and filtering** once the inventory is large.
- **Modularization** (`core`, `data`, `feature-*`) once the app grows past one team.
