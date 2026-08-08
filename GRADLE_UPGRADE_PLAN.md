# Gradle and Android SDK Upgrade Plan

Status: Proposed — not yet implemented  
Prepared: August 2026

## Purpose

Modernize the Android build toolchain, SDK levels, and dependencies without changing the wallet database schema or risking existing user data.

The upgrade will be performed in small, independently verifiable phases. Import/export modernization is intentionally deferred to a separate review and implementation decision.

## Current Baseline

| Component | Current value |
| --- | --- |
| Android Gradle Plugin | 8.4.0 |
| Gradle wrapper | 8.6 |
| JDK | 17 |
| `compileSdk` | 34 |
| `targetSdk` | 34 |
| `minSdk` | 21 |
| Room | 2.7.2 |
| AppCompat | 1.7.1 |
| ConstraintLayout | 2.2.1 |
| Espresso | 3.3.0 |
| AndroidX Test Core | 1.6.1 |
| AndroidX Test JUnit | 1.2.1 |
| JUnit | 4.13.2 |

## Recommended Target State

| Component | Recommended value | Notes |
| --- | --- | --- |
| Android Gradle Plugin | 8.13.2 | Supports API 36/36.1 without requiring the larger AGP 9 migration |
| Gradle wrapper | 8.13 | Required by AGP 8.13 |
| JDK | 17 | Already installed and compatible |
| `compileSdk` | 36 | Enables compilation against Android 16 APIs |
| `targetSdk` | 36 | Apply only after compatibility preparation and testing |
| `minSdk` | 21 | Preserve Android 5.x support |
| Room | 2.7.2 | Latest Room line compatible with `minSdk 21` |
| AppCompat | 1.7.1 | Keep current stable version |
| ConstraintLayout | 2.2.2 | Stable patch update |
| Espresso | Remove if still unused; otherwise 3.7.0 | No current Espresso imports were found |
| AndroidX Test Core | 1.7.0 | Stable test-library update |
| AndroidX Test JUnit | 1.3.0 | Stable test-library update |
| JUnit | 4.13.2 | Keep current version |

AGP 9.x is deliberately excluded from this upgrade. AGP 8.13 provides everything required for API 36 while avoiding AGP 9 DSL and build-behavior migrations. AGP 9 can be considered later as its own task.

## Non-Goals

This upgrade must not include:

- Room entity, DAO, table, column, database-version, or migration changes.
- Changes to existing wallet records.
- Import/export behavior changes.
- Google Drive backup integration.
- Conversion from Java to Kotlin.
- Conversion from XML Views to Jetpack Compose.
- Migration to AGP 9.
- Raising `minSdk` from 21.
- Broad UI redesigns unrelated to SDK compatibility.

## Database Safety Rules

Build-tool, dependency, and SDK-level upgrades do not inherently modify the Room database. To keep that guarantee explicit:

1. Do not change `WalletEntity`, `WalletDao`, the Room database version, or registered migrations during this work.
2. Do not add destructive migration fallbacks.
3. Keep the existing database filename unchanged.
4. Confirm the exported Room schema remains structurally unchanged.
5. Test by installing the upgraded APK over an already installed version containing representative wallet entries.
6. Verify entry count, amounts, details, timestamps, totals, searching, and ordering after the APK upgrade.

If a database-related change becomes necessary, stop this upgrade and handle it as a separate migration task.

## Phase 0 — Establish the Baseline

Before changing versions:

1. Record the current successful build commands and installed test environment.
2. Build the current debug APK with JDK 17.
3. Preserve or generate a baseline APK for the installed-version upgrade test.
4. Create representative test data containing:
   - Positive and negative amounts.
   - Zero amount.
   - Long and empty details.
   - Old and recent timestamps.
5. Record the current Room schema and database version.
6. Confirm the existing Room migration instrumentation test passes.

Suggested baseline command:

```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-17'
.\gradlew.bat assembleDebug
```

## Phase 1 — Upgrade the Build Toolchain and `compileSdk`

Make only the following changes:

1. Upgrade Android Gradle Plugin from 8.4.0 to 8.13.2.
2. Upgrade the Gradle wrapper from 8.6 to 8.13.
3. Upgrade `compileSdk` from 34 to 36.
4. Keep `targetSdk` at 34.
5. Keep `minSdk` at 21.
6. Keep JDK 17.
7. Keep the current Groovy build-script structure to minimize unrelated changes.

Do not combine this phase with AGP 9, Kotlin DSL, version catalogs, or plugin-DSL modernization.

Validation:

- Run one debug build.
- Run the existing unit tests.
- Run lint once and review new SDK-related findings.
- Confirm debug and release resource processing still succeeds.
- Confirm Room schema output has not changed unexpectedly.

## Phase 2 — Dependency Cleanup and Stable Updates

Apply dependency changes separately from the toolchain upgrade:

1. Keep AppCompat at 1.7.1.
2. Update ConstraintLayout from 2.2.1 to 2.2.2.
3. Keep Room at 2.7.2 while `minSdk 21` is supported.
4. Remove the explicit `appcompat-resources` dependency if dependency inspection confirms it is supplied transitively by AppCompat.
5. Remove the Kotlin BOM because the project contains no Kotlin source or Kotlin Gradle plugin, unless dependency inspection reveals a concrete reason to retain a BOM.
6. Remove Espresso if it remains unused. If UI tests begin using Espresso, update it to 3.7.0 instead.
7. Update AndroidX Test Core to 1.7.0.
8. Update AndroidX Test JUnit to 1.3.0.
9. Keep JUnit at 4.13.2.
10. Remove `fileTree` only if the `libs` directory contains no local JAR dependencies and none are planned.

Validation:

- Inspect the resolved debug and Android-test dependency graphs.
- Run one debug build and the existing tests.
- Run the Room migration instrumentation test once after all dependency changes are complete.

## Phase 3 — Prepare for `targetSdk 35`

Do not change `targetSdk` yet. First address Android 15 compatibility:

1. Add correct system-bar inset handling for both activities and their main layouts.
2. Check dialogs, list content, search controls, totals, and Add/Subtract actions under gesture and three-button navigation.
3. Test status-bar and navigation-bar contrast in the existing AppCompat theme.
4. Review Android 15 behavior changes relevant to this app.
5. Complete the separately approved import/export review described below.

After those items pass, set `targetSdk` to 35 and smoke-test the complete app on Android 15.

## Deferred Gate — Import/Export Review

Import/export modernization is not part of this Gradle upgrade plan and must not be implemented implicitly.

Before raising `targetSdk` beyond 34, review and separately approve a focused import/export change because the app currently combines the Storage Access Framework with legacy storage permissions and legacy external-storage handling.

The later review should decide whether to:

- Use `ACTION_CREATE_DOCUMENT` for every supported Android version when exporting.
- Use `ACTION_OPEN_DOCUMENT` for every supported Android version when importing.
- Remove unnecessary `READ_EXTERNAL_STORAGE` and `WRITE_EXTERNAL_STORAGE` requests.
- Remove `requestLegacyExternalStorage`.
- Remove code paths below API 19, which are unreachable while `minSdk` is 21.
- Preserve file format compatibility with all existing backup files.

Until that decision is made and tested, `targetSdk` should remain 34 even if AGP, Gradle, dependencies, and `compileSdk` have already been upgraded.

## Phase 4 — Upgrade to `targetSdk 36`

After API 35 compatibility and import/export work are complete:

1. Review Android 16 behavior changes.
2. Confirm edge-to-edge works without an opt-out.
3. Confirm normal back navigation works with predictive back behavior.
4. Test activity recreation and state preservation.
5. Test the layouts on a phone, a tablet-sized emulator, landscape, split-screen, and increased font size.
6. Set `targetSdk` to 36.

The app currently has no obvious custom back interception or forced-orientation declaration, so those Android 16 changes are expected to be manageable. They still require manual validation.

## Final Validation Matrix

Use proportionate testing rather than running the full matrix after every small edit.

| Environment | Purpose |
| --- | --- |
| API 21 | Verify retained minimum-SDK support |
| API 29 | Verify older storage/runtime behavior |
| API 35 | Verify Android 15 edge-to-edge behavior |
| API 36 | Verify Android 16 target behavior |
| Existing installed APK → upgraded APK | Verify database and preference preservation |

Final checks:

- Debug build succeeds.
- Release build succeeds with shrinking enabled.
- Unit tests pass.
- Room migration instrumentation test passes.
- Lint has no newly introduced blocking findings.
- Existing installed wallet data remains unchanged.
- Add, Subtract, Edit, Clone, Copy, Delete, search, filters, totals, privacy toggle, time-format toggle, and all ordering options work.
- Import/export behavior is tested only after its separate implementation is approved.

## Suggested Commit Structure

Keep changes easy to review and revert:

1. `build: upgrade AGP, Gradle and compileSdk`
2. `build: update and clean AndroidX dependencies`
3. `ui: prepare layouts for Android 15 edge-to-edge`
4. Separate future commit for import/export modernization
5. `build: target Android 15`
6. `build: target Android 16`

Do not combine database migrations with any of these commits.

## Completion Criteria

The upgrade is complete when:

- AGP 8.13.2, Gradle 8.13, JDK 17, `compileSdk 36`, and `targetSdk 36` are in use.
- `minSdk 21` remains supported.
- Dependencies match the approved stable versions or documented exceptions.
- API 35 and API 36 runtime behavior has been addressed.
- Import/export has been separately reviewed and approved.
- An APK upgrade over existing user data succeeds without altering or losing wallet entries.

## Official References

- [Android Gradle Plugin 8.13 release notes](https://developer.android.com/build/releases/agp-8-13-0-release-notes)
- [Set up the Android 16 SDK](https://developer.android.com/about/versions/16/setup-sdk)
- [Android 15 behavior changes for targeted apps](https://developer.android.com/about/versions/15/behavior-changes-15)
- [Android 16 behavior changes for targeted apps](https://developer.android.com/about/versions/16/behavior-changes-16)
- [Google Play target API requirements](https://support.google.com/googleplay/android-developer/answer/11926878?hl=en-GB)
- [Room release notes](https://developer.android.com/jetpack/androidx/releases/room)
- [AppCompat release notes](https://developer.android.com/jetpack/androidx/releases/appcompat)
- [ConstraintLayout release notes](https://developer.android.com/jetpack/androidx/releases/constraintlayout)
- [AndroidX Test release notes](https://developer.android.com/jetpack/androidx/releases/test)
