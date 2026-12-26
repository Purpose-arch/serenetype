# SereneType

[![CI](https://github.com/Purpose-arch/serenetype/actions/workflows/ci.yml/badge.svg)](https://github.com/Purpose-arch/serenetype/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/Purpose-arch/serenetype)](https://github.com/Purpose-arch/serenetype/releases)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

Android keyboard written in Kotlin and Jetpack Compose for Android 8.0+ (API 26–35). Ships with **EN / RU / UK** lowercase UI, core **EN / RU / UK** typing with on-device neural prediction, and extended layouts (`ar`, `de`, `es`, `fr`, `hi`, `it`, `pt`, `zh` Pinyin).

## Download & Verify

Signed APKs and `SHA256SUMS.txt` are published on [Releases](https://github.com/Purpose-arch/serenetype/releases). Stable releases (`vX.Y`) enforce `-PrequireReleaseSigning=true` in CI; beta pre-releases (`vX.Y-beta-N`) are built automatically from `main`.

```bash
sha256sum -c SHA256SUMS.txt
```

| | `SereneType-standard.apk` | `SereneType-offline.apk` |
| --- | --- | --- |
| Application ID | `com.serenetype.keyboard` | `com.serenetype.keyboard.offline` |
| `INTERNET` permission | Enabled | Removed from manifest |
| Extended dictionaries | Bundled | Bundled |
| ONNX Runtime & neural models | Bundled | Bundled |
| Glide neural model | Bundled | Bundled |
| Color emoji font | Not bundled | Bundled (`AppleColorEmoji.ttf`) |

## Features

- **Typing & prediction**: FIFO multi-touch queue (`PointerTrackerQueue`), dimension-normalized per-key touch bias (`TouchBiasStore`), 60% Sacred Core hit-testing (`KeyDetector`), mmap binary Trie dictionary (`.sdict v2`, `BinaryDict.kt`), `SereneLM-Next` Int8 ONNX (`serene_lm_next_int8.onnx`), SentencePiece mmap index, neural glide decoder (`serene_glide_pro.onnx`), and `MorphologyEngine` / `GrammarContextScorer` agreement across EN/RU/UK.
- **Autocorrect & privacy tools**: `Light` / `Balanced` / `Aggressive` presets, Backspace undo with pair memory, personal dictionary, blacklist, text expander, incognito mode, and quarantine buffer for newly learned words.
- **Translation**: keyless inline translator (`translate/`) with configurable provider, language pair, animated wait/done overlays (`GLASS_SWEEP`, `PRISM_WAVE`, `GLYPH_MORPH`, `SCAN_BEAM`), hold duration, and `copy` / `cut` / `paste` feedback.
- **Layout & UI**: Canvas letter grid (`UnifiedLetterGrid.kt`), Serene Design Code v2 (`SereneGlassTokens`, `sereneTactileCapsule`, `DockSpring`, `PrismPopupPhysics`, `SereneHalfResBlur`, `AnimationPreset.OFF` and system reduced-motion support), themes (`iOS Classic`, `iOS 26`, `Graphite`, `Material You`, `OLED`, custom editor), split/one-handed/floating modes, numpad, and hardware keyboard detection.
- **Backdrops & effects**: solid color, image, GIF, or dual-`TextureView` Media3 ExoPlayer video (`FlavorVideoBackdropView.kt`) controlled by `RenderQualityPolicy`; key tap effects (`Ripple`, `Glow`, `Liquid`, `Sparks`, `TAP_WAVE_AGSL`) and falling snow overlay.
- **Panels & controls**: clipboard `recent`/`pinned` `HorizontalPager` with swipe-right delete, swipe-left edit bar, and OTP paste chip (`EXTRA_IS_SENSITIVE`); emoji picker with `en`/`ru`/`uk` search; `hold enter` quick actions (`160–450 ms`); customizable bottom side buttons; top-bar presets; JSON backup.

## Gestures

| Gesture | Action |
| --- | --- |
| Swipe left/right on spacebar | Switch active language |
| Hold + slide on spacebar | Cursor scrubbing |
| Hold `Enter` | Quick actions popup |
| Flick up / hold letter or `123` | Alt characters / quick symbols |
| Swipe left on Backspace | Delete words (slide right to restore) |
| Swipe down on keyboard | Dismiss keyboard |
| Swipe right / left on clipboard card | Delete / edit |
| Hold clipboard card | Pin / unpin |
| Drag floating handle | Move or dock keyboard |

## Privacy & Security

- Zero analytics, telemetry, or ads. `offline` strips `INTERNET` from `AndroidManifest.xml`.
- Explicit `android:networkSecurityConfig` and `android:dataExtractionRules`.
- `HttpDownloadClient` enforces HTTPS-only redirects, `maxBytes` limits, constant-time `MessageDigest.isEqual` SHA-256 verification, and fail-closed mode for pinned artifacts.
- Direct Boot support via `deviceProtectedStorage` for preferences, clipboard state, and touch calibration.

## Project Structure

```text
app/src/main/
├── cpp/         # CMakeLists.txt + whisper_jni.cpp (native VAD; optional whisper.cpp backend)
└── java/com/serenetype/keyboard/
    ├── data/      # DirectBoot DataStore, layouts, HTTP client, backup, EN/RU/UK strings
    ├── gesture/   # Glide decoder and key geometry
    ├── ime/       # InputMethodService, letter grid, panels, overlays, backdrops, effects
    ├── input/     # Pointer queue, Sacred Core hit-testing, composing state, touch bias
    ├── nlp/       # BinaryDict (.sdict v2), SereneLM-Next ONNX, MorphologyEngine, grammar scorer
    ├── theme/     # Theme engine, SereneGlassTokens, SereneMotion, DockSpring, AGSL, haptics
    ├── translate/ # Keyless inline translator and providers
    ├── ui/        # Compose settings screens, search, previews, editors
    └── voice/     # Voice input bridge, audio recorder, model manager, post-processor
app/src/test/        # 38 JVM unit test files
app/src/androidTest/ # Instrumentation tests (flavors, permissions, Direct Boot, BinaryDict)
```

181 Kotlin source files under `app/src/main/java` (all under the 800-line limit; largest: `LayoutEditorSheet.kt`, 672 lines).

## Build & Test

Requires **JDK 17** and **Android SDK** (`compileSdk 35`, `targetSdk 35`, `minSdk 26`).

```bash
# Unit tests & lint (both flavors)
./gradlew testStandardDebugUnitTest lintStandardDebug testOfflineDebugUnitTest lintOfflineDebug

# Instrumentation tests (requires device or emulator)
./gradlew connectedStandardDebugAndroidTest connectedOfflineDebugAndroidTest

# Release APKs
./gradlew assembleStandardRelease assembleOfflineRelease
```

Optional native Whisper ASR: clone `whisper.cpp` into `app/src/main/cpp/whisper.cpp` (or pass `-DWHISPER_CPP_DIR=<path>`). Without it, `CMakeLists.txt` compiles `serenetype_whisper` with native VAD only.

On macOS, `./build_and_install.sh` caches offline assets, runs tests, builds APKs to `dist/`, and installs via `adb`.

## Signing & CI/CD

Local release builds use the debug keystore unless `keystore.properties` or `SERENETYPE_KEYSTORE_*` environment variables are set. CI release builds enforce `-PrequireReleaseSigning=true` and log SHA-256 checksums for every downloaded external asset (optionally enforced via GitHub Actions repository variables: `EN_DICT_SHA256`, `RU_DICT_SHA256`, `UK_DICT_SHA256`, `APPLE_EMOJI_SHA256`).

```bash
./ship.sh none "docs: update README"        # Push with [skip ci]
./ship.sh beta "fix: autocorrect edge case"  # Beta pre-release (replaces prior betas)
./ship.sh release "release: v1.4"            # Stable release (+0.1 from latest tag)
```

## License

[MIT](LICENSE)
