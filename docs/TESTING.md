# SakugaVault Mobile: test report

**Run on:** 2026-12-07
**Code under test:** `main` at `47c5dff` (final implementation: offline mode, tablet layouts, Espresso tests)
**Where:** unit tests on the development Mac (JVM); integration tests on the Android Emulator
`Medium_Phone_API_37.0` (Android 17) against the SakugaVault back end running in Docker
on the same computer (`http://10.0.2.2:8080/`).

**Result: 93 tests, 93 passed, 0 failed, 0 skipped.** `lintDebug`: 0 errors.

**Added 2026-12-10** on `travis/feature-episodeGrid` (episode grid, father pills and drawer):
`EpisodeRangesTest`, 7 unit tests. The unit suite was rerun there (49/49) and lint has 0 errors;
the integration and screen tests were not rerun for that change.

| Suite | Kind | Tests | Passed | Failed |
|---|---|---|---|---|
| `ApiErrorTest` | unit | 8 | 8 | 0 |
| `EpisodeAdapterTest` | unit | 5 | 5 | 0 |
| `EpisodeRangesTest` | unit | 7 | 7 | 0 |
| `UiTimeAgoTest` | unit | 4 | 4 | 0 |
| `ApiClientTest` | unit | 3 | 3 | 0 |
| `DtoJsonTest` | unit | 4 | 4 | 0 |
| `CatalogServiceOfflineTest` | unit | 6 | 6 | 0 |
| `ProfileOfflineTest` | unit | 5 | 5 | 0 |
| `ProgressRetryTest` | unit | 7 | 7 | 0 |
| `WatchListDaoTest` | integration (Room on the emulator) | 5 | 5 | 0 |
| `CachedHomeDaoTest` | integration (Room on the emulator) | 8 | 8 | 0 |
| `CachedHistoryDaoTest` | integration (Room on the emulator) | 8 | 8 | 0 |
| `SakugaVaultDatabaseMigrationTest` | integration (Room on the emulator) | 4 | 4 | 0 |
| `BackEndIntegrationTest` | integration (emulator ↔ live back end) | 11 | 11 | 0 |
| `LoginValidationTest` | screen (Espresso, back end off) | 2 | 2 | 0 |
| `TabNavigationTest` | screen (Espresso, back end off) | 2 | 2 | 0 |
| `WatchListScreenTest` | screen (Espresso, back end off) | 2 | 2 | 0 |
| `DemoVideosSwitchTest` | screen (Espresso, back end off) | 2 | 2 | 0 |

Totals: 49 unit tests, 25 Room tests, 11 back-end tests, 8 screen tests.

No app code was changed to make a test pass, and no test was changed to make it pass.

**One failure on the way, caused by the environment:** in the first full run (all packages
together, back end running) both `TabNavigationTest` tests failed. The test signs out on purpose
and expects the back end to be off; with it on, Home gets a 401 and the app correctly sends the user
to sign in, which closes the screen under test. Rerunning the `ui` package with the back end
stopped passed 8/8. Details are in `logs.md` (entry 14).

---

## How to run them

```bash
# Unit tests (no emulator needed)
./gradlew :app:testDebugUnitTest

# Integration tests: start the back end and an emulator first.
# Run the Room and back-end tests with the back end on, and the Espresso (ui) package with it off.
cd "/Users/traviseweka/Documents/Personal Project/SakugaVault" && docker compose up -d --no-build
./gradlew :app:connectedDebugAndroidTest
```

Reports land in `app/build/reports/tests/testDebugUnitTest/index.html` and
`app/build/reports/androidTests/connected/debug/index.html`.

Notes for the integration tests:

- `BackEndIntegrationTest` registers **one throwaway account per run** (`svtest_<stamp>`).
  The back end allows 5 registrations per 10 minutes, so do not run it in a loop.
- It signs out at the end, so the app on the emulator asks you to sign in again afterwards.
- `WatchListDaoTest` uses an in-memory database; it never touches the app's real `sakugavault.db`.

---

## Unit tests (`app/src/test`)

### `api/ApiErrorTest` — turning failed API answers into readable messages

| Test | Expected | Actual |
|---|---|---|
| `validationMessageWinsOverDetailAndTitle` | A ProblemDetails body with `errors`, `detail` and `title` gives the first validation message: "Password must be at least 8 characters long." | ✅ as expected |
| `detailIsUsedWhenThereAreNoValidationErrors` | 401 body with `detail` "Invalid username/email or password." gives that detail | ✅ as expected |
| `titleIsUsedWhenDetailIsMissing` | 404 body with only `title` "Anime not found." gives the title | ✅ as expected |
| `technicalDetailFallsBackToStatusMessage` | A `detail` containing "System.NullReferenceException…" is hidden; 500 gives "The server hit a problem. Please try again in a moment." | ✅ as expected |
| `htmlBodyFallsBackToStatusMessage` | An HTML page with status 403 (what Jenkins answers when it sits on port 8080) gives "You do not have permission to do that." | ✅ as expected |
| `emptyBodyUsesStatusMessages` | No body: 400, 401, 404, 409, 429, 503 and 418 each give their fixed message ("Request failed with status 418" for unknown codes) | ✅ as expected |
| `networkFailureHasStatusZero` | `fromFailure(IOException)` → status 0, `isNetworkError()` true, message starts with "Can't reach the SakugaVault server" | ✅ as expected |
| `unauthorizedFlag` | `isUnauthorized()` is true for 401 only | ✅ as expected |

### `ui/EpisodeAdapterTest` — episode labels in the episode list

| Test | Expected | Actual |
|---|---|---|
| `missingLabelShowsJustTheNumber` | label `null`, `""` or `"Episode 1"` → "Episode 1" | ✅ as expected |
| `repeatedEpisodeNumberIsDroppedOnce` | "Episode 1 · Episode 1" → "Episode 1" | ✅ as expected |
| `realTitleIsKept` | "Episode 3 · The Journey's End" and "The Journey's End" → "Episode 3 · The Journey's End" | ✅ as expected |
| `similarNumbersAreNotStripped` | episode 1 with label "Episode 12" → "Episode 1 · Episode 12" (12 is not 1) | ✅ as expected |
| `prefixMatchingIgnoresCaseAndSeparators` | "EPISODE 7: Reunion" and "episode7 - Reunion" → "Episode 7 · Reunion" | ✅ as expected |

### `ui/EpisodeRangesTest` — the "EP 1–50" father pills above the episode grid

| Test | Expected | Actual |
|---|---|---|
| `pageCountRoundsUp` | 0 episodes → 0 pills, 12 → 1, 50 → 1, 51 → 2, 120 → 3 | ✅ as expected |
| `pagesHoldFiftyEpisodesAndTheLastHoldsTheRest` | 120 episodes: page 0 has 50, page 1 starts at 51, page 2 has 20, page 3 is empty; a `null` list gives an empty page | ✅ as expected |
| `labelsComeFromTheEpisodeNumbers` | 120 episodes → "EP 1–50", "EP 51–100", "EP 101–120"; 12 → "EP 1–12"; 1 → "EP 1" | ✅ as expected |
| `pageOfFindsTheRangeHoldingTheCurrentEpisode` | episode 1 and 50 → page 0, 51 → 1, 120 → 2; an episode not in the list → page 0 | ✅ as expected |
| `fatherShowsThePlayingEpisodeOnlyWhenItHoldsIt` | playing 17: page 0 → "EP 17", page 1 → "EP 51–100"; playing 55: page 1 → "EP 55", page 0 → "EP 1–50"; an episode not listed → the range | ✅ as expected |
| `holdsChecksOnlyThatPage` | 50 is on page 0, 51 on page 1 and not page 0; a page that doesn't exist holds nothing | ✅ as expected |
| `titlePageShowsTenRowsOfThree` | the title page shows 30 episodes (10 rows of 3) before "Load more" | ✅ as expected |

### `ui/UiTimeAgoTest` — "5m / 3h / 2d" stamps on comments and history

| Test | Expected | Actual |
|---|---|---|
| `emptyOrBadInputGivesEmptyString` | `null`, `""`, "not a date" → "" | ✅ as expected |
| `underAMinuteIsNow` | now → "now"; a date 5 min in the future → "now" (never negative) | ✅ as expected |
| `minutesHoursDays` | 5 min → "5m", 59 → "59m", 60 → "1h", 23 h 30 → "23h", 24 h → "1d", 29 days → "29d" | ✅ as expected |
| `olderThanAMonthShowsTheDate` | "2026-01-15T10:30:00Z" → "2026-01-15" | ✅ as expected |

### `api/ApiClientTest` — making the back end's relative image links absolute

| Test | Expected | Actual |
|---|---|---|
| `absoluteUrlsAreLeftAlone` | `https://…` and `http://…` links are returned unchanged | ✅ as expected |
| `relativeUrlsGetTheApiBase` | "/images/x.jpg" and "images/x.jpg" → `API_BASE_URL + "images/x.jpg"` | ✅ as expected |
| `emptyUrlsBecomeNull` | `null`, `""`, `"   "` → `null` | ✅ as expected |

### `api/DtoJsonTest` — the back end's JSON maps onto the app's DTOs

| Test | Expected | Actual |
|---|---|---|
| `authResponseParses` | `accessToken`, `accessTokenExpiresAtUtc` and the nested `user` are filled | ✅ as expected |
| `searchResponseParses` | `totalResults`, `results[0].title`, sub/dub flags and `genres` are filled | ✅ as expected |
| `watchPageIgnoresUnknownFields` | A field the app doesn't know (`somethingNew`) is skipped, not an error | ✅ as expected |
| `requestBodiesUseTheBackEndsFieldNames` | `LoginRequestDto` serialises to `{"identifier":…,"password":…}`; the progress body has `animeId`, `episodeNumber`, `positionSeconds`, `durationSeconds`, `completed` | ✅ as expected |

### `services/CatalogServiceOfflineTest` — the saved Home feed (offline mode)

Uses a fake API and an in-memory fake of `CachedHomeDao`, so it runs on the JVM.

| Test | Expected | Actual |
|---|---|---|
| `catalogGetHome_successWritesCacheAndClearsFromCacheFlag` | A successful `getHome` saves the hero items and every genre row to the cache, and the delivered feed has `fromCache` false | ✅ as expected |
| `catalogGetHome_heroFallsBackToPosterWhenBackdropMissing` | A hero item with no backdrop is saved with its poster image instead, so the offline hero still has a picture | ✅ as expected |
| `catalogGetHome_cacheWriteFailureStillDeliversSuccess` | When the cache write throws, `onSuccess` still gets the live feed | ✅ as expected |
| `catalogGetHome_networkErrorFallsBackToCacheWithFromCacheTrue` | On a network error, the saved feed is delivered with `fromCache` true, and the genre rows come back in the back end's order (`row_index`), not alphabetically | ✅ as expected |
| `catalogGetHome_networkErrorWithEmptyCacheReportsError` | On a network error with nothing saved, `onError` gets the network error | ✅ as expected |
| `catalogGetHome_httpErrorDoesNotFallBackToCache` | An HTTP error (the server answered) goes to `onError` and does not show the saved copy | ✅ as expected |

### `services/ProfileOfflineTest` — saved watch history and profile stats (offline mode)

| Test | Expected | Actual |
|---|---|---|
| `historyGetMyHistory_successWritesCacheAndNetworkErrorFallsBackWithLimit` | A successful `getMyHistory` saves the history for the signed-in user; on a later network error the saved history comes back, cut to the requested limit, with `fromCache` true, and another user's saved history is never returned | ✅ as expected |
| `historyGetMyHistory_cacheWriteFailureStillDeliversSuccess` | When the cache write throws, `onSuccess` still gets the live history | ✅ as expected |
| `profileGetMyProfile_successCachesStatsAndNetworkErrorFallsBack` | A successful `getMyProfile` saves the stats; on a network error the saved stats come back with `fromCache` true | ✅ as expected |
| `profileGetMyProfile_cacheWriteFailureStillDeliversSuccess` | When saving the stats throws, `onSuccess` still gets the live profile | ✅ as expected |
| `profileGetMyProfile_networkErrorWithNoCacheReportsError` | On a network error with nothing saved, `onError` gets the network error | ✅ as expected |

### `services/ProgressRetryTest` — queuing unsent watch progress (WorkManager)

| Test | Expected | Actual |
|---|---|---|
| `historySaveProgress_networkErrorUpdatesLocalCacheAndQueuesWork` | A progress save that fails with a network error updates the saved history row and queues one retry for that user, show and episode | ✅ as expected |
| `historySaveProgress_httpErrorDoesNotQueueWork` | A save the server rejects (HTTP error) is not queued | ✅ as expected |
| `historySaveProgressAndFlush_networkErrorQueuesWorkAndReleasesWaiters` | A save-and-flush that fails with a network error queues the retry, and anything waiting on the flush is released instead of hanging | ✅ as expected |
| `historySaveProgressAndFlush_whenWorkerRetriesDoesNotRequeue` | When the retry worker itself makes the save and it fails again, it does not queue a second copy (WorkManager's back-off handles the retry) | ✅ as expected |
| `workerPreconditions_sameUserSignedInProceeds` | The worker sends the progress when the user who recorded it is still signed in | ✅ as expected |
| `workerPreconditions_differentUserSignedInDropsWork` | The worker drops the progress when a different user is signed in, so it never lands on the wrong account | ✅ as expected |
| `workerPreconditions_signedOutRetriesLater` | The worker waits and retries later when nobody is signed in (an expired session keeps the queued progress) | ✅ as expected |

---

## Integration tests (`app/src/androidTest`)

### `data/local/WatchListDaoTest` — the Room watchlist (tables `Title` and `Metadata`)

Runs on a real SQLite database on the emulator, created in memory for each test.

| Test | Expected | Actual |
|---|---|---|
| `saveStoresTitleAndMetadataTogether` | After `save()`, `find()` returns the title, video link "/watch/a1", synopsis and episode count; both tables have 1 row | ✅ as expected |
| `savingTheSameShowAgainUpdatesInsteadOfDuplicating` | Saving the same (user, anime) twice leaves 1 row per table with the newer values | ✅ as expected |
| `observeAllReturnsNewestFirst` | Three saves with different `added_at` come back newest first via LiveData | ✅ as expected |
| `deleteRemovesTheMetadataRowToo` | `delete()` returns 1, the Title row is gone and its Metadata row is gone too (ON DELETE CASCADE); a second delete returns 0 | ✅ as expected |
| `eachUserHasTheirOwnList` | u1 sees 1 show, u2 sees 2; `observeIds` lists u2's ids; deleting for u2 leaves u1's row alone | ✅ as expected |

### `data/local/CachedHomeDaoTest` — the saved Home feed (table `CachedHomeItem`)

| Test | Expected | Actual |
|---|---|---|
| `upsertAllStoresEveryField` | Every column (id, title, images, hero flag, genre row, row index, position, cached at) reads back as saved | ✅ as expected |
| `upsertingTheSameItemAgainUpdatesInsteadOfDuplicating` | Saving the same (hero, row, anime) again leaves one row with the newer values | ✅ as expected |
| `theSameShowCanBeInTheHeroAndInSeveralRows` | One show saved in the hero and in two genre rows is stored three times, once per place | ✅ as expected |
| `observeAllShowsHeroFirstThenEachRowByRowIndexAndPosition` | LiveData returns hero items first, then each genre row in `row_index` order, each row in `position` order | ✅ as expected |
| `replaceAllSwapsTheOldFeedForTheNewOne` | After `replaceAll`, only the new feed is in the table | ✅ as expected |
| `replaceAllWithAnEmptyListClearsTheFeed` | `replaceAll` with an empty list leaves the table empty | ✅ as expected |
| `replaceAllThatFailsHalfwayKeepsTheOldFeed` | A `replaceAll` that throws partway is rolled back, so the old feed is still complete | ✅ as expected |
| `clearAllEmptiesTheTable` | `clearAll` removes every row | ✅ as expected |

### `data/local/CachedHistoryDaoTest` — saved watch history (table `CachedHistoryEntry`)

| Test | Expected | Actual |
|---|---|---|
| `upsertAllStoresEveryField` | Every column (user, show, title, poster, episode, position, duration, completed, last watched) reads back as saved | ✅ as expected |
| `watchingANewEpisodeUpdatesTheSameRow` | Saving a newer episode of the same show for the same user updates its one row | ✅ as expected |
| `observeAllShowsMostRecentlyWatchedFirst` | LiveData returns the user's history newest first | ✅ as expected |
| `replaceAllSwapsTheOldHistoryForTheNewOne` | After `replaceAll`, only the new history is stored for that user | ✅ as expected |
| `replaceAllWithAnEmptyListClearsTheHistory` | `replaceAll` with an empty list clears that user's history | ✅ as expected |
| `replaceAllThatFailsHalfwayKeepsTheOldHistory` | A `replaceAll` that throws partway is rolled back, so the old history is still complete | ✅ as expected |
| `eachUserHasSeparateCachedHistory` | Two users' histories are stored apart; reading or replacing one never touches the other | ✅ as expected |
| `clearAllEmptiesTheUsersTable` | `clearAllUsers` (used on sign-out) removes every user's saved history | ✅ as expected |

### `data/local/SakugaVaultDatabaseMigrationTest` — upgrading the database from version 1 to 2

| Test | Expected | Actual |
|---|---|---|
| `upgradingFromVersion1KeepsTheWatchlist` | A version 1 database with watchlist rows, upgraded with `MIGRATION_1_2`, still has every Title and Metadata row | ✅ as expected |
| `afterTheUpgradeTheNewCacheTablesWork` | After the upgrade, `CachedHomeItem` and `CachedHistoryEntry` exist with the same schema Room expects, and saving and reading rows works | ✅ as expected |
| `afterTheUpgradeDeletingAShowStillDeletesItsMetadata` | After the upgrade, deleting a watchlist Title still deletes its Metadata row (the foreign key survived) | ✅ as expected |
| `withoutTheMigrationRoomRefusesToOpenInsteadOfWipingTheWatchlist` | Opening a version 1 database without the migration fails instead of silently deleting the watchlist (no destructive fallback) | ✅ as expected |

### `api/BackEndIntegrationTest` — emulator ↔ the live back end, through the app's service layer

These tests call the same `AppServices` the screens use, so they exercise Retrofit, Gson, the
auth interceptor, token refresh, the cookie jar, the Android 17 local-network permission and Room,
against the real API. They run in name order; a throwaway account is registered first.

| Test | Expected | Actual |
|---|---|---|
| (setup) register `svtest_<stamp>` via `POST /api/auth/register` | 200 with a user id | ✅ account created |
| `t01_registerSavedTheSessionOnThePhone` | `SessionStore` is signed in with that user id, username and an access token | ✅ as expected |
| `t02_wrongPasswordIsRejectedWithAReadableMessage` | `login(user, wrong password)` fails with 400 or 401, a non-empty plain-text message, and the good session is kept | ✅ as expected (401) |
| `t03_signingInAgainWorks` | `login(user, password)` succeeds and returns the same user id | ✅ as expected |
| `t04_homeLoadsTheRealCatalog` | `GET /api/catalog/home` returns at least one featured title and a genre-rows list | ✅ as expected |
| `t05_searchFindsAFeaturedTitle` | Searching the first word of the featured title's name returns that title's id | ✅ as expected |
| `t06_watchPageHasTheTitleDetails` | `GET /api/watch/{id}` returns the same id and title, with `seasons` and `comments` lists | ✅ as expected |
| `t07_progressSavedAndFlushedShowsUpInHistory` | `saveProgressAndFlush(id, ep 1, 42 s, 1440 s)` then `getMyHistory` (which waits for the flush) lists the show at episode 1, position 42, not completed | ✅ as expected |
| `t08_profileReflectsTheNewAccount` | `GET /api/profile/me` returns the test username and `continueWatchingCount ≥ 1` | ✅ as expected |
| `t09_watchlistAddGrabsMetadataIntoRoomAndRemoveDeletesIt` | `watchList.add(id)` stores a Title row (title, "/watch/{id}") and a Metadata row for this user; `getSavedIds` includes the id; `remove(id)` deletes it from the database | ✅ as expected |
| `t10_aBadAccessTokenIsRefreshedAutomatically` | With the stored access token replaced by garbage, `GET /api/profile/me` still succeeds (401 → refresh with the `SakugaVault.Refresh` cookie → retry) and the stored token is replaced | ✅ as expected |
| `t11_logoutForgetsTheSession` | `logout()` clears the session and the cookies; `GET /api/profile/me` then fails with 401 | ✅ as expected |

### Screen (Espresso) tests (`app/src/androidTest/.../ui`)

**Run on:** 2026-12-07, `main` at `47c5dff`, emulator `Medium_Phone_API_37.0` (Android 17), Espresso 3.7.0,
**with the back end off**: 8 tests, 8 passed. (First added on 2026-12-05 on branch `tests/espresso-ui`.)

```bash
./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.package=ca.gbc.comp3074.sakugavault.ui
```

None of these need the back end, and no app code was changed for them. `WatchListScreenTest` and
`DemoVideosSwitchTest` swap a private `AppServices` / `SakugaVaultDatabase` field with reflection
(an in-memory database, or a fake title page service) and put the old one back afterwards.

### `ui/LoginValidationTest` — Sign In form checks before anything is sent

| Test | Expected | Actual |
|---|---|---|
| `shortPasswordShowsAFieldErrorAndDoesNotCallTheApi` | Username "zuheb" + 7-character password → password field shows "Password must be at least 8 characters", username field has no error, "Couldn't sign in. Check your username and password." shows; spinner stays hidden and Sign In stays enabled (no API call) | ✅ as expected |
| `emptyUsernameShowsItsOwnError` | Empty username + valid password → username field shows "Enter your username or email", password field has no error, no API call | ✅ as expected |

### `ui/TabNavigationTest` — bottom bar (Home, Search, Profile)

| Test | Expected | Actual |
|---|---|---|
| `bottomBarGoesHomeThenSearchThenProfile` | Home is selected on launch; tapping Search selects it and shows the search box; tapping Profile selects it and shows "Guest" (signed out) | ✅ as expected |
| `selectedTabSurvivesRotation` | With Search selected, turning the screen to landscape rebuilds the activity, Search is still selected and the search box still shows (not reset to Home) | ✅ as expected |

### `ui/WatchListScreenTest` — My Watchlist screen on an in-memory Room database

| Test | Expected | Actual |
|---|---|---|
| `seededRowsShowNewestFirst` | 3 shows saved out of order → header "My Watchlist (3)", rows Newest, Middle, Older | ✅ as expected |
| `removeDeletesOnlyThatRow` | Remove on "Middle Show" opens the confirm dialog with its name; confirming → header "My Watchlist (2)", rows Newest, Older, and only that row is gone from the database | ✅ as expected |

### `ui/DemoVideosSwitchTest` — the Demo videos switch on the title page (`PlaybackPrefs`)

| Test | Expected | Actual |
|---|---|---|
| `turningDemoVideosOffIsRememberedAfterARestart` | Switch is on by default; tapping it turns it off and `useDemoVideos()` is false; after closing and reopening the page it is still off | ✅ as expected |
| `turningDemoVideosBackOnIsRememberedToo` | Starting from off, tapping it turns it on and `useDemoVideos()` is true; after closing and reopening the page it is still on | ✅ as expected |

---

## What is not covered yet

- **The video player with a live stream.** No scraper currently returns a stream, so the
  `resolve-playback → stream proxy → ExoPlayer` path can only be checked by hand with demo
  videos (done on the emulator on 2026-11-10, see `HANDOFF.md`), not asserted in a test.
- **Screens that need back-end data (Espresso).** The 8 Espresso tests above run without the
  back end. Screens that only work with live data (Home posters, Search results, a real sign-in,
  posting comments) are still checked by hand, and so are the tablet layouts.
- **`TabNavigationTest` needs the back end off.** It signs out on purpose, so with the back end
  on, the 401 sends the app to the sign-in screen. Run the `ui` package on its own.
- **Offline mode (FR-10) gaps:**
  - The `"Showing saved copy — not connected"` banners in `HomeFragment` and `ProfileFragment` have no UI tests yet.
  - Progress saved while offline only updates shows already in `CachedHistoryEntry` and does not bump `last_watched_at`, so a show first watched offline will not appear in offline Profile and the ordering stays as last synced until reconnecting.
