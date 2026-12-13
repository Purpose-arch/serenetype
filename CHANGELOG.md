# Changelog

## What's New (v1.3)

### Local Whisper Voice Input & Dictation UI (~3 MB Online APK)
- Added on-device **Whisper** (`whisper.cpp` v1.7.4 JNI) voice typing alongside external engines (`Futo Voice`, `Whisper IME`, `System`), increasing the online release APK footprint to **~3 MB**.
- Added `.bin` model download/import, VAD silence auto-stop (`500–1200 ms`), auto-punctuation, streaming text preview, and configurable triggers (top bar mic, bottom side buttons, or spacebar hold).
- Added **iOS 18 keyboard** and **iOS 15 waveform** (`IosDictationWaveform`) dictation styles.

### SereneLM-Next, Offline T9 Pro & Extended Languages
- Integrated **SereneLM-Next** Int8 ONNX neural prediction with SentencePiece tokenization, bidirectional scoring, calibrated subword length normalization, and arc-length glide resampling.
- Upgraded the 6-layer `serene_t9_pro` / `v9 static_int8` offline T9 models (EN/RU/UK) and multilingual Glide neural model, plus `GrammarContextScorer` homophone, transitive verb, genitive noun, and Russian preposition+adjective+noun agreement rules.
- Added extended language layouts and dictionaries (`ar`, `de`, `es`, `fr`, `hi`, `it`, `pt`, `zh` Pinyin) and modularized dictionary/scoring components (`CandidateScorer`, `DictionaryCorrection`, `DictionaryRepository`, `GlideAndPhraseDecoder`, `UserDictionaryStore`).

### Key Tap Effects & AGSL Backdrop Wave Reaction
- Added **Key Tap Effects** (`KeyTapEffectOverlay`) with **Ripple**, **Glow**, **Liquid**, and **Sparks** styles, **Accent**, **Ice**, and **Prism** color modes, exact touch-coordinate emission, localized radius, wave interference, and crowd damping.
- Added `TAP_WAVE_AGSL` water-ripple backdrop shader (`LiquidGlassShader`) reacting on solid, photo, and video wallpapers with subtle neighboring key wave reaction.

### Winter Snowfall
- Added **Falling Snow** (`KeyboardSnowfallOverlay`) with **Background**, **Foreground**, and **All Planes** layer modes, wind direction (`-45°..45°`), and speed (`0.3x..2.5x`) controls.

### Liquid Glass, Bottom Side Buttons & Smooth Video Loop
- Redesigned **Bottom Side Buttons** as customizable Liquid Glass pills (`BottomSideButtonAction`) in Layout settings and updated `KeyboardMiniPreview` to match.
- Moved Liquid Glass refraction to borders (`Border Glass Stretch`), added key opacity control, removed unwanted theme tint from Liquid Glass, added omni-directional/vertical spacebar language swipe, and added dual-player smooth video looping (`CenterCroppedGifView`).

---

## Fixes & Performance

- **Performance & Memory**: Modularized large files (`AppStrings*`, `SettingsKeys`, `SettingsReader`, `ImeService*`, `SettingsAppearanceExtensions`), eliminated per-frame `Brush` and spark core-color allocations (`TapEffectBrushCache`, `FlakeBrushBucket`), precompiled settings search regexes, cleared idle `RenderEffect` and offscreen `CompositingStrategy` layers, and resolved Kotlin daemon OOM during builds.
- **AGSL, Shadows & Visual Polish**: Fixed AGSL tap shader premultiplied alpha on translucent backdrops, replaced `KeyboardMiniPreview` key shadows with outline-clipped `drawKeyShadowOutline`, scaled alt-char hint offsets by screen density, fixed `QuickSymbolOverlay` clearance and mini-preview corners/borders, and guarded snowfall overlays against `AnimationPreset.OFF`.
- **Voice, Video & Input Stability**: Fixed `whisper.cpp` JNI `suppress_nst` handling and dictation touch interactions, improved dual-`TextureView` video loop frame-seeking (`SEEK_CLOSEST` & `MEDIA_INFO_VIDEO_RENDERING_START`), and fixed `TopUtilityBar` char literal newline/alignment and `ClipboardPanel` search hint imports.

---

## What's New (v1.2)

### Floating Keyboard Mode
- Added **Floating Mode** (`FloatingKeyboardContainer`), allowing you to undock the keyboard, resize its width (`68%–94%`), and freely drag it anywhere on screen.
- Added a bottom drag handle bar with quick **Center** (`FilterCenterFocus`) and **Dock** (`OpenInFull`) controls, a bottom dock snap zone indicator, smooth enter/exit scale & fade animations, and dynamic elevation shadows.
- Added quick toggles for Floating Mode via the top utility bar (`TopBarButton.FLOATING`) and spacebar long-press (`SpacebarLongPressAction.FLOATING_MODE`).

### Interactive Introduction & Onboarding
- Added a 6-slide interactive **Introduction** (`IntroductionOverlay`) demonstrating swipe-to-delete on Backspace, `123` quick-symbol slide, spacebar language swipe & cursor scrub, top bar tap vs. hold, clipboard pin & swipe-to-delete, and floating keyboard docking.
- Synchronized every demo animation with real keyboard behavior and exact component styling (including `ClipboardPanel` frosted-red swipe-to-delete and `SpacebarKeyCap` cursor mode).
- Automatically follows the device's system language (EN / RU / UK) with English fallback.

### Settings Search
- Added instant full-text **Settings Search** (`SettingsSearch`) on the home settings screen with direct navigation to any setting or section.

### One-Handed Mode Improvements
- Added quick **Switch Side** (`SwapHoriz`) and **Expand** (`OpenInFull`) buttons directly on the one-handed side handle (`OneHandedSideHandle`).
- Added `TopBarButton.ONE_HANDED` and `SpacebarLongPressAction.ONE_HANDED` shortcuts so One-Handed Mode can be toggled without opening settings.

### Unified Liquid Glass Popups & Fast-Typing Preview
- Unified `KeyPreviewOverlay`, `AltCharsPopup`, and `QuickSymbolOverlay` with the same Liquid Glass surface (`16dp` corners, `glassSheenBrush`, `0.9dp` specular rim, and soft `2.5dp` shadow).
- Added seamless morphing (`morphedFromPreview`) from the key preview bubble into the alternate-characters popup with zero visual jump.
- Tuned `KeyPreviewOverlay` for fast typing (smooth nearby-key slide vs. instant distant snap, crisp linger and fade timings) and unified outline-based key shadows (`KeyShadowHelper`).

---

## Fixes

- **Floating Mode Bounds & Width Slider (`FloatingKeyboardContainer`)**: Fixed the minimum floating width floor (`240dp`) so the `68%–94%` width slider works across its full range, widened `X/Y` drag bounds, and preserved the saved floating position when docking.
- **Floating Insets & Touchable Region (`SereneInputMethodService`)**: Fixed `touchableRegion` and `scheduleInsetsRefresh()` updates when toggling floating mode, overlays, or changing settings so touches outside the floating card pass through reliably.
- **Concentric Floating Corners (`BottomRow`)**: Matched outer bottom corner radii in floating mode to the container geometry.
- **One-Handed & Floating Mutual Exclusion (`KeyboardUI`)**: Prevented One-Handed Mode and Floating Mode from conflicting when switching between them.
- **Key Preview & Alt-Chars Transition (`AltCharsPopup`, `KeyPreviewOverlay`)**: Eliminated the jump between key preview and alternate characters on long-press and fixed coroutine scope handling.
- **Input, Dictionary & UI Polish (`TextInputProcessor`, `KeyDetector`, `TouchBiasStore`, `BinaryDict`, `SettingsSearch`, `AppStrings`)**: Improved touch bias/input handling, fixed `IntroductionOverlay` pager offset fraction compatibility, and resolved localization/compilation edge cases.
