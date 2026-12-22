# SereneType Plugins SDK

Modular packs for SereneType (language dictionaries, glide lexicons, and future utility extensions) are managed by `PluginManager` and verified by `PluginVerifier`.

## Architecture

- **`PluginCatalog.kt`**: static catalog of `PluginDescriptor` items (`id`, `version`, `type`, `downloadUrl`, `sha256`, `estimatedSizeBytes`, `languageCodes`, `bundledInOfflineLite`, `bundledInOfflineFull`).
- **`PluginManager.kt`**: manages installation/uninstallation under `deviceProtectedStorage/files/plugins/<pluginId>/`, downloads exclusively via `HttpDownloadClient` (HTTPS-only redirects, hop limit, atomic `.tmp` writes), and tracks reactive `StateFlow<Map<String, PluginState>>`.
- **`PluginVerifier.kt`**: computes and verifies SHA-256 digests and extracts `.zip` archives with strict Zip-Slip path traversal protection.

## Lifecycle

```text
NOT_INSTALLED ──installPlugin()──▶ DOWNLOADING ──▶ VERIFYING ──▶ INSTALLED
                                        │               │
                                        └───────┬───────┘
                                                ▼
                                              ERROR
```

- Bundled plugins (`BUNDLED`) are determined by `BuildConfig.BUILD_TIER` (`offline_full`, `offline_lite`, `foss`) and cannot be uninstalled.
- On successful install, `PluginManager` writes `.installed.json`:

```json
{
  "id": "glide_engine",
  "version": "1.0.0",
  "installedAt": 1734880000000
}
```

## Security Requirements

1. **HTTPS-only downloads**: `HttpDownloadClient` rejects HTTPS→HTTP redirect downgrades.
2. **SHA-256 verification**: `.zip` plugin archives are verified against `PluginDescriptor.sha256` before extraction.
3. **Zip-Slip defense**: `PluginVerifier.extractZipSafely()` resolves canonical paths and rejects any entry escaping `targetDir`.
4. **Offline builds**: `BuildConfig.IS_OFFLINE_BUILD` disables network installs completely.

## Minimal Custom Dictionary Pack Example

A language pack zip archive can contain frequency wordlists named `<lang>_ext.txt` (one word per line or `word<TAB>freq`):

```text
my-pack.zip
└── custom_ext.txt
```

Compute its checksum before registering it in `PluginCatalog`:

```bash
shasum -a 256 my-pack.zip
```
