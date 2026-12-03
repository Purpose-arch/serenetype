# SereneType

[![CI](https://github.com/Purpose-arch/serenetype/actions/workflows/ci.yml/badge.svg)](https://github.com/Purpose-arch/serenetype/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/Purpose-arch/serenetype)](https://github.com/Purpose-arch/serenetype/releases)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

Android keyboard written in Kotlin and Jetpack Compose for English, Russian, and Ukrainian. Supports Android 8.0+ (API 26–35).

## Download

Signed APKs and `SHA256SUMS.txt` are published on the [Releases](https://github.com/Purpose-arch/serenetype/releases) page:

- **Stable (`vX.Y`)**: tested release builds for everyday use.
- **Beta (`vX.Y-beta-N`)**: automated pre-releases from `main`.

### Build variants

Both flavors use separate application IDs so you can keep them installed side by side:

| | `SereneType-online.apk` | `SereneType-offline.apk` |
| --- | --- | --- |
| Application ID | `com.serenetype.keyboard` | `com.serenetype.keyboard.offline` |
| `INTERNET` permission | Yes (downloads optional assets) | Removed from manifest |
| Extended dictionaries (`en`, `ru`, `uk`) | Downloaded on demand | Bundled in APK |
| Apple Color Emoji font | Downloaded on demand | Bundled in APK |
| APK size | Smaller | Larger |

## Features

### Typing and text correction
- Multi-touch FIFO pointer queue (`PointerTrackerQueue`) and per-key touch bias adaptation (`TouchBiasStore`).
- Memory-mapped binary Trie dictionary (`.sdict v2`) with Damerau-Levenshtein search, spatial key scoring, phonetic pairs, and double-letter tolerance.
- Part-of-speech morphology and context agreement (`MorphologyEngine`, `GrammarContextScorer`) for Russian, Ukrainian, and English: handles subject-verb conjugation, preposition-case agreement, consonant alternations, and `-ова-`/`-ева-` stems without overriding valid inflections.
- Autocorrect strength presets (`Light`, `Balanced`, `Aggressive`), instant Backspace undo with pair memory, and long-press word blacklisting.
- Smart punctuation, Auto-Caps, and Double-space period across standard inputs, messengers, and browsers.

### Layout and appearance
- Canvas-rendered letter grid (`TextMeasurer`).
- Separated rounded keyboard card with concentric bottom corners and either a configurable Glass Rim or a borderless edge.
- Custom bottom area backdrop: solid color (HEX or presets), center-cropped gallery image, looping GIF, or muted looping video, with a live pixel resolution hint in settings.
- Built-in themes (`iOS Classic`, `iOS 26`, `Graphite`, `Material You`, `OLED`) and a custom palette editor.
- Split layout (`Auto >= 600dp` / `On` / `Off`), One-Handed mode, automatic Numpad, and hardware keyboard detection.
- Gestures: spacebar cursor control, spacebar language switch, Backspace swipe-to-delete words, and swipe-down to dismiss.
- Clipboard history with pinned items and one-time OTP paste chips, emoji picker with `en`/`ru`/`uk` search, text expander snippets, custom symbol layers, JSON settings backup, and English/Russian UI.

## Privacy

- No analytics, telemetry, or ads.
- The `offline` flavor removes the `INTERNET` permission from `AndroidManifest.xml`.
- Incognito mode disables dictionary learning, touch bias updates, and clipboard history in password fields, private browser tabs, and `IME_FLAG_NO_PERSONALIZED_LEARNING` inputs.
- New words go through a quarantine buffer before entering the personal dictionary.

## Project structure

```text
app/src/main/java/com/serenetype/keyboard/
├── data/   # DataStore preferences, layouts, dictionary engine, backup
├── ime/    # InputMethodService, keyboard UI, bottom backdrop, text input processor
├── input/  # Pointer queue, key hit-testing, composing state, touch bias
├── nlp/    # BinaryDict (.sdict), MorphologyEngine, GrammarContextScorer
├── theme/  # Theme tokens, Liquid Glass styling, motion specs
└── ui/     # Compose settings screens and editors
```

## Building from source

Requirements: **JDK 17** and **Android SDK** (`compileSdk 35`, `minSdk 26`).

### Gradle (macOS / Linux / Windows)

```bash
./gradlew testOnlineDebugUnitTest
./gradlew assembleOnlineRelease assembleOfflineRelease
```

APKs are written to `app/build/outputs/apk/<flavor>/release/`.

### macOS helper script

`build_and_install.sh` sets up JDK 17 / Android SDK / ADB via Homebrew, caches offline dictionaries and `AppleColorEmoji.ttf` in `~/.cache/serenetype/offline-assets/`, runs unit tests, builds both release APKs into `dist/`, and installs them over `adb` if a device is connected:

```bash
chmod +x build_and_install.sh && ./build_and_install.sh
```

## Signing and CI

Local release builds fall back to the debug keystore unless you provide either `keystore.properties` in the repo root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) or environment variables:

```text
SERENETYPE_KEYSTORE_PATH
SERENETYPE_KEYSTORE_PASSWORD
SERENETYPE_KEY_ALIAS
SERENETYPE_KEY_PASSWORD
```

GitHub Actions (`.github/workflows/ci.yml`) runs unit tests, builds both APKs, generates `SHA256SUMS.txt`, and publishes releases. You can trigger the desired mode via `./ship.sh`:

```bash
./ship.sh none "Docs: update README"       # Push with [skip ci]
./ship.sh beta "Fix autocorrect edge case" # Replace old beta pre-release with vX.Y-beta-N
./ship.sh release "Release v1.1"           # Publish stable release (+0.1 from latest tag)
```

## License

[MIT](LICENSE)
