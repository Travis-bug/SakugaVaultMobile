# Contribution plan — final implementation

COMP3074 · SakugaVault Mobile · Team: Eseosa Travis Eweka, Zuheb Mohamud

**Written 2026-11-26. Milestone 6 (testing and demo) is due 2026-12-04 — 8 days.**

---

## Where the project stands today

Verified against the repository on 2026-11-26. `main` is at `6727bf3`.

| Requirement | Priority | State |
|---|---|---|
| FR-01 Sign up / in / token refresh / out | Must | Done |
| FR-02 Home: carousel, genre rows, pull to refresh | Must | Done |
| FR-03 Title detail | Must | Done |
| FR-04 Native player (HLS/MP4, subtitles, full screen) | Must | Done |
| FR-05 Progress every 15 s, Continue Watching | Must | Done |
| FR-06 Keyword search, debounce, grid | Must | Done |
| FR-07 Genre filter chips | Should | Done |
| FR-08 Profile: details, stats, history, sign out | Should | Done |
| FR-09 Read and post comments | Should | Done |
| **FR-10 Offline mode** | **Should** | **Not started** |
| FR-11 Watchlist on the device (Room) | Could | Done |
| **FR-12 Tablet layouts** | **Could** | **Partial** — only the 4-column search grid |

Also in place: 24 unit tests, 16 integration tests, `lintDebug` passing with 0 errors,
and a README with full run steps. There are **no UI (Espresso) tests**, no release build,
and no tablet layouts beyond the search grid.

### Work completed so far

> **Both of us to complete before submission.** Every commit currently in the repository is
> authored by Travis, so this section needs Zuheb's input for anything done outside Git —
> planning, the proposal, design work, testing, research. Fill it in together; do not guess.

- Travis: _(see `git log` — app architecture, API client, service layer, Room watchlist, player, tests)_
- Zuheb: _(to be completed)_

---

## Division of the remaining work

The split gives each person work they can do without waiting on the other. Travis takes the
parts that need the back end or his Oracle server, because only he has access to them.

| # | Task | Owner | Est. | Needed by |
|---|---|---|---|---|
| 1 | Room cache layer for offline mode | **Zuheb** | ~5 h | Nov 29 |
| 2 | Offline wiring + WorkManager retry | **Travis** | ~6 h | Dec 1 |
| 3 | Espresso UI tests | **Zuheb** | ~5 h | Dec 2 |
| 4 | Tablet layouts (FR-12) | **Zuheb** | ~4 h | Dec 2 |
| 5 | Deploy the back end to Oracle | **Travis** | ~3 h | Nov 30 |
| 6 | Release build + demo APK | **Travis** | ~2 h | Dec 2 |
| 7 | Performance checks | **Zuheb** | ~2 h | Dec 3 |
| 8 | Presentation | **Both** | ~3 h each | Dec 3 |

Tasks 1 and 2 are two halves of FR-10 and are deliberately separated so they can be built in
parallel: task 1 is self-contained storage, task 2 is the wiring that uses it.

---

## Zuheb's tasks

### 1. Room cache layer for offline mode — by Nov 29

Add two cached tables so the app has something to show with no connection. Follow the pattern
already in `app/src/main/java/ca/gbc/comp3074/sakugavault/data/local/` — `WatchListTitle`,
`WatchListMetadata`, `WatchListDao`, `SakugaVaultDatabase`.

- `CachedHomeItem` — the Home feed: anime id, title, poster URL, genre row it belongs to,
  hero or row flag, the position in the row, and when it was cached.
- `CachedHistoryEntry` — watch history: anime id, title, poster, episode, position,
  duration, completed, last watched.
- A DAO for each with `@Upsert`, a `replaceAll` in a `@Transaction` (clear then insert, so a
  refresh never leaves a half-written feed), and a LiveData read.
- Bump `SakugaVaultDatabase` to **version 2** and add a migration. Do not use
  `fallbackToDestructiveMigration` — it wipes the user's watchlist.
- Unit-test the DAOs in `app/src/androidTest/.../data/local/`, the same way
  `WatchListDaoTest` does with an in-memory database.

**Done when:** the new tests pass with `./gradlew :app:connectedDebugAndroidTest`, the existing
watchlist tests still pass, and upgrading an app that already has data keeps the watchlist.

### 3. Espresso UI tests — by Dec 2

There are none yet. Add `androidTestImplementation(libs.androidx.espresso.core)` usage in
`app/src/androidTest/.../ui/`. Cover screens, not the network — these should pass without the
back end running wherever possible:

- **Login validation:** a password under 8 characters shows a field error and does not call
  the API; an empty username shows its own error.
- **Tab navigation:** Home → Search → Profile via the bottom bar, and the selected tab survives
  a rotation.
- **Watchlist screen:** with rows seeded into an in-memory Room database, the list shows them
  newest first and **Remove** deletes one.
- **Demo videos switch:** toggling it persists the setting (`PlaybackPrefs`) across a restart
  of the activity.

**Done when:** `./gradlew :app:connectedDebugAndroidTest` is green and the new tests are listed
in `docs/TESTING.md` in the same expected/actual format as the existing entries.

### 4. Tablet layouts (FR-12) — by Dec 2

Only `res/values-sw600dp/integers.xml` exists today. On a 10-inch tablet the phone layouts
stretch and look wrong.

- `res/layout-sw600dp/` variants for `activity_watch.xml` (details beside the player rather
  than under it), `fragment_home.xml` (wider hero, more posters per row) and
  `activity_watch_list.xml`.
- Check both orientations on a tablet emulator (Pixel Tablet or Nexus 9, API 37).
- Take before/after screenshots for the presentation.

**Done when:** every screen is usable on a tablet in both orientations with nothing clipped or
stretched, and the phone layouts are unchanged.

### 7. Performance checks — by Dec 3

- Android Studio Profiler on Home and the player: note memory and CPU.
- Confirm no dropped frames while scrolling the genre rows.
- Confirm the player releases memory when you leave `WatchActivity` (watch for a leak across
  several open/close cycles).
- Write the numbers into `docs/TESTING.md` under a new "Performance" heading.

---

## Travis's tasks

### 2. Offline wiring + WorkManager retry — by Dec 1

Depends on task 1's tables, but you can write against the DAO interfaces before they land.

- `CatalogService` and `WatchHistoryService`: write through to the cache on every successful
  fetch, and read from the cache when `ApiError.isNetworkError()` is true.
- Home and Profile show cached content with a "showing saved copy — not connected" notice
  rather than the current error message.
- Add WorkManager (it is not a dependency yet). Queue progress saves that fail with a network
  error and flush them when the connection returns, using `saveProgressAndFlush`.
- A banner or similar so the user knows they are looking at cached data.

**Done when:** with the back end stopped, Home and Profile still render, progress recorded
offline appears on the account after reconnecting, and the integration tests still pass.

### 5. Deploy the back end to Oracle — by Nov 30

Blocks task 6. Runbook is `ops/DEPLOY.md` in the SakugaVault repo.

```bash
ssh ubuntu@<ip>
cd SakugaVault && git pull
docker compose -f docker-compose.prod.yml --env-file .env.prod up -d --build
```

`main` there already has the four split commits plus the startup fix (merged as PR #4).
Note `--build` rebuilds the scraper from `node:22-alpine`; decide beforehand whether to switch
it to `node:22-slim`, which is the fix for the local segfault and has worked on ARM.

### 6. Release build + demo APK — by Dec 2

The marker cannot run the current APK: `API_BASE_URL` is `http://10.0.2.2:8080/`, which only
resolves on an emulator on your own machine.

- Add a release signing config and a keystore (keystore and passwords **must not** be committed).
- Point the release build's `API_BASE_URL` at the deployed server over HTTPS.
- The release build must not request `ACCESS_LOCAL_NETWORK` — that is debug-only and should
  stay that way.
- Build with `./gradlew :app:assembleRelease`, install it on a real device or a clean emulator,
  and confirm sign-in and playback work against the deployed back end.

---

## Shared

### 8. Presentation — by Dec 3

Each presents what they built. Suggested order: problem and architecture (Travis), live demo
(Travis, using the recorded demo as a fallback), offline mode and the tablet layouts (Zuheb),
testing and what is left (Zuheb), closing (both).

Be upfront about the two known limitations rather than hoping they go unnoticed:

- The back end's scrapers return no stream for any title, so playback uses an openly licensed
  Blender demo video, credited on screen. The proposal allowed for this.
- Episode lists and some synopses show placeholder text from the same provider outage.

---

## How we work

### Branches

```
Dev branches (permanent, one per member, must compile and pass tests):
  main        ← never commit/push directly; only via PR from a dev branch
  travis-dev  ← Travis
  zuheb-dev   ← Zuheb

Temporary branches (the only place messy work is allowed), made from your own dev branch.
Prefix = your short name: travis, zuheb
  Feature:  <name>/feature-<featureName>
            e.g. travis/feature-offlineHome, zuheb/feature-tabletLayouts
  Bugfix:   <name>/bugfix-<featureName>-<shortBugDescription>
            e.g. zuheb/bugfix-offlineCache-historyNotPerUser, travis/bugfix-player-fullscreenRotate
(Why the dev branches end in -dev: Git can't have branch "travis" and "travis/..." at once.)

Flow: TEMPORARY BRANCH → PR into DEV BRANCH (the other member reviews) → PR into MAIN
```

Branches made before this convention (`feat/offline-cache`, `feat/tablet-layouts`,
`tests/espresso-ui`) keep their names until they are merged.

### Commits

Chronological, one logical chunk per commit. Never squash unrelated work.

```
Format:
  <tag>: <short description>

  <body>

Tags:
  feat      new feature or component
  bugs      fixing bugs and errors
  test      writing and running tests
  refactor  improving code without changing behaviour
  docs      README, CONTRIBUTION, test reports, comments
  chore     everything else: build files, config, clean-up

Combining: join with "/", dominating change first. Tie-break order:
  feat → bugs → test → refactor → docs → chore
  e.g. feat/test/docs:  feat/docs:  bugs/test:  test/docs:  feat/chore:  refactor/docs:
Combine when chunks only make sense together; split when each stands alone.

Body: bullet groups per tag, same order as the title, blank line between groups.
  feat/test/docs: show the saved Home feed when there is no connection

  * CatalogService saves each Home feed to Room and reads it back on a network error
  * genre rows keep the back end's order (row_index)

  * unit tests for the save and the fallback, with a fake API and DAO

  * docs/TESTING.md lists each test, expected and actual result
```

**Tests:** report in `docs/TESTING.md` (what it checks, how it was run, expected, actual,
pass/fail). Never change code just to make a test pass; log the failure in `logs.md` for review.

**Other:**
- Commit small and often, under your own GitHub account.
- Never commit `build/`, `.gradle/`, `.idea/`, `out/`, `*.iml`, `local.properties`,
  `test-account.local.properties`, the release keystore, or anything holding a password.
- No AI co-author or credit trailers. Don't commit or push without Travis's OK.
- Run `./gradlew :app:lintDebug :app:testDebugUnitTest` before opening a PR. Both are clean
  right now; keep them that way.

## If we run out of time

FR-10 (offline) is a *Should Have* and FR-12 (tablet) is a *Could Have*. If either slips, say
so plainly in the README and the presentation and explain the trade-off. A scoped-out
requirement that is acknowledged reads as a decision; one that is quietly missing reads as
something forgotten.
