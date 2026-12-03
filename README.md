# Pills & Supplements Counter and Reminder

Android app (Kotlin, Jetpack Compose, Material 3) for tracking pills and supplements:
dose reminders with push notifications, automatic pill counting, low-stock alerts,
adherence insights and AdMob ads.

- Package: `com.harrycodess.pills`
- Min SDK 26 (Android 8.0), target SDK 35

## Features

- **Today**: the selected day's doses grouped into morning, afternoon and evening, with a
  progress ring. Tap **Take** to log a dose (tap again to undo), pick a day from the week strip,
  and log as-needed items.
- **Add / edit**: name, type, form, strength, dose per intake, colour, schedule (every day,
  chosen weekdays, or as needed), any number of reminder times, food timing, stock on hand,
  low-stock alert level and notes.
- **Reminders**: a notification at each reminder time with **Taken** and **Snooze** buttons.
  Reminders come back after a reboot, a time-zone change or an app update.
- **Stock counting**: each logged dose comes off the stock. You get a notification when an item
  falls to its alert level, plus an optional daily summary of everything running low at a time
  you choose.
- **Cabinet**: search, filters (All, Supplements, Medications, Low stock), stock bars, days of
  supply and one-tap refills.
- **Insights**: 7-day and 30-day adherence, current streak, a 7-day chart and a breakdown per item.
- **Settings**: notification and exact-alarm permissions, snooze length, the low-stock reminder
  and its time, the default alert level, a test notification and ad privacy choices.
- **Ads**: an adaptive banner above the bottom menu, and an interstitial after saving a
  medication (at most one every 2 minutes). Google's consent form is shown first where the law
  requires it (EEA/UK).

## Build

1. Open the project folder in Android Studio (Ladybug or newer).
2. Let Gradle sync. It downloads the Android Gradle Plugin and libraries from Google Maven.
3. Run the `app` configuration on a device or emulator, or run `./gradlew assembleDebug`.

Unit tests for the scheduling and stock logic: `./gradlew testDebugUnitTest`.

## Before publishing: AdMob IDs

The project ships with Google's **test** IDs. Replace all three in `app/build.gradle.kts`:

```kotlin
manifestPlaceholders["admobAppId"] = "ca-app-pub-XXXXXXXXXXXXXXXX~XXXXXXXXXX"
buildConfigField("String", "ADMOB_BANNER_ID", "\"ca-app-pub-XXXXXXXXXXXXXXXX/XXXXXXXXXX\"")
buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"ca-app-pub-XXXXXXXXXXXXXXXX/XXXXXXXXXX\"")
```

Keep the test IDs while developing. Clicking your own live ads can get an AdMob account suspended.

Also set up the GDPR consent message in AdMob (Privacy & messaging); the app already shows it.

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
