# Magical Steps

**Step Access** is an offline-first Android accessibility project that explores user-controlled step generation for accessibility testing and personal experimentation.

The application is designed to generate a configurable step count locally and, when explicitly permitted, write step records to Health Connect. It does not inject values into Android's hardware step sensors and does not require root access.

## Project status

Early development. Device compatibility and behavior in third-party applications have not yet been verified.

## Principles

- Kotlin and Jetpack Compose.
- Offline-first; no account and no network permission.
- Health Connect is the supported data destination.
- Explicit permissions and transparent record metadata.
- No root requirement.
- GPL-3.0-or-later.

## Important limitations

Generated records are application-created Health Connect records, not physical sensor events. Applications that rely on hardware sensors, integrity checks, or their own activity detection may ignore them. Using generated records to claim rewards, insurance benefits, or competition results may violate those services' rules.

## Languages

The app interface is planned for English, French, and Arabic, including right-to-left layout.

## License

This project is licensed under the GNU General Public License v3.0 or later. See [LICENSE](LICENSE).
