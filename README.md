# SereneType

[![CI](https://github.com/Purpose-arch/serenetype/actions/workflows/ci.yml/badge.svg)](https://github.com/Purpose-arch/serenetype/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/Purpose-arch/serenetype)](https://github.com/Purpose-arch/serenetype/releases)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

Lightweight multilingual Android keyboard written in Kotlin and Jetpack Compose, engineered to stay **~2.03 MiB** (budget **3.50 MiB**) for the online release APK. Supports Android 8.0+ (API 26–35) with **EN / RU** UI and **EN / RU / UK** core typing plus extended layouts (`ar`, `de`, `es`, `fr`, `hi`, `it`, `pt`, `zh` Pinyin).

## Download

Signed APKs and `SHA256SUMS.txt` are published on the [Releases](https://github.com/Purpose-arch/serenetype/releases) page:

- **Stable (`vX.Y`)**: tested release builds for everyday use.
- **Beta (`vX.Y-beta-N`)**: automated pre-releases from `main`.

### Build variants

| | `SereneType-foss.apk` | `SereneType-online.apk` | `SereneType-offline-lite.apk` | `SereneType-offline-full.apk` |
| --- | --- | --- | --- | --- |
| Application ID | `com.serenetype.keyboard` | `com.serenetype.keyboard` | `com.serenetype.keyboard.offlinelite` | `com.serenetype.keyboard.offlinefull` |
| `INTERNET` permission | Yes (open-source dicts & Whisper models only) | Yes (downloads optional assets) | Removed from manifest | Removed from manifest |
| ONNX Runtime | Bundled via Gradle (MIT) | Downloaded on demand | Bundled | Bundled |
| Extended dictionaries | Downloaded on demand | Downloaded on demand | Bundled in APK | Bundled in APK |
| Apple Color Emoji font | Removed (100% FOSS) | Downloaded on demand | Disabled | Bundled in APK |

## Features

### Typing and text correction
- Multi-touch FIFO pointer queue (`PointerTrackerQueue`) and dimension-normalized per-key touch bias adaptation (`TouchBiasStore`).
- 60% **Sacred Core** spatial hit-testing (`KeyDetector`): dead-center key taps are immune to language-prior overrides, while outer borders blend Gaussian distance with bounded priors.
- Memory-mapped binary Trie dictionary (`.sdict v2`) with Damerau-Levenshtein search, continuous spatial scoring, phonetic pairs, and double-letter tolerance.
- Part-of-speech morphology and context agreement (`MorphologyEngine`, `GrammarContextScorer`) across **English, Russian, and Ukrainian**: handles subject-verb conjugation, preposition-case agreement, consonant alternations, and `-ова-`/`-ева-` stems without overriding valid inflections.
- Autocorrect strength presets (`Light`, `Balanced`, `Aggressive`), instant Backspace undo with pair memory, and long-press word blacklisting.
- Smart punctuation, Auto-Caps, and Double-space period across standard inputs, messengers, and browsers.

### Layout and appearance
- Canvas-rendered unified letter grid (`TextMeasurer` + separated static/pressed `drawBehind` layers) for smooth typing without per-key View overhead.
- **Liquid Glass** design system (`SereneTokens`): `24.dp` outer cards, `16.dp` inner containers, `10.dp` key tiles, `CircleShape` capsules, concentric bottom corners, and specular rims without expensive `RenderEffect` blur.
- Custom bottom and top strip backdrops: solid color (HEX or presets), center-cropped gallery image, looping GIF, or dual-`TextureView` cross-dissolved muted video, with a live pixel resolution hint in settings.
- Built-in themes (`iOS Classic`, `iOS 26`, `Graphite`, `Material You`, `OLED`) and a custom palette editor.
- Split layout (`Auto >= 600dp` / `On` / `Off`), One-Handed mode, Floating mode with dock snap, automatic Numpad, and hardware keyboard detection.
- Local **Whisper** (`whisper.cpp`) voice dictation, **SereneLM-Next** Int8 ONNX prediction, **Key Tap Effects** with `TAP_WAVE_AGSL` backdrop wave reaction, **Falling Snow**, customizable bottom side buttons, clipboard history with pinned items and fresh one-time OTP paste chips (`EXTRA_IS_SENSITIVE`), emoji picker with `en`/`ru`/`uk` search, text expander snippets, custom symbol layers, modular `plugins/`, JSON settings backup, and **EN / RU** lowercase UI.

## Gestures

| Gesture | Action |
| --- | --- |
| **Swipe left/right on spacebar** | Switch active language |
| **Hold + slide on spacebar** | Velocity-accelerated cursor scrubbing (or toggle mode per settings) |
| **Quick flick up on letter key** | Immediately insert primary alt character |
| **Hold letter key / `123` key** | Open alt-character or quick-symbol popup and slide to select |
| **Swipe left on Backspace** | Delete whole words step-by-step; slide right before release to restore |
| **Swipe down on keyboard** | Dismiss keyboard |
| **Swipe right on clipboard card** | Armed frosted-red delete (with haptic detent) |
| **Hold clipboard card** | Pin / unpin snippet |
| **Drag floating handle** | Reposition floating keyboard or snap down to dock |

## Privacy

- Zero analytics, telemetry, or ads.
- The `offline` flavor strips the `INTERNET` permission from `AndroidManifest.xml`.
- Incognito mode disables dictionary learning, touch bias updates, and clipboard history in password fields, private browser tabs, and `IME_FLAG_NO_PERSONALIZED_LEARNING` inputs.
- New words pass through a quarantine buffer before entering the personal dictionary.

## Project structure

```text
app/src/main/java/com/serenetype/keyboard/
├── data/     # DirectBoot-safe DataStore preferences, layouts, dictionary engine, backup, EN/RU strings
├── gesture/  # Glide trajectory decoder and key geometry
├── ime/      # InputMethodService, unified letter grid, panels, bottom backdrop, key tap effects, snowfall
├── input/    # Pointer queue, Sacred Core key hit-testing, composing state, normalized touch bias
├── nlp/      # BinaryDict (.sdict v6), SereneLM-Next ONNX engine, MorphologyEngine, GrammarContextScorer
├── plugins/  # Plugin catalog, manager, and SHA-256 package verifier
├── theme/    # Theme tokens, Liquid Glass styling, AGSL shaders, motion specs
├── ui/       # Compose settings screens, interactive previews, and editors
└── voice/    # Local whisper.cpp engine, model manager, and dictation UI
```

## Building from source

Requirements: **JDK 17** and **Android SDK** (`compileSdk 35`, `minSdk 26`).

### Gradle (macOS / Linux / Windows)

```bash
./gradlew testFossDebugUnitTest
./gradlew assembleFossRelease assembleOnlineRelease assembleOfflineLiteRelease assembleOfflineFullRelease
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
./ship.sh release "Release v1.3"           # Publish stable release (+0.1 from latest tag)
```

## FAQ & Troubleshooting

- **Why is the online APK ~2.03 MiB?**
  SereneType uses R8 full-mode shrinking, Canvas-drawn key grids, and on-demand downloads for ONNX Runtime, extended `.sdict` dictionaries, and the Apple Color Emoji font, while bundling only the compact native Whisper voice library.
- **Does it work before unlocking the phone (DirectBoot)?**
  Yes. Preferences (`DirectBootDataStoreHolder`), clipboard dismissed state, and touch-bias calibration all use `deviceProtectedStorage` so the keyboard works on lock-screen inputs.
- **System back gesture triggers when swiping clipboard cards or emoji pages**
  `ClipboardPanel` and `EmojiPickerPanel` apply `systemGestureExclusion()` so Android's edge-back gesture yields to horizontal card swipes and category paging.
- **Hardware keyboard hides the soft keyboard**
  Enable **Show soft keyboard with hardware keyboard** in Settings -> Typing / Layout to keep on-screen keys visible when a physical keyboard is attached.

## License

[MIT](LICENSE)
