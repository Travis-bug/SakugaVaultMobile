# Build & Test Logs

Rule: never rewrite or manipulate failing tests just to make them pass — log failures here so root causes are investigated and fixed properly.

## 2026-12-06 — `feat/offline-wiring` (includes `REVIEW-offline-cache.md` fixes)

### 1. First compile attempt (`./gradlew :app:lintDebug :app:testDebugUnitTest`)
- **Result:** FAILED in `:app:compileDebugJavaWithJavac`
- **Root cause:** `ProfileService(Context)` declared `Context app = context.getApplicationContext();` before `this(...)`, which requires Java 25 flexible constructors, whereas `app/build.gradle.kts` sets `sourceCompatibility = JavaVersion.VERSION_11`.
- **Fix:** Moved `getApplicationContext()` into a static `userSupplier(Context)` helper so `this(...)` is the first statement.

### 2. Second compile attempt (`./gradlew :app:lintDebug :app:testDebugUnitTest`)
- **Result:** FAILED in `:app:compileDebugUnitTestJavaWithJavac`
- **Root cause:** `OfflineWiringTest` is in package `...services`, while the test-injection constructors on `CatalogService`, `WatchHistoryService`, and `ProfileService` (and `saveProgressAndFlush(..., callback, queueOnNetworkError)`) were package-private in `...services.catalog`, `...services.watch`, and `...services.profile`.
- **Fix:** Marked those test constructors / overload `public` with `@VisibleForTesting`.

### 3. Latest run after `REVIEW-offline-cache.md` fixes (`./gradlew :app:lintDebug :app:testDebugUnitTest :app:compileDebugAndroidTestJavaWithJavac`)
- **Result:** PASSED (0 lint errors; `androidTest` compiles cleanly)
- **Unit tests (35/35 passed, 0 failed, 0 skipped):**
  - `ApiClientTest`: 3/3
  - `ApiErrorTest`: 8/8
  - `DtoJsonTest`: 4/4
  - `OfflineWiringTest`: 11/11
  - `EpisodeAdapterTest`: 5/5
  - `UiTimeAgoTest`: 4/4
- **Room schema SQL verification (`SakugaVaultDatabase_Impl.java`):**
  - `CachedHomeItem` and `CachedHistoryEntry` `CREATE TABLE IF NOT EXISTS` statements match `SakugaVaultDatabase.CREATE_CACHED_HOME_ITEM_SQL` and `CREATE_CACHED_HISTORY_ENTRY_SQL` exactly.
- **Not yet run:** `:app:connectedDebugAndroidTest` (`adb devices` showed no attached emulator).

## 2026-12-06 — Claude's review run of Gemini's `feat/offline-wiring` working tree

### 4. `./gradlew :app:lintDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest`
- **Result:** PASSED (0 lint errors, 35/35 unit tests, androidTest APK builds)

### 5. `connectedDebugAndroidTest`, package `ca.gbc.comp3074.sakugavault.data.local` (emulator `Medium_Phone_API_37.0`, Android 17)
- **Result:** PASSED, 25/25 — WatchListDaoTest 5, CachedHomeDaoTest 8, CachedHistoryDaoTest 8, SakugaVaultDatabaseMigrationTest 4
- Migration test edit checked: it only changes the call to the new `replaceAll(userId, …)` signature; every assertion is unchanged. Not a manipulated test.

### 6. `BackEndIntegrationTest`
- **Result:** NOT RUN (blocked, not failed)
- **Root cause:** host port 8080 is held by another project's `product-service` container (`GET /api/catalog/home` → Spring 404 "No static resource"); `sakugavault-api-1` was up but with no published port.
- **To unblock:** stop `product-service` (or move it off 8080), then `docker restart sakugavault-api-1` and check for "Now listening on" in its log before running the tests.

### 7. `BackEndIntegrationTest`, retried after freeing port 8080 (Travis OK'd stopping `product-service`)
- Back end: stopped `product-service`; `sakugavault-mysql-1` had been removed, so ran `docker compose up -d --no-build --no-deps mysql redis` and recreated `api`. `GET /api/catalog/home` → 401 (healthy). `sakugavault-redis-1` can't bind 6379 (another project's `product-redis` holds it); the API runs without it.
- **Result:** NOT RUN, 4 attempts, **0 tests executed each time, but Gradle printed `BUILD SUCCESSFUL` and exited 0.** That's a false green. Always check the report's test count, not the exit code.
- **Root cause (environment, not app code):** the emulator's `system_server` keeps dying, so the APK install fails or instrumentation gets a `DeadObjectException`. The crash log shows `FinalizerWatchdogDaemon: ApkAssets.finalize() timed out after 10 seconds` → SIGABRT in system_server → `DeadSystemException` in every app. The emulator is starved for CPU or memory: a 16 GB Mac running the Docker VM (7.7 GB) with ~3.7 GB of containers, two of the projects' stacks at once.
- **To unblock:** free resources (stop the other project's remaining containers, or quit Docker apps not needed), cold-boot the emulator (`-no-snapshot`), and confirm `adb install` succeeds before running the tests.

### 8. `BackEndIntegrationTest`, after freeing memory (Travis OK'd stopping the other project's containers)
- Stopped `order-service`, `inventory-service`, `pgadmin`, `postgres`, `product-redis`; SakugaVault Redis now starts on 6379. Host memory free went from 38% to 48%. Cold-booted the emulator, waited 30 s after boot, and confirmed `adb install` printed Success first.
- **Result:** PASSED, **11 tests, 0 failures, 0 skipped** (test count checked in the HTML report, not just the exit code). This covers Gemini's write-through changes against the live back end: register, login, Home, search, watch page, progress save + flush → history, profile, watchlist, token refresh, logout.
- So the entry 6/7 blockers were environmental (port 8080 taken, then emulator starved for memory), not app failures.

## 2026-12-06 — Gemini update after Claude's review fixes 1–3 & test split

### 9. `./gradlew :app:lintDebug :app:testDebugUnitTest :app:compileDebugAndroidTestJavaWithJavac`
- **Result:** PASSED (0 lint errors; `androidTest` compiles cleanly)
- **Unit tests (42/42 passed, 0 failed, 0 skipped):**
  - `ApiClientTest`: 3/3
  - `ApiErrorTest`: 8/8
  - `DtoJsonTest`: 4/4
  - `CatalogServiceOfflineTest`: 6/6 (write-through, backdrop-over-poster, write-failure resilience, offline fallback with `rowIndex` ordering, empty cache, HTTP error)
  - `ProfileOfflineTest`: 5/5 (`getMyHistory` write-through/fallback/per-user isolation/write-failure resilience + `getMyProfile` write-through/fallback/write-failure resilience/empty-cache error)
  - `ProgressRetryTest`: 7/7 (progress queue with `userId`, HTTP error skip, flush waiter release, worker no-requeue, plus 3 `ProgressSyncWorker.evaluatePreconditions` cases: same user, different user, signed out)
  - `EpisodeAdapterTest`: 5/5
  - `UiTimeAgoTest`: 4/4
- **Not run:** `:app:connectedDebugAndroidTest` (for Claude to run on the emulator).

## 2026-12-06 — splitting the offline work into six stacked branches

Stack: `origin/feat/offline-cache` → `zuheb/bugfix-offlineCache-historyNotPerUser` → `zuheb/bugfix-offlineCache-homeRowOrder` → `travis/feature-offlineHome` → `travis/feature-offlineProfile` → `travis/feature-progressRetry` → `travis/feature-offlineBanner`.

### 10. `./gradlew :app:lintDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest` on each branch
- **First try on `travis/feature-offlineProfile`:** FAILED in `:app:compileDebugUnitTestJavaWithJavac`. `ProfileOfflineTest.java:264: method does not override or implement a method from a supertype`.
- **Root cause:** the test's fake `CachedHistoryDao` stubs `updateProgress(...)`, a DAO method that only arrives with `travis/feature-progressRetry`.
- **Fix:** removed that one stub (`return 0;`, no assertions) from the branch-4 copy of the test; branch 5 adds it back with the DAO method. No assertion was changed.
- **Result after the fix:** all six branches PASSED. Unit tests by branch: 24 → 24 → 30 → 35 → 42 → 42, 0 failures.
- The top branch's code is identical to the working tree it was split from (only two explanatory comments added in `AuthService`).

## 2026-12-07 — merging the offline stack into `main`

### 11. Stacked PRs merged into their base branches, not `main`
- **What happened:** PRs #5–#8 were merged top-down into their stacked base branches. #5 went into `zuheb/bugfix-offlineCache-homeRowOrder` (already in `main`), so none of the offline wiring reached `main`.
- **Fix:** `travis/feature-offlineHome` now merges `travis/feature-progressRetry` (Retry, Banner, Docs) and `origin/main`. The only conflict was `docs/TESTING.md` "What is not covered yet"; both bullets were kept. Pushed as `a2f47b4`. A new PR into `main` replaces #5–#8.
- **Verified on that branch:** lintDebug 0 errors, 42/42 unit tests, androidTest APK builds, Room suite 25/25, Espresso `ui` suite 8/8 (also 8/8 on `origin/main` as a control).
- **Warning for other developers:** when a stack of PRs is merged, merge the bottom PR into `main` first and let GitHub retarget the next one. Merging top-down into base branches leaves the work stranded.

### 12. Back end down: MySQL container had exited
- `sakugavault-mysql-1` had exited, so `sakugavault-api-1` restart-looped with "The database is not ready yet" and the API answered `000`.
- **Fix:** `docker compose up -d --no-build --no-deps mysql`, waited for it to be healthy, then `docker restart sakugavault-api-1`. `GET /api/catalog/home` → 401 (healthy). Starting the API before MySQL is healthy uses up its 10 retries and leaves it down.
- **PRs opened 2026-12-07:** #9 `travis/feature-offlineHome` → `main` (replaces #5–#8), #10 `feat/tablet-layouts` → `main`, #11 `travis/feature-contributionRules` → `main`. All three merge cleanly into `main` in any order.

## 2026-12-07 — full test run on merged `main` (`47c5dff`, after #9, #10, #11)

### 13. `./gradlew :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest`
- **Result:** PASSED. 0 lint errors, 42/42 unit tests, app and androidTest APKs build. The offline branch and the tablet layouts had never been built together before; no problems.

### 14. `./gradlew :app:connectedDebugAndroidTest` (all packages, back end running)
- **Result:** FAILED, 42/44. Room 25/25 and BackEndIntegrationTest 11/11 passed, Espresso 6/8. Both `TabNavigationTest` tests failed with `NullPointerException: Cannot run onActivity since Activity has been destroyed already`.
- **Root cause (environment, not app code):** the test signs out on purpose and its own comment says it expects the back end to be **off**. With the back end on, Home's request gets a 401 and the app correctly sends the user to sign in, which finishes `MainActivity`. The earlier 8/8 runs on 2026-12-06 happened while Docker was stopped.
- **Check:** reran the `ui` package with `sakugavault-api-1` stopped: **8/8 passed**. The test wasn't changed.
- **Warning for other developers:** run the Espresso `ui` package on its own with the back end stopped, and the Room and back-end tests with it running. The README's Tests section now says this. A later fix could make the test independent of the back end, for example by pointing it at an unreachable server.

## 2026-12-07 — demo recording

### 15. Hide the episodes note when the title page already lists episodes
- **Problem:** while recording the demo, the title page showed "Episode list is temporarily unavailable" under a full episode list, because the provider's episode lookup is down when the scrapers have no live source. It looked like an error even though the page worked.
- **Fix (`WatchActivity.loadProviderEpisodes`):** the note now only shows when the page has no episodes of its own. When the provider list loads, it still replaces the page's list as before.
- **Check:** `:app:lintDebug` clean, `:app:testDebugUnitTest` 42/42, and checked by hand on the emulator (no note on Overgeared).
