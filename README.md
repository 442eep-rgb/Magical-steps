# Magical Steps

**Step Access** is an offline-first Android accessibility experiment for generating a configurable step count and writing clearly identified records to Health Connect.

The application does not inject events into Android's hardware step sensor. It writes application-generated step records to Health Connect only after the user grants permission.

## Current status

Early development. The core generator, Android interface, Health Connect writer, and foreground service are implemented. CI run [#80](https://github.com/442eep-rgb/Magical-steps/actions/runs/50416369530) passed the unit tests and debug APK build. Physical-device behavior and third-party pedometer compatibility remain unverified.

## Features

- Kotlin, Jetpack Compose and Material 3.
- Pure Kotlin step generator with injectable monotonic clock.
- Presets: 60, 90 and 110 steps per minute; custom range 10–200.
- Start, stop, reset and active-duration tracking.
- Health Connect step-record writer using client record IDs.
- Foreground health service with a persistent Stop action.
- English, French and Arabic interface with RTL support.
- Offline-first. No account and no INTERNET permission.

## Important behavior and limitations

- Generated values are not hardware sensor events and do not alter Android's system step counter.
- Records written to Health Connect are marked as manual entries and use app-generated client record IDs.
- `ACTIVITY_RECOGNITION` is requested only as an Android foreground-service prerequisite. The app does not use it to read sensor steps.
- Apps that read hardware sensors directly, apply integrity checks, or maintain their own activity detection may ignore Health Connect records.
- Using generated records for rewards, insurance benefits, competitions, or other claims may violate the relevant service rules.
- Compatibility with third-party pedometers is untested. Do not treat this app as a way to bypass an app's rules.

## Build

Requirements: JDK 17, Android SDK 37.1 (compile); target API 36, and Gradle 9.6.0.

```sh
gradle test assembleDebug
```

The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions uploads it as the `magical-steps-debug-apk` artifact.

## Languages

- [English](README.md)
- [Français](docs/README-fr.md)
- [العربية](docs/README-ar.md)

## Documentation

- [How it works](docs/how-it-works.md)
- [Permissions](docs/permissions.md)
- [Compatibility matrix](docs/compatibility.md)
- [Contributing](CONTRIBUTING.md)

## License

GPL-3.0-or-later. See [LICENSE](LICENSE).
