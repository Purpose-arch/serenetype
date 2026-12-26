# [1.4] - 2026-12-26

> **Note:** Legacy build variants (`online`, `foss`, `offlineLite`, `offlineFull`) have been consolidated into `standard` and `offline`. Both now bundle extended dictionaries, neural models, glide typing, and ONNX Runtime.

### Added
- Inline keyless translation from the keyboard with selectable providers, language pairs, hold duration, and animated feedback
- Hold `Enter` quick actions (`160–450 ms`) with slide-to-select popup and layout settings
- Full Ukrainian (`uk`) lowercase UI localization alongside English and Russian
- Clipboard `recent` / `pinned` pager with left-swipe edit bar
- Customizable bottom side button dimensions/opacity, compact top-bar presets, and personal dictionary editor
- Adaptive per-session rendering quality policy and updated ART baseline profile
- Instrumentation tests (`androidTest`) for flavor packaging, `INTERNET` stripping, Direct Boot storage, and `BinaryDict`

### Changed
- Consolidated build flavors into `standard` (keeps `INTERNET`, no bundled emoji font) and `offline` (strips `INTERNET`, bundles `AppleColorEmoji.ttf`)
- Unified video backdrops across both flavors on Media3 ExoPlayer with dual-layer cross-dissolve looping
- Upgraded `SereneLM-Next` and glide neural models
- Unified Liquid Glass styling across controls, popups, and tactile capsules, including half-resolution blur and spring physics
- Replaced standard Material switch in translation settings with `LiquidGlassSwitch` and added translation to settings search
- Switched native Whisper CMake build (`app/src/main/cpp/CMakeLists.txt`) to opt-in via `-PenableNativeWhisper=true`

### Removed
- Removed legacy `plugins/` package, FOSS-only flags, and obsolete `docs/PLUGINS.md`
- Removed unused `MediaPlayer` video backdrop classes

### Fixed
- Clipboard persistence null-safety issues and `VoiceAudioRecorder` start/release race conditions
- Coroutine cancellation handling and mid-gesture popup races
- Dead press animations on bottom side buttons, function keys, and the text-edit panel
- `AnimationPreset.OFF` and system reduced-motion handling
- Main-thread media cleanup and per-frame allocations in backdrop and waveform rendering
- Locale-sensitive case conversions and formatting (`Locale.ROOT`)
- Missing localized TalkBack labels
- Beta `versionCode` ordering relative to stable releases

### Security
- Fail-closed SHA-256 verification and constant-time digest comparison in download client
- Explicit `networkSecurityConfig` and `dataExtractionRules` in manifest
- Narrowed GitHub Actions permissions, enforced signed releases (`-PrequireReleaseSigning=true`), and added `offline` unit tests, lint, and SHA-256 asset logging in CI

### Downloads
- `SereneType-standard.apk` — `com.serenetype.keyboard` (with `INTERNET`)
- `SereneType-offline.apk` — `com.serenetype.keyboard.offline` (no `INTERNET`, bundled `AppleColorEmoji.ttf`)
- Verify checksums with `sha256sum -c SHA256SUMS.txt`
