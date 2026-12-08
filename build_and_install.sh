#!/usr/bin/env bash
set -euo pipefail

export PATH="/opt/homebrew/bin:/usr/local/bin:$PATH"
PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$PROJECT_DIR"

echo "=================================================="
echo "  SereneType - Build and Install APKs (macOS)"
echo "=================================================="

# Check Homebrew
if ! command -v brew >/dev/null 2>&1; then
  echo "[error] Homebrew not found. Install it first:"
  echo '/bin/bash -c "$(curl -fsSL https://raw.githubusercontent.com/Homebrew/install/HEAD/install.sh)"'
  exit 1
fi

# Setup JDK 17
BREW_JDK17="$(brew --prefix openjdk@17 2>/dev/null)/libexec/openjdk.jdk/Contents/Home"
if [ -d "$BREW_JDK17" ]; then
  export JAVA_HOME="$BREW_JDK17"
elif /usr/libexec/java_home -v 17 >/dev/null 2>&1; then
  export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
else
  echo "[setup] Installing OpenJDK 17..."
  brew install openjdk@17
  export JAVA_HOME="$(brew --prefix openjdk@17)/libexec/openjdk.jdk/Contents/Home"
fi
export PATH="$JAVA_HOME/bin:$PATH"
echo "[ok] JAVA_HOME: $JAVA_HOME"

# Setup ADB (platform-tools)
if ! command -v adb >/dev/null 2>&1; then
  echo "[setup] Installing ADB (platform-tools)..."
  brew install --cask android-platform-tools
fi

# Setup Android SDK
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"

if [ ! -d "$ANDROID_HOME/platforms/android-35" ] || [ ! -d "$ANDROID_HOME/build-tools/35.0.0" ]; then
  echo "[setup] Installing Android SDK (API 35)..."
  mkdir -p "$ANDROID_HOME"

  if ! command -v sdkmanager >/dev/null 2>&1; then
    brew install --cask android-commandlinetools
  fi

  SDKMANAGER_BIN="$(command -v sdkmanager || find /opt/homebrew /usr/local "$ANDROID_HOME" -name sdkmanager 2>/dev/null | head -n 1)"
  if [ -z "${SDKMANAGER_BIN:-}" ]; then
    echo "[error] sdkmanager not found."
    exit 1
  fi

  yes | "$SDKMANAGER_BIN" --sdk_root="$ANDROID_HOME" --licenses >/dev/null || true
  "$SDKMANAGER_BIN" --sdk_root="$ANDROID_HOME" "platform-tools" "platforms;android-35" "build-tools;35.0.0"
fi
echo "[ok] ANDROID_HOME: $ANDROID_HOME"

# One-time download and persistent caching of offline assets in $HOME/.cache/serenetype
CACHE_DIR="${XDG_CACHE_HOME:-$HOME/.cache}/serenetype/offline-assets"
OFFLINE_DICT_DIR="$PROJECT_DIR/app/src/offline/assets/dict"
OFFLINE_FONT_DIR="$PROJECT_DIR/app/src/offline/assets/fonts"
mkdir -p "$CACHE_DIR/dict" "$CACHE_DIR/fonts" "$OFFLINE_DICT_DIR" "$OFFLINE_FONT_DIR"

download_with_fallback() {
  local dest="$1"
  local min_bytes="$2"
  local trim_lines="$3"
  shift 3
  local subdir
  subdir="$(basename "$(dirname "$dest")")"
  local fname
  fname="$(basename "$dest")"
  local cached="$CACHE_DIR/$subdir/$fname"
  local tmp="${cached}.tmp"

  if [ -f "$dest" ] && [ "$(wc -c < "$dest")" -ge "$min_bytes" ]; then
    echo "[cache] Using project asset $fname"
    return 0
  fi
  if [ -f "$cached" ] && [ "$(wc -c < "$cached")" -ge "$min_bytes" ]; then
    echo "[cache] Copying $fname from $CACHE_DIR"
    cp "$cached" "$dest"
    return 0
  fi
  for url in "$@"; do
    echo "[fetch] Downloading $fname..."
    if curl -# -fSL --retry 3 --connect-timeout 15 "$url" -o "$tmp"; then
      if [ "$trim_lines" -gt 0 ]; then
        head -n "$trim_lines" "$tmp" > "${tmp}.trimmed" && mv "${tmp}.trimmed" "$tmp"
      fi
      if [ -f "$tmp" ] && [ "$(wc -c < "$tmp")" -ge "$min_bytes" ]; then
        mv "$tmp" "$cached"
        cp "$cached" "$dest"
        echo "[ok] Saved $fname to cache and project"
        return 0
      fi
    fi
    rm -f "$tmp" "${tmp}.trimmed"
  done
  echo "[error] Failed to download $fname. Check your internet connection."
  return 1
}

download_with_fallback "$OFFLINE_DICT_DIR/en_ext.txt" 50000 70000 \
  "https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/en/en_full.txt" \
  "https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/en/en_50k.txt"

download_with_fallback "$OFFLINE_DICT_DIR/ru_ext.txt" 50000 70000 \
  "https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/ru/ru_full.txt" \
  "https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/ru/ru_50k.txt"

download_with_fallback "$OFFLINE_DICT_DIR/uk_ext.txt" 50000 70000 \
  "https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/uk/uk_full.txt" \
  "https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/uk/uk_50k.txt"

download_with_fallback "$OFFLINE_FONT_DIR/AppleColorEmoji.ttf" 1000000 0 \
  "https://github.com/Keinta15/Magisk-iOS-Emoji/raw/main/system/fonts/NotoColorEmoji.ttf" \
  "https://github.com/dtingley11/KernelSU-iOS-Emoji/raw/main/system/fonts/NotoColorEmoji.ttf" \
  "https://github.com/samuelngs/apple-emoji-ttf/releases/latest/download/AppleColorEmoji-Linux.ttf"

# Initialize Gradle Wrapper if missing
GRADLE_CMD="./gradlew"
if [ ! -f "$PROJECT_DIR/gradle/wrapper/gradle-wrapper.jar" ]; then
  echo "[setup] Initializing Gradle Wrapper..."
  if ! command -v gradle >/dev/null 2>&1; then
    brew install gradle
  fi
  if ! gradle wrapper --gradle-version 8.11.1 --no-validate-url; then
    echo "[warn] Could not validate wrapper over network, falling back to system gradle..."
    GRADLE_CMD="gradle"
  fi
fi
[ -f "$PROJECT_DIR/gradlew" ] && chmod +x "$PROJECT_DIR/gradlew"

# Prepare offlineLite dict-only assets
mkdir -p "$PROJECT_DIR/app/src/offlineLite/assets/dict"
cp -f "$OFFLINE_DICT_DIR"/*.txt "$PROJECT_DIR/app/src/offlineLite/assets/dict/"

# Run unit tests and build all 3 release APKs
echo "[test] Running unit tests..."
"$GRADLE_CMD" testOnlineDebugUnitTest --no-daemon

echo "[build] Building SereneType APKs (online + offlineLite + offlineFull)..."
"$GRADLE_CMD" assembleOnlineRelease assembleOfflineLiteRelease assembleOfflineFullRelease --no-daemon

ONLINE_APK="$PROJECT_DIR/app/build/outputs/apk/online/release/app-online-release.apk"
OFFLINE_LITE_APK="$PROJECT_DIR/app/build/outputs/apk/offlineLite/release/app-offlineLite-release.apk"
OFFLINE_FULL_APK="$PROJECT_DIR/app/build/outputs/apk/offlineFull/release/app-offlineFull-release.apk"

if [ ! -f "$ONLINE_APK" ] || [ ! -f "$OFFLINE_LITE_APK" ] || [ ! -f "$OFFLINE_FULL_APK" ]; then
  echo "[error] Missing APK output ($ONLINE_APK / $OFFLINE_LITE_APK / $OFFLINE_FULL_APK)"
  exit 1
fi

# Copy APKs to dist/
DIST_DIR="$PROJECT_DIR/dist"
mkdir -p "$DIST_DIR"
cp "$ONLINE_APK" "$DIST_DIR/SereneType-online.apk"
cp "$OFFLINE_LITE_APK" "$DIST_DIR/SereneType-offline-lite.apk"
cp "$OFFLINE_FULL_APK" "$DIST_DIR/SereneType-offline-full.apk"

echo "[ok] APKs saved:"
echo "   - $DIST_DIR/SereneType-online.apk"
echo "   - $DIST_DIR/SereneType-offline-lite.apk"
echo "   - $DIST_DIR/SereneType-offline-full.apk"

# Install APKs via ADB if a device is connected
CONNECTED_DEVICES="$(adb devices | awk 'NR>1 && $2=="device" {print $1}')"
if [ -n "$CONNECTED_DEVICES" ]; then
  echo "[adb] Device found. Installing all 3 APKs (online + offlineLite + offlineFull)..."
  adb install -r "$DIST_DIR/SereneType-online.apk"
  adb install -r "$DIST_DIR/SereneType-offline-lite.apk"
  adb install -r "$DIST_DIR/SereneType-offline-full.apk"
  echo "[ok] All 3 variants installed. Enable your preferred one in System -> Languages & input."
else
  echo "[warn] No Android device connected via ADB (enable USB debugging and connect your phone)."
  echo "       Built APKs are located in: $DIST_DIR"
fi

# Open dist/ in Finder
open "$DIST_DIR"
echo "Done."
