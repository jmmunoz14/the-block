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
