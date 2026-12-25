# Development

## Project layout

```
app/src/main/
├── assets/                foods.json (178 foods, USDA values) · recipes.json (163 recipes)
└── java/com/mango/
    ├── MangoApp.kt        Application: creates the DB and repository, seeds assets
    ├── MainActivity.kt
    ├── data/              Room entities, DAOs, database, Repository, backups, Open Food Facts client
    ├── domain/            Pure Kotlin engines, no Android imports, unit-tested
    │   ├── Nutrition.kt       Mifflin-St Jeor, TDEE, ISSN/ACSM macro and micronutrient targets
    │   ├── MealPlanner.kt     Dislike filter, recipe scoring, anti-repetition, shopping list, FEFO deduction
    │   ├── WholeChicken.kt    Whole-bird planning, fridge/freezer allocation, kitchen prep tasks
    │   └── FoodPreferences.kt Carb and protein choices, substitutions
    └── ui/                Compose screens, each with its ViewModel in the same file
```

## Build and test

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest   # domain engine tests (app/src/test)
```

Requires JDK 17+ and the Android SDK (platform 35).

The unit tests cover the pure Kotlin engines in `domain/` (planning, nutrition, whole chicken), the backup format and the update of a Mango 1.2 database (`MigrationTest`, on its real schema). Every push builds a debug APK on GitHub Actions (`.github/workflows/android.yml`).

## Releases

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Write the notes of the new version in `.github/release-notes.md`.
3. Push. The *Release* workflow (`.github/workflows/release.yml`) sees the notes change, runs the tests, builds the release APK signed with the key stored in the repository secrets `MANGO_KEYSTORE_BASE64` and `MANGO_KEYSTORE_PASSWORD`, and publishes `Mango-v<versionName>.apk` in a GitHub Release tagged `v<versionName>`. A version that is already released is skipped; without the secrets the workflow stops instead of publishing an APK that couldn't update the installed app.

A pushed `v*` tag, or a manual run from the Actions tab, publishes a release the same way.

## README screenshots

`.github/workflows/screenshots.yml` runs `ReadmeScreenshots` (Robolectric, native graphics): the real screens are rendered with demo data and uploaded as an artifact. Run it from the Actions tab after a UI change.

## Backup format

Options → Backup & restore writes everything the user created or changed to a JSON file they choose (profile and options, custom/edited/removed recipes, own foods, pantry, barcodes, meal plan). Bundled data isn't included. Ids are cross-referenced by name so a backup restores on a fresh install. With auto-save on, one chosen file is rewritten a few seconds after every change. Restoring keeps the previous data aside so it can be undone.

Android's own backup, to the user's Google account or straight to a new phone, holds the database only (`data_extraction_rules.xml`, and `backup_rules.xml` before Android 12). The auto-save file can't be reached from another phone, so its setting stays behind.

## Climbing data of Mango 1

Climbing training moved to its own app, [Klimb](https://github.com/Vagharlix/Klimb), with Mango 2.0. Database version 11 sets the climbing settings and test results aside in the table `climbing_export`, as JSON in the shape of a Mango 1 backup (format 3), which Klimb reads. Options → Climbing moved to Klimb writes that JSON to a file, then can delete it. Backups (format 4) carry it in the field `climbing`.
