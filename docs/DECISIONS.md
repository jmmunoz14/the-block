# Decisions

Short records of notable decisions: context → decision → consequence. Scope and acceptance criteria are in `SPEC.md`.

## D1. Native Android with Jetpack Compose, MVVM + UDF
- **Context:** the challenge allows any stack. The role is Android.
- **Decision:** a single-module Compose app. Each screen exposes one immutable `UiState`, takes user intents as `Action`s, and sends one-off events through a `Channel`.
- **Consequence:** predictable state that's easy to test. Modularization is deferred (overkill for the timebox) and listed as future work.
- **Clarification (slice 2):** navigation clicks are plain UI callbacks from the Route, not Actions. The `Channel` is only for events the ViewModel decides on (e.g. after a bid succeeds).

## D2. Fake API behind an interface; the repository is the single source of truth
- **Context:** no backend is provided, but the bid state must update everywhere.
- **Decision:** `FakeAuctionApi` implements `AuctionApi` (suspend, `Result`, simulated latency). The repository holds auction state in a `StateFlow` that every screen observes.
- **Consequence:** a bid updates the list and the detail screen at once. A Retrofit implementation can replace the fake without changes above the repository.

## D3. Time normalization
- **Context:** the dataset has only synthetic `auction_start` values (Mar 31 – Apr 6), with no end time and no timezone. Lots with bids span the whole range.
- **Decision:** a 7-day duration. All times are shifted by one `Duration` at launch so the first lot ends 10 minutes after launch. There's no "upcoming" state.
- **Consequence:** existing bids stay consistent, an auction ends roughly every hour, and the demo is reproducible. `Instant`/`Duration` math handles month and year rollovers.

## D4. Two kinds of time: display vs. status
- **Context:** the countdown text changes every second, but sorting, badges and bid availability only change when an auction ends.
- **Decision:** the countdown composable ticks for display only. The repository derives Open/Expired from `(endsAt, now)` using an expiry ticker that wakes up only at the next `endsAt`.
- **Consequence:** no per-second recomposition of lists. Every screen agrees on status. Tests use a clock tied to virtual time.

## D5. Bidding rules
- **Decision:** a $500 increment, and bids must be multiples of $500 (every current bid in the dataset is). Reserve **status** is shown, never the amount. A pure `BidValidator` returns a sealed result.
- **Consequence:** rules are trivially unit-testable and match the data.

## D6. Buyer-first Buy Now; purchased lots are delisted
- **Context:** what should happen when a bid reaches the Buy Now price?
- **Decision:** a bid ≥ Buy Now is never placed as a bid. The buyer is offered the purchase at the (lower or equal) Buy Now price, with confirmation. A purchased lot is removed from the inventory. Expired lots stay, marked "Expired."
- **Consequence:** the buyer never overpays or loses a car they could have bought outright. Invariant: `current_bid < buy_now_price`.

## D7. Atomic auction mutations
- **Context:** check-then-act races could lose bids or sell a car twice.
- **Decision:** the fake server wraps validate + mutate in a `Mutex` (latency outside the lock) and versions each lot. The repository applies results with `update { }`, and only when the version is newer.
- **Consequence:** at most one purchase per vehicle, and late responses can't roll back state. In production this would be a DB transaction or optimistic locking.

## D8. No Paging 3
- **Context:** 200 local items.
- **Decision:** load everything and filter in the ViewModel.
- **Consequence:** simpler code, and no conflict between `PagingData` snapshots and live bid updates. With a real backend: server-side filtering + Paging 3 with a `RemoteMediator` + Room as the source of truth.

## D9. Testing with fakes over mocks
- **Decision:** `FakeAuctionApi`, a fake `Clock`, Turbine for flows, and Compose UI tests for critical bid states.
- **Consequence:** tests check behavior, not call order, and survive refactors.

## D10. Kotlin stays on the AGP built-in version; libraries step back instead
- **Context:** AGP 9.4.1 ships with Kotlin 2.2.10. The 2.2 compiler can read library metadata up to 2.3. Coil 3.5 and later are built against `kotlin-stdlib` 2.4 and fail to compile. They also pull Compose 1.11–1.12, which is ahead of the BOM.
- **Decision:** keep the toolchain from the template (Kotlin 2.2.10) and pick library versions that work with it: Coil 3.4.0 (stdlib 2.3.10) and kotlinx.serialization 1.9.0.
- **Consequence:** the toolchain stays as the template generated it, and nothing forces a compiler upgrade mid-timebox. Lint reports newer versions, and we ignore those warnings on purpose. Upgrading Kotlin, and then the libraries, is listed as future work.

## D11. Dynamic color off
- **Context:** on Android 12+, Material You dynamic color replaces the theme's colors with colors from the user's wallpaper.
- **Decision:** `TheBlockTheme(dynamicColor = false)` by default. Screens use only `MaterialTheme.colorScheme` roles, never hardcoded colors.
- **Consequence:** the brand palette always applies, and changing it means editing only `core/theme/`.
- **Superseded (slice 6) by [D26](#d26-openlane-palette-light-only-auction-colors-defined-once):** the theme is now light-only and the dynamic-color code is gone.

## D12. Bid validation order
- **Context:** an amount can break more than one rule at once (for example, too low *and* not a multiple of $500, or at Buy Now *and* not a multiple).
- **Decision:** `BidValidator` checks in this order: `AuctionEnded` → `TooLow(min)` → `MeetsBuyNow(price)` → `InvalidIncrement` → `Valid`. It reports `AuctionEnded` when the status isn't Open **or** the clock is at or past `endsAt`.
- **Consequence:** `TooLow` can never hide a purchase, because the minimum is always ≤ Buy Now (D-0042 is the case where they're equal). A buyer who types any amount ≥ Buy Now gets the purchase offer. Checking the clock means a bid is rejected even before the repository's status catches up.

## D13. Unknown title status
- **Context:** the dataset only has `clean`, `rebuilt` and `salvage`, but a real feed could send other values.
- **Decision:** `TitleStatus.Unknown` instead of failing the whole load. The UI shows it as "Title status unverified."
- **Consequence:** one unexpected value can't break the inventory, and the buyer still sees that the title wasn't confirmed.

## D14. The fake server owns end times
- **Context:** the dataset has no end times, and something has to turn `auction_start` into `endsAt` (D3).
- **Decision:** `FakeAuctionApi` normalizes once, on first access, and returns `ends_at` on every lot, the way a real backend would. It needs `endsAt` anyway to reject late bids and purchases.
- **Consequence:** a Retrofit implementation replaces the fake without changes above the repository. The repository only derives Open/Expired from `endsAt` and the clock.

## D15. Simulated network: 500 ms latency, no random failures
- **Context:** random failures look realistic, but they make a demo unreliable.
- **Decision:** `FakeAuctionApi` waits 500 ms per request and has `failureRate = 0.0` in the app. Tests raise the rate to 1.0 to cover the error paths (load failure + retry, failed bid, failed purchase).
- **Consequence:** the app feels fluent and demos are reproducible. Every error path is still covered by tests.

## D16. Placeholder images are requested as PNG
- **Context:** placehold.co serves SVG unless the URL names a format, and Coil needs an extra dependency (`coil-svg`) to decode SVG.
- **Decision:** the mapper adds a `/png` segment to placehold.co URLs that name no format (keeping the query). Other URLs pass through unchanged. It uses `java.net.URI`, because `android.net.Uri` is a stub in JVM tests.
- **Consequence:** no new dependency, and real photo URLs from a future backend are unaffected.

## D17. The clock reaches composables through `LocalClock`
- **Context:** the countdown needs "now" every tick, and the rule is to never read the device clock directly.
- **Decision:** a `staticCompositionLocalOf<Clock>` with no default, provided once in `MainActivity` from the Hilt-injected `Clock`. Previews use `PreviewTheme` (a frozen clock) and UI tests use a clock that follows the compose test clock.
- **Consequence:** one clock for the data layer and the UI. A missing provider fails loudly instead of silently using device time, and previews and UI tests are deterministic.

## D18. The countdown wakes only when its text changes, and rounds up
- **Context:** a fixed 1 s timer on every visible card is wasted work when the text only shows minutes or hours.
- **Decision:** `AuctionCountdown` delays until the text can next change (`nextTickIn`): the next whole second under an hour, the next whole minute above it. Partial units round **up** (8 m 40.2 s → `08:41`), so the text reaches `00:00` exactly at `endsAt`, the same instant the repository flips the lot to Expired.
- **Consequence:** lots more than an hour out recompose once a minute, and urgent lots once a second. Only the countdown `Text` recomposes. Off-screen cards stop ticking because `LazyColumn` disposes them.

## D19. "Ending soonest" puts expired lots last, most recently ended first
- **Context:** the spec says expired lots sort last, but not in what order among themselves.
- **Decision:** open lots by `endsAt` ascending, then expired lots by `endsAt` descending.
- **Consequence:** a lot that just closed sits right below the open lots, where a buyer still cares about it. Lots that closed hours ago sink to the bottom.
- **Extension (slice 3):** expired lots go last under every sort order. Price and year sorts break ties by `endsAt`, so the order stays stable as bids land.

## D20. Filters live in `SavedStateHandle` as one `Serializable` object
- **Context:** filters must survive rotation (US-2) and ideally process death. Several fields change together (a new make clears the model).
- **Decision:** `InventoryFilters` is a `java.io.Serializable` data class stored under one key and read with `getStateFlow`. The ViewModel `combine`s it with `repository.lots` and filters on `Default`. The search text is also passed to the UI straight from that flow, skipping the `flowOn` hop, so the text field never renders a stale value.
- **Consequence:** one flow, atomic updates, and no new plugin (Parcelize would need `kotlin-parcelize`). Java serialization is slower than Parcelable, but irrelevant for one small object.

## D21. The price sheet's typed values are a local draft
- **Context:** a half-typed budget (or min > max) isn't a filter yet, and applying it on every keystroke would make the list jump.
- **Decision:** the sheet keeps its min/max text in `rememberSaveable` until **Apply**. Validation is the pure, unit-tested `validatePriceRange`; Apply is disabled while min > max. Presets just fill the fields.
- **Consequence:** the ViewModel only ever sees valid, applied ranges. The sheet is the one place where UI holds state that isn't in the UiState, and it's scoped to the sheet's lifetime.

## D22. The detail screen loads the lots only if nobody has yet
- **Context:** the detail screen normally opens from the list, with the lots already in the repository. After process death, Android can restore the detail screen first, with nothing loaded.
- **Decision:** `VehicleDetailViewModel` calls `loadLots()` on init only when `repository.lots` isn't `Loaded`, and on Retry. The state comes from `repository.lots` (not a per-lot flow), so Loading, Error and "no lot with this id" (`NotFound`) stay distinct. `observeLot(id)` was removed, because it collapsed all three into `null`.
- **Consequence:** no extra fetch on the normal path. A restored detail screen recovers by itself. A duplicate load would be harmless anyway: the fake server never re-seeds and the repository merge is versioned.

## D23. "Sold" means Buy Now only
- **Context:** an expired auction whose highest bid wins is also a sale in the real world, but in this app Sold is the status for a Buy Now purchase, and the lot gets delisted.
- **Decision:** the detail panel shows an expired winning lot as "Ended · Winning bid $X" and never uses "Sold" for it. Outcomes come from `Auction.outcome` (`BoughtWithBuyNow`, `WonByHighestBid`, `ReserveNotMet`, `NoBids`), a pure domain rule. Because there's a single local buyer, a Sold lot is shown as "You bought this vehicle".
- **Consequence:** one word, one meaning across the list, detail, and (in slice 5) the confirmations. A UI test checks that "Sold" doesn't appear for a winning expired lot.

## D24. The bid draft lives in the ViewModel; errors show where the buyer is looking
- **Context:** the bid sheet has input (amount, in flight, last error) that isn't auction state, and results can arrive while a modal sheet or dialog is open.
- **Decision:** `VehicleDetailViewModel` keeps the draft in a private `MutableStateFlow` and `combine`s it with `repository.lots`, re-running `BidValidator` on every emission. The draft isn't in `SavedStateHandle`: it's short-lived input, and the ViewModel already survives rotation. Bid failures show inline in the sheet (a snackbar would sit under the scrim); Buy Now failures close the dialog and show a snackbar. Submit and confirm flip to in-flight in one `update { }`, so a double tap sends one request. Buy Now confirm doesn't pre-check expiry: the server decides.
- **Consequence:** an open sheet switches to "This auction has ended" when the repository expires the lot, with no extra timer. After process death the sheet is closed, which is fine for a bid that was never sent. The sheet can close one frame before the new price arrives from the repository; both come from the same request, so the screen settles immediately.

## D25. Quick bid amounts are totals below Buy Now
- **Context:** "+$500" chips are ambiguous (added to what?), and a chip at or above Buy Now would be a purchase, not a bid (D6).
- **Decision:** the chips are absolute amounts, `minimum + {0, 500, 1,000, 2,500}`, labeled with the total. Tapping sets the field. Amounts ≥ Buy Now are dropped (`BidRules.quickBidAmounts`, unit-tested), so D-0042 shows no chips and its pre-filled amount is the purchase offer.
- **Consequence:** tapping is predictable and idempotent, and a chip never leads to a surprise purchase dialog. When the typed amount reaches Buy Now, the submit button reads "Buy now $X" and opens the confirmation.

## D26. OPENLANE palette, light only, auction colors defined once
- **Context:** the template theme was Material's baseline purple. The brand is a bright blue with navy, and an auction app needs colors Material has no role for (reserve met, a rebuilt/salvage title, expired).
- **Decision:**
  - `core/theme/` holds the palette as a light `ColorScheme`. Neutral roles the palette doesn't set (`surfaceContainer*`, `secondaryContainer`, `inverseSurface`, `errorContainer`) are set explicitly, so M3's baseline lavender never shows.
  - `onPrimaryContainer` is navy, because blue on the light-blue container is only 4.18:1.
  - Auction colors live in one `AuctionColors` (success, warning, expired, plus white text on top), provided by `TheBlockTheme` and read as `MaterialTheme.auctionColors`.
  - Strong statuses (Reserve met, Rebuilt/Salvage/Unverified title, Expired) are solid badges with white text. "Reserve not met" (136 of 140 reserves) and "No reserve" stay neutral.
  - Cards are white with an `outlineVariant` border on the `#F9F9F9` background. The auction panel uses a shadow and no tonal elevation, which would tint it blue.
  - Light only: no dark scheme, no dynamic color. System bars are forced to dark icons, because the default follows system dark mode and would put white icons on a white bar.
- **Consequence:** every text pair passes WCAG AA (≥ 4.5:1) and the outline passes 3:1. `PaletteContrastTest` enforces both, so a later color change can't quietly break contrast. Dark mode is README future work.

## D27. Short windows (phone landscape) get their own layouts
- **Context:** in landscape the pinned filter bar plus the app bar took about half the screen, and the detail gallery (4:3 at full width) was taller than the screen.
- **Decision:**
  - `isCompactHeight()` (window height < 480 dp, Material's compact-height breakpoint) reads `LocalWindowInfo`, so split-screen counts too, and needs no new dependency.
  - **Inventory:** the search field and the chips share one row. The app bar uses `enterAlwaysScrollBehavior` and hides while the list scrolls down. Portrait keeps its fixed bar and two-row filters.
  - **Detail:** a side-by-side `Row`. Photos fill the left half at full height. On the right, the details scroll above the auction panel, which moves out of the Scaffold's `bottomBar`. The pager and scroll states are created above the layout switch, so rotation keeps the current photo.
  - The bid and price sheets scroll, so the button stays reachable when a soft keyboard leaves little height.
- **Consequence:** US-7's "Must" holds without the two-pane layout, which stays README future work. The helper returns false when the window hasn't been measured yet, so previews and tests default to portrait.

## D28. The chip's ✕ gets a 48 dp target by sitting on top of the chip
- **Context:** a filter chip is 32 dp tall, so a ✕ inside it can only be an 18 dp target. Making the target 48 dp inside the chip would make the chip 48 dp tall too.
- **Decision:** the ✕ drawn in the chip is decorative. A 48 × 48 dp clickable box, a sibling placed over the chip's end and centered on the ✕, takes the tap and carries the "Clear Make" description. The rest of the chip still opens the menu.
- **Consequence:** the target is 48 dp with no layout change, and a UI test asserts the size. Its edge reaches a little into the chip's label and the gap after the chip, a trade accepted for a target that's easy to hit.
