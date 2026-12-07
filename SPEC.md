# The Block: Buyer App Spec

Native Android app (Jetpack Compose) for the buyer side of a vehicle auction, built on the 200-vehicle dataset in `data/vehicles.json`.

Timebox note: the challenge suggests 3–4 hours. We scope for clarity over surface area. "Must" is the submission; "Should" only once every Must works; "Could" goes in the README as future work unless time is left over.

---

## 1. Assumptions (documented product decisions)

**Auction timing**
- The dataset only has `auction_start`, with no end time and no timezone. Starts span Mar 31 09:00 → Apr 6 20:00 (≈6.5 days), on the hour.
- Every auction runs a fixed **7 days**.
- Times are normalized relative to "now" **once, when the app launches**:
  - Parse each `auction_start` as `LocalDateTime` and treat it as UTC (only the relative spacing matters, and this avoids DST shifts).
  - `offset = (now + FIRST_END_LEAD) − (earliestStart + 7 days)`, with `FIRST_END_LEAD = 10 minutes`.
  - `endsAt = start + offset + 7 days`, computed with `Instant` + `Duration`. Never do calendar math by hand (the Dec → Jan rollover is handled for free).
  - Result: every lot has already started (so existing bids make sense), the first lot ends ~10 minutes after launch, and about one lot ends every hour after that.
- There is **no "Upcoming" state.** Lots with bids are spread across the whole time range, so any "upcoming" lot would show bids on an auction that hasn't started.
- Every relaunch re-normalizes, which makes the demo reproducible.

**Bidding**
- Fixed **$500 increment** (every current bid in the dataset is a multiple of $500).
- Minimum next bid = `current_bid + 500`, or `starting_bid` when there are no bids.
- Bids must be multiples of $500 (keeps amounts consistent with the data).
- Money is whole dollars stored as `Long`, never `Double`, formatted as CAD.
- There are no accounts. The app has a single local buyer ("you").
- Bids exist in memory only and reset on relaunch (a prototype, with a fake backend).

**Reserve**
- Show reserve **status**, never the amount: `No reserve` / `Reserve not met` / `Reserve met`. (136 of 140 reserves are not met at launch.)

**Buy Now (buyer-first)**
- Buy Now is shown when `buy_now_price != null` and the auction is open.
- A bid ≥ `buy_now_price` is **never placed as a bid**. The validator returns `MeetsBuyNow(price)`, and the UI offers "Buy now for $X?" with **[Buy now]** / **[Edit bid]**. There is no "bid anyway."
- Reason: a buyer willing to pay ≥ the Buy Now price wins immediately at a lower or equal price instead of risking being outbid.
- Invariant: `current_bid < buy_now_price` always holds, so Buy Now never has to disappear because of bidding.
- Buy Now always needs a confirmation. A successful Buy Now ends the auction as **Sold**, and the lot is **delisted**: it's removed from the inventory, because a purchased car is no longer available to other buyers.
- Edge case: on lot **D-0042**, the minimum next bid already equals Buy Now, so every valid bid there is a purchase.

**Auction end states**
- **Sold** (Buy Now used): delisted. It no longer appears in the inventory. The repository still holds the lot (status `Sold`), so an open detail screen can show the outcome. The inventory simply filters out sold lots.
- **Expired** (the timer reached zero): stays in the inventory with an **"Expired"** badge. The detail screen shows the outcome: `Reserve met / No reserve` (sold to the highest bidder) · `Reserve not met` · `No bids`.
- When an auction ends, bidding and Buy Now are disabled. The **validator** makes the final call using the injected `Clock`, not the UI.

**Search & filters**
- The price filter and the price sorts use the **live displayed price** (current bid, or starting bid when there are no bids), so a lot can leave the results after a bid.
- Price presets: Under $10k · $10k–$20k · $20k–$35k · $35k+ (bounds inclusive, no overlap), plus optional custom min/max.
- Expired lots sort last under every sort order, not only "Ending soonest".

---

## 2. User stories & acceptance criteria

Each ✓ line should map to at least one test.

### US-1 Browse inventory (Must)
*As a buyer, I can browse all vehicles so that I can find something worth bidding on.*
- ✓ The list shows every listed lot (all 200 at launch) after a short loading state.
- ✓ Each card shows: photo, year make model trim, odometer (km), city/province, current bid (or "Starting at $X"), bid count, a time-left countdown, reserve status, and a title-status badge when not clean.
- ✓ A loading error shows a message and a **Retry** action.
- ✓ Expired lots stay in the list with an **Expired** badge and sort last under "Ending soonest".
- ✓ Sold (Buy Now) lots are not listed.

### US-2 Search & filter (Must)
*As a buyer, I can narrow the inventory so that I only see relevant cars.*
- ✓ A text search matches make, model, trim, year and lot number (case-insensitive).
- ✓ Filters: make → model (models depend on the selected make), price range, body style.
- ✓ Sort: Ending soonest (default), Price low→high, Price high→low, Newest year.
- ✓ The search + filter bar stays visible (pinned) while scrolling.
- ✓ Active filters are visible and clearable in one tap. The empty state offers "Clear filters."
- ✓ Filters survive configuration changes such as rotation.

### US-3 Vehicle detail (Must)
*As a buyer, I can inspect a vehicle so that I can decide whether to bid.*
- ✓ A swipeable photo gallery (3–6 images) with a page indicator.
- ✓ Header: year make model trim, lot, VIN.
- ✓ Specs: engine, transmission, drivetrain, fuel type, odometer, exterior/interior color, body style.
- ✓ Condition: grade (x.x / 5) with a visual scale, the condition report, and the damage notes list ("No reported damage" when empty).
- ✓ Title status shown prominently (salvage and rebuilt in a warning style).
- ✓ Selling dealership and location.
- ✓ An auction panel, pinned at the bottom: current bid, bid count, countdown, reserve status, and the Bid / Buy Now actions.

### US-4 Place a bid (Must)
*As a buyer, I can place a bid so that I can compete for a vehicle.*
- ✓ The bid entry pre-fills the minimum next bid and offers quick amounts as absolute totals: the minimum, minimum + $500, + $1,000 and + $2,500 (e.g. `$21,000 · $21,500 · $22,000 · $23,500`). Tapping one sets the field (not cumulative). Amounts at or above Buy Now are hidden, so D-0042 shows none.
- ✓ An amount below the minimum or not a multiple of $500 shows an inline error. The submit button is disabled.
- ✓ An amount ≥ Buy Now triggers the Buy Now confirmation (see the Buy Now assumption).
- ✓ While a bid is in flight, the button shows progress and can't be tapped twice.
- ✓ On success: the current bid, bid count and reserve status update **on the detail screen and in the list** (single source of truth), plus a confirmation message.
- ✓ On failure (fake network error): an error message appears, and nothing changes.
- ✓ After the auction ends, bidding is disabled, even if the screen stayed open.

### US-5 Buy Now (Must)
*As a buyer, I can buy a car right away at its Buy Now price.*
- ✓ Shown only when the lot has a Buy Now price and is open.
- ✓ Always asks for confirmation, showing the price.
- ✓ If the lot was sold or expired in the meantime, the purchase fails with a clear "no longer available" message, and nothing changes.
- ✓ On success, the detail screen shows a **"You bought this vehicle"** confirmation and disables bidding.
- ✓ The lot disappears from the inventory list (delisted). Back on the list, it's gone without a manual refresh.

### US-6 Auction time (Must)
*As a buyer, I can see how much time is left so that I don't miss an auction.*
- ✓ The countdown format adapts: `2d 4h`, `3h 12m`, `08:41` under an hour, with an urgent style under 1 hour.
- ✓ At zero, the lot switches to **Expired** without a refresh.
- ✓ Only the countdown text recomposes each tick, not the card or the screen.

### US-7 Works on phones and large screens (Must, basic / Should, polished)
- ✓ Must: usable in portrait and landscape on a phone, with no clipped or overlapping content.
- ✓ Should: a list-detail two-pane layout on expanded widths (tablet / foldable / landscape large).

### US-8 My bids (Should)
*As a buyer, I can see where I'm leading so that I can follow my auctions.*
- ✓ Lots where I placed the highest bid show a "You're leading" badge.
- ✓ A "My bids" filter shows only lots I bid on.

### Could (README future work unless time allows)
- Watchlist / favorites
- Outbid simulation (the fake backend occasionally places competing bids)
- "My purchases" screen for delisted lots bought with Buy Now
- Persisting bids with Room
- Paging 3 + server-side filtering for a large inventory (not built: 200 local items, and `PagingData` snapshots fight live bid updates)
- Real-time updates over a websocket

### Won't (out of scope per the challenge)
Auth/accounts, seller workflows, checkout/payments, dealer admin.

---

## 3. Screens

1. **Inventory**: top app bar → pinned search + filter chips row → sort selector → list of vehicle cards. Empty, loading and error states.
2. **Vehicle detail**: photo pager → header → auction summary → specs → condition → damage → dealership. A pinned bottom auction panel with the actions.
3. **Bid sheet** (modal bottom sheet): minimum bid hint, amount field, quick-increment chips, validation message, **Place bid $X** button.
4. **Buy Now confirmation** (dialog): price, short explanation, [Buy now] / [Cancel or Edit bid].

Branding: OPENLANE colors in the Material 3 theme, light only, contrast-checked to WCAG AA (see `docs/DECISIONS.md` D26).

---

## 4. Implementation slices

Each slice ends with: green build + tests → Juan reviews the diff → commit → a decision-log entry.

| # | Slice | Done when |
|---|-------|-----------|
| 0 | Scaffold on top of the Android Studio *Empty Activity* project in `android/` (minSdk 27): version catalog, Hilt, Navigation, Coil, kotlinx.serialization, theme, package structure, empty screens, assets wired to `data/` | App launches and navigates list → detail placeholder; `git status` shows no build output, `.gradle/` or `local.properties` |
| 1 | Domain + data: models, DTOs, mapper, schedule normalizer, `BidValidator`, `AuctionApi` + `FakeAuctionApi`, repository | Unit tests green (validator, normalizer, repository) |
| 2 | Inventory: list, cards, countdown, loading/error | US-1, US-6 |
| 3 | Search, filters, sort | US-2 |
| 4 | Detail screen | US-3 |
| 5 | Bidding + Buy Now | US-4, US-5 incl. ViewModel + Compose UI tests |
| 6 | Polish: branding, adaptive layout, accessibility, README | US-7, README complete; a fresh clone builds and runs by following only the README |
| 7 | Should items if time allows | US-8 |

---

## 5. Key test cases

- Validator: below minimum → `TooLow(min)`; not a multiple of 500 → `InvalidIncrement`; ended → `AuctionEnded`; ≥ Buy Now → `MeetsBuyNow(price)`; exactly Buy Now → `MeetsBuyNow`; no bids → minimum = starting bid; **D-0042** → the minimum bid equals Buy Now.
- Expiry (virtual time): advancing past a lot's `endsAt` flips it to Expired, moves it to the bottom under "Ending soonest" and disables bidding, with no per-second emissions from the repository.
- Normalizer: every lot has started; the earliest lot ends at now + 10 min; relative order is kept; works across the Dec → Jan rollover with a fixed clock.
- Concurrency (fake API): two concurrent Buy Now calls on the same lot → exactly one succeeds, the other fails as no longer available; two concurrent bids at the same amount → one succeeds, the other is rejected as `TooLow`; a bid racing a Buy Now never succeeds after the lot is Sold.
- Repository: a stale response (lower `version`) never overwrites newer state.
- Repository: a placed bid is visible to every collector; a failed bid changes nothing; Buy Now → status `Sold`, and the lot is still observable by id.
- ViewModel (Turbine + fakes): bid flow states (idle → submitting → success / error); filters combine correctly; after Buy Now, the inventory no longer contains the lot; an expired lot stays, flagged Expired.
- Compose UI: the bid button is disabled after the auction ends; the displayed price updates after a bid. Expiry is driven by the clock in the ViewModel tests (virtual time), and the UI tests check that an ended state disables bidding, because the repository's expiry ticker runs in real time on a device.
