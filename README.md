# Pills & Supplements Counter and Reminder

Android app (Kotlin, Jetpack Compose, Material 3) for tracking pills and supplements:
dose reminders with push notifications, automatic pill counting, low-stock alerts,
adherence insights and AdMob ads.

- Package: `com.harrycodess.pills`
- Min SDK 26 (Android 8.0), target SDK 37
- Version 1.1.0 (versionCode 4)

## Features

- **Today**: the selected day's doses grouped into morning, afternoon and evening, with a
  progress ring. Tap **Take** to log a dose (tap again to undo), pick a day from the week strip,
  and log as-needed items.
- **Add / edit**: name, type, form, strength, dose per intake, colour, schedule (every day,
  chosen weekdays, or as needed), any number of reminder times, food timing, stock on hand,
  low-stock alert level and notes.
- **Reminders**: a notification at each reminder time with **Taken** and **Snooze** buttons.
  Each dose has its own notification and snooze. Reminders come back after a reboot, a
  time-zone change or an app update.
- **Remind again if not taken** (new in 1.1.0): if a dose isn't marked as taken, a "Did you take
  it?" reminder follows after 15, 30 or 60 minutes, up to 3 times. Set it in Settings
  (default: 30 minutes, twice). Snoozing or tapping Taken stops it.
- **Half and decimal doses** (new in 1.1.0): doses step in halves (0.5 tablet, 2.5 ml) and stock
  accepts decimals.
- **Stock counting**: each logged dose comes off the stock. You get a notification when an item
  falls to its alert level, plus an optional daily summary of everything running low at a time
  you choose.
- **Cabinet**: search, filters (All, Supplements, Medications, Low stock), stock bars, days of
  supply and one-tap refills.
- **Insights**: 7-day and 30-day adherence, current streak, a 7-day chart and a breakdown per item.
- **Share report** (new in 1.1.0): a plain-text 30-day adherence report (overall, per item,
  as-needed use, day by day, low stock) to send to a doctor, pharmacist or carer from any app.
- **Settings**: notification and exact-alarm permissions, snooze length, the low-stock reminder
  and its time, the default alert level, a test notification and ad privacy choices.
- **Ads**: an adaptive banner above the bottom menu, and an interstitial after saving a
  medication (at most one every 2 minutes). Google's consent form is shown first where the law
  requires it (EEA/UK).

## Build

1. Open the project folder in Android Studio (Ladybug or newer).
2. Let Gradle sync. It downloads the Android Gradle Plugin and libraries from Google Maven.
3. Run the `app` configuration on a device or emulator, or run `./gradlew assembleDebug`.

Unit tests for the scheduling, stock and storage logic: `./gradlew testDebugUnitTest`.

## AdMob IDs

`defaultConfig` in `app/build.gradle.kts` holds the live IDs, used by **release** builds. The
`debug` build type overrides them with Google's test IDs, so testing never touches live ads
(clicking your own live ads can get an AdMob account suspended).

Also set up the GDPR consent message in AdMob (Privacy & messaging); the app already shows it.

### How ads are requested (match rate)

Match rate is filled requests ÷ requests, so every request that can't be filled or shown lowers
it. Version 1.1.0 keeps requests to ones that can be filled and shown:

- **Banner**: one AdView for the whole session. It stays alive when the add/edit screen opens
  (hidden and paused there) instead of being destroyed and re-requested. After the first ad,
  the SDK's own refresh takes over; a failed first load is retried at most twice (after 1 and 3
  minutes). Nothing is requested in the background or while hidden.
- **Interstitial**: loaded only when the add/edit screen opens (the one place it can show), never
  while one is loading or ready, with a 5-minute cool-down after a failure and a fresh load only
  when a loaded ad is near its 1-hour expiry. Shown after saving, at most once every 3 minutes.

In the AdMob console, set the banner's refresh rate to 60 seconds or more (or "Google optimized").
Short refresh intervals add requests in sessions that are mostly short.

## Database

Room exports each schema version to `app/schemas/` (created on the first build; commit it). Version 2
stores dose, stock and pack size as decimals; `data/Migrations.kt` upgrades existing installs
from version 1 without losing data. Any future schema change needs a new version and migration.

## Play Store notes

- The app asks for **Alarms & reminders** (`SCHEDULE_EXACT_ALARM`) so reminders arrive on the
  exact minute. If the user doesn't allow it, reminders still arrive, but Android may delay them
  by a few minutes. The Today and Settings screens show a prompt to allow it.
- Declare **Ads: yes** and fill in the Data safety form for the AdMob SDK.

## Project layout

```
app/src/main/java/com/harrycodess/pills/
  domain/      scheduling and stock maths (plain Kotlin, unit tested)
  data/        Room database, settings (DataStore), repository
  reminders/   AlarmManager scheduling, notifications, broadcast receivers
  ads/         consent, banner, interstitial
  ui/          Compose screens: today, cabinet, edit, insights, settings
```

Font: Plus Jakarta Sans (SIL Open Font License, see `licenses/`).
