# Changelog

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
