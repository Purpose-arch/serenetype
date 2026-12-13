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
