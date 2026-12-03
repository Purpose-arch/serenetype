# Changelog

## What's New

### Full App Localization (EN / RU / UK)
- Added dynamic app language switching in **Appearance**, mirroring registered typing languages (`AppLocaleManager`, `AppStrings`, and `values-uk/strings.xml`), defaulting to the system language with an English fallback.
- Translated all settings screens, editors, dialogs, and IME panels (`ClipboardPanel`, `EmojiPickerPanel`, `TopUtilityBar`, `KeyboardUI`) in consistent lowercase styling.

### Independent Top & Bottom Strips
- Added an optional **Top Strip** above the keyboard card with rounded outer top corners matching the card geometry and its own background (color, photo, GIF, or video).
- Split **Card Border**, **Bottom Strip**, and **Top Strip** into three separate expandable submenus with independent height controls (`topPaddingDp` and `bottomPaddingDp`).
- Added dual-`TextureView` optical cross-dissolve video looping (`SmoothLoopingVideoContainer`) with a **Smooth Video Loop** toggle.

### Liquid Glass Popups & Sticky Drag Animation
- Redesigned `AltCharsPopup`, `QuickSymbolOverlay`, and `KeyPreviewOverlay` in a unified Liquid Glass style (`16dp` corners, glass sheen, specular rim, and soft shadow).
- Added iOS-style sticky/stretchy Liquid Glass pill animation when holding letter keys and sliding across alternate characters, plus a smooth 2D sliding pill in the `123` quick-symbol popup.

### Typing & Autocorrect
- Added `GrammarContextScorer`, rejected-correction pair memory in `DictionaryEngine`, expanded dictionary coverage, and `AutocorrectRegressionTest`.

---

## Fixes

- **Spacebar Input (`TextInputProcessor`)**: Fixed missing spacebar handling and improved `shouldAutoCap()` across email, URL, numeric, and password fields.
- **Split Keyboard Cursor Mode (`SpacebarKeyCap`)**: Added clipping, `BoxWithConstraints` sizing, and adaptive cursor labels (`◀  cursor  ▶` / `◀ cursor ▶` / `◀  ▶`) so the indicator never overflows narrow split spacebars.
- **Concentric Emoji Panel Corners (`EmojiPickerPanel`, `BottomRow`, `KeyboardUI`)**: Matched `abc` and `backspace` button corner radii to the outer keyboard card corners (including one-handed mode).
- **Slider Scroll Interference (`GlassControls`)**: Updated `LiquidGlassSlider` to ignore vertical scroll gestures so swiping settings no longer triggers accidental slider changes.
- **Popup & Backdrop Performance (`AltCharsPopup`, `QuickSymbolOverlay`, `BottomBackdropView`)**: Cached gradient brushes outside `drawBehind` and memoized media file checks to eliminate per-frame allocations.
- **Build & Localization Stability**: Fixed `LocalAppStrings` scoping across all screens and aligned `ThemeMode` exhaustive `when` branches.
