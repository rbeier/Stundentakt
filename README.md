# Stundentakt

*Stundentakt* is German for “hourly intervals.”

Set hourly limits for individual Android apps or groups of apps.
For example, give Instagram and TikTok five minutes per hour combined.

## Why hourly?

You can use up a 30-minute daily limit before breakfast. I wanted shorter
scrolling sessions without locking myself out for the rest of the day.

No ads, accounts, analytics, or `INTERNET` permission.
Usage records stay on the device and expire after 24 hours.

## Installation

Stundentakt is not on F-Droid or Google Play yet. Right now, you can install it
via [Obtainium](https://obtainium.imranr.dev/) for automatic updates, or
sideload the APK directly from the [latest GitHub release](https://github.com/rbeier/Stundentakt/releases/latest).

[<img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="60" />](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/rbeier/Stundentakt)

## Screenshots

<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="200" alt="Onboarding explaining hourly limits" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="200" alt="Plan editor with fixed or sliding window and active periods" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="200" alt="90-second waiting screen before changing an existing plan" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="200" alt="Plan overview showing remaining hourly quota" />
</p>

## Tech stack

Android 12+, Kotlin, Jetpack Compose, Material 3, Room, DataStore.

## Documentation

See [docs/](docs/) for requirements, architecture decisions, implementation plans,
and manual tests (in German).

**Development note:** This codebase was developed using AI coding agents.

## License

[GPL 3](LICENSE)
