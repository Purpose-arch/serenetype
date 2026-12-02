# SereneType

Customizable Android keyboard written in Kotlin and Jetpack Compose (`en`, `ru`, `uk`, Android 8.0+).

## Variants

Two APKs are built with the same icon and app name, using different package IDs so both can be installed side by side:

- `SereneType-online.apk` (`com.serenetype.keyboard`) — smaller APK, optional download for extended dictionaries and Apple Color Emoji font.
- `SereneType-offline.apk` (`com.serenetype.keyboard.offline`) — `INTERNET` permission removed from the manifest; extended dictionaries and emoji font are bundled in the APK (larger file size, can only be toggled on/off).

## Features

- Multi-touch FIFO pointer queue (`PointerTrackerQueue`) and per-key touch bias adaptation
- Memory-mapped binary trie dictionary (`.sdict`) with n-grams and autocorrect undo on Backspace
- Canvas-rendered letter grid with `TextMeasurer`
- Customizable themes (`iOS Classic`, `iOS 26`, `Graphite`, `Material You`, `OLED`, custom palettes)
- Split keyboard mode for wide screens (`auto` / `always` / `off`), one-handed mode, auto-numpad, and hardware keyboard handling
- Clipboard history with pinning and sensitive one-time paste chip
- Emoji picker with `en`/`ru`/`uk` search
- Spacebar cursor control and language swipe, Backspace swipe-to-delete words
- Text expander snippets, custom symbol layouts, and JSON settings backup/restore
- English and Russian settings UI (`values/` and `values-ru/`)

## Building

```bash
chmod +x build_and_install.sh && ./build_and_install.sh
```

The script downloads extended wordlists and `AppleColorEmoji.ttf` into `~/.cache/serenetype/offline-assets/` on the first run (reused across builds), runs `testOnlineDebugUnitTest`, builds both release APKs into `dist/`, and installs them via ADB if a device is connected.

### Release Signing

By default, local release builds fall back to the debug keystore. For signed public releases, provide either a `keystore.properties` file in the project root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) or the `SERENETYPE_KEYSTORE_PATH`, `SERENETYPE_KEYSTORE_PASSWORD`, `SERENETYPE_KEY_ALIAS`, and `SERENETYPE_KEY_PASSWORD` environment variables. GitHub Actions CI also builds, tests, and publishes tagged `v*` releases with `SHA256SUMS.txt`.

## License

MIT
