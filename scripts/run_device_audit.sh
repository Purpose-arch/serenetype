#!/usr/bin/env bash
set -euo pipefail

export PATH="/opt/homebrew/bin:/usr/local/bin:$PATH"
PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$PROJECT_DIR"

RUN_BUILD=0
RUN_WM_SWEEP=0
INSTALL_APK=0
for arg in "$@"; do
  case "$arg" in
    --build) RUN_BUILD=1 ;;
    --install) INSTALL_APK=1 ;;
    --wm-sweep) RUN_WM_SWEEP=1 ;;
    --all) RUN_BUILD=1; INSTALL_APK=1; RUN_WM_SWEEP=1 ;;
    --help|-h)
      echo "Usage: ./scripts/run_device_audit.sh [--build] [--install] [--wm-sweep] [--all]"
      echo "  --build     Find/use JDK 17 and run Gradle unit tests + debug APK build"
      echo "  --install   Install built APK onto the connected device"
      echo "  --wm-sweep  Test compact & sw600dp (foldable/tablet) screen profiles and restore"
      echo "  --all       Run all steps"
      exit 0
      ;;
  esac
done

TS="$(date +%Y%m%d_%H%M%S)"
OUT_DIR="$PROJECT_DIR/device_reports/$TS"
mkdir -p "$OUT_DIR"
SUMMARY="$OUT_DIR/SUMMARY.txt"

log() {
  echo "$@" | tee -a "$SUMMARY"
}

log "=================================================="
log "  SereneType Device Audit — $TS"
log "=================================================="
log "Report dir: $OUT_DIR"

# Locate JDK 17 (optional unless --build is passed)
JAVA_FOUND=""
for candidate in \
  "$(brew --prefix openjdk@17 2>/dev/null || true)/libexec/openjdk.jdk/Contents/Home" \
  "/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
  "$(/usr/libexec/java_home -v 17 2>/dev/null || true)"; do
  if [ -n "$candidate" ] && [ -x "$candidate/bin/java" ]; then
    JAVA_FOUND="$candidate"
    break
  fi
done
if [ -n "$JAVA_FOUND" ]; then
  export JAVA_HOME="$JAVA_FOUND"
  export PATH="$JAVA_HOME/bin:$PATH"
  log "[ok] JAVA_HOME=$JAVA_HOME"
else
  log "[warn] JDK 17 not found (skipping Gradle steps unless installed)"
fi

if [ "$RUN_BUILD" -eq 1 ] && [ -n "$JAVA_FOUND" ]; then
  GRADLE_FLAGS="--no-daemon"
  if [ ! -f "$PROJECT_DIR/app/src/main/cpp/CMakeLists.txt" ]; then
    GRADLE_FLAGS="-PenableNativeWhisper=false $GRADLE_FLAGS"
    log "[info] CMakeLists.txt missing — passing -PenableNativeWhisper=false to skip NDK download/build"
  fi
  log "[build] Running JVM unit tests + lint + onlineDebug APK..."
  ./gradlew testOnlineDebugUnitTest testFossDebugUnitTest testOfflineLiteDebugUnitTest testOfflineFullDebugUnitTest lintOnlineDebug assembleOnlineDebug $GRADLE_FLAGS \
    2>&1 | tee "$OUT_DIR/00_gradle_build.txt" || log "[warn] Gradle exited with non-zero status (see 00_gradle_build.txt)"
fi

# Locate ADB
if ! command -v adb >/dev/null 2>&1; then
  log "[error] adb not found in PATH"
  exit 1
fi
ADB_BIN="$(command -v adb)"
log "[ok] ADB=$ADB_BIN"

SERIAL="$("$ADB_BIN" devices | awk 'NR>1 && $2=="device" {print $1; exit}')"
if [ -z "${SERIAL:-}" ]; then
  log "[warn] No connected Android device found. Plug in phone with USB debugging enabled and re-run."
  log "[done] Partial report written to: $OUT_DIR"
  exit 0
fi

ADB=("$ADB_BIN" -s "$SERIAL")
log "[ok] Device serial: $SERIAL"

# Always restore display overrides on exit if modified
ORIG_SIZE=""
ORIG_DENSITY=""
restore_display() {
  if [ -n "$ORIG_SIZE" ] || [ -n "$ORIG_DENSITY" ]; then
    "${ADB[@]}" shell wm size reset >/dev/null 2>&1 || true
    "${ADB[@]}" shell wm density reset >/dev/null 2>&1 || true
  fi
}
trap restore_display EXIT

# 1. Device info
{
  echo "=== DEVICE PROPS ==="
  echo "model: $("${ADB[@]}" shell getprop ro.product.model | tr -d '\r')"
  echo "brand: $("${ADB[@]}" shell getprop ro.product.brand | tr -d '\r')"
  echo "device: $("${ADB[@]}" shell getprop ro.product.device | tr -d '\r')"
  echo "android: $("${ADB[@]}" shell getprop ro.build.version.release | tr -d '\r')"
  echo "sdk: $("${ADB[@]}" shell getprop ro.build.version.sdk | tr -d '\r')"
  echo "abi: $("${ADB[@]}" shell getprop ro.product.cpu.abi | tr -d '\r')"
  echo "=== DISPLAY ==="
  "${ADB[@]}" shell wm size
  "${ADB[@]}" shell wm density
  echo "=== BATTERY ==="
  "${ADB[@]}" shell dumpsys battery | head -n 25
  echo "=== POWER SAVE / THERMAL ==="
  "${ADB[@]}" shell cmd power get-adaptive-power-saver-enabled 2>/dev/null || true
  "${ADB[@]}" shell settings get global low_power 2>/dev/null || true
  "${ADB[@]}" shell dumpsys thermalservice 2>/dev/null | head -n 30 || true
  echo "=== MEMORY ==="
  "${ADB[@]}" shell cat /proc/meminfo | head -n 6
} > "$OUT_DIR/01_device_info.txt" 2>&1
log "[ok] Saved 01_device_info.txt"

# 2. Packages & IME status
{
  echo "=== SERENETYPE PACKAGES ==="
  "${ADB[@]}" shell pm list packages | grep -i serenetype || echo "(none installed)"
  echo "=== ENABLED IMES ==="
  "${ADB[@]}" shell ime list -s || true
  echo "=== DEFAULT IME ==="
  "${ADB[@]}" shell settings get secure default_input_method || true
} > "$OUT_DIR/02_packages.txt" 2>&1

PKG="$("${ADB[@]}" shell pm list packages | grep -oE 'com\.serenetype\.keyboard(\.[a-z]+)?' | head -n 1 || true)"
PKG="${PKG//$'\r'/}"
if [ -z "$PKG" ]; then
  PKG="com.serenetype.keyboard"
  log "[warn] No SereneType package detected yet; using $PKG for dumps"
else
  log "[ok] Active SereneType package: $PKG"
fi

if [ "$INSTALL_APK" -eq 1 ]; then
  APK_PATH="$(find "$PROJECT_DIR/app/build/outputs/apk" -name '*.apk' | head -n 1 || true)"
  if [ -n "$APK_PATH" ] && [ -f "$APK_PATH" ]; then
    log "[install] Installing $APK_PATH..."
    "${ADB[@]}" install -r "$APK_PATH" 2>&1 | tee "$OUT_DIR/02_install.txt"
  else
    log "[warn] No APK found to install"
  fi
fi

# Package version details
"${ADB[@]}" shell dumpsys package "$PKG" 2>/dev/null | grep -E 'versionName|versionCode|firstInstallTime|lastUpdateTime' >> "$OUT_DIR/02_packages.txt" || true

# 3. Accessibility / UIAutomator dump & parser
"${ADB[@]}" shell uiautomator dump /sdcard/serene_a11y.xml >/dev/null 2>&1 || true
"${ADB[@]}" pull /sdcard/serene_a11y.xml "$OUT_DIR/03_a11y_dump.xml" >/dev/null 2>&1 || true
"${ADB[@]}" shell rm -f /sdcard/serene_a11y.xml >/dev/null 2>&1 || true

if [ -f "$OUT_DIR/03_a11y_dump.xml" ]; then
  python3 - "$OUT_DIR/03_a11y_dump.xml" "$OUT_DIR/04_a11y_audit.txt" << 'PYEOF'
import sys, xml.etree.ElementTree as ET
xml_path, out_path = sys.argv[1], sys.argv[2]
tree = ET.parse(xml_path)
root = tree.getroot()
missing_cd = []
total_interactive = 0
lines = []
for node in root.iter("node"):
    clickable = node.attrib.get("clickable") == "true"
    focusable = node.attrib.get("focusable") == "true"
    text = node.attrib.get("text", "").strip()
    cd = node.attrib.get("content-desc", "").strip()
    cls = node.attrib.get("class", "").split(".")[-1]
    bounds = node.attrib.get("bounds", "")
    pkg = node.attrib.get("package", "")
    if clickable or focusable:
        total_interactive += 1
        label = text or cd
        if not label and "serenetype" in pkg:
            missing_cd.append(f"{cls} bounds={bounds} pkg={pkg}")
        if "serenetype" in pkg or len(lines) < 40:
            lines.append(f"[{cls}] text={text!r} cd={cd!r} click={clickable} focus={focusable} {bounds}")
with open(out_path, "w") as f:
    f.write(f"Total interactive nodes: {total_interactive}\n")
    f.write(f"SereneType nodes missing text & content-desc: {len(missing_cd)}\n\n")
    if missing_cd:
        f.write("=== MISSING LABELS ===\n")
        for item in missing_cd:
            f.write(f"  - {item}\n")
        f.write("\n")
    f.write("=== NODES ===\n")
    for l in lines:
        f.write(l + "\n")
PYEOF
  log "[ok] Saved 03_a11y_dump.xml and 04_a11y_audit.txt"
else
  log "[warn] Could not capture uiautomator dump (unlock screen first)"
fi

# 4. Idle profiling snapshot
"${ADB[@]}" shell dumpsys gfxinfo "$PKG" reset >/dev/null 2>&1 || true
sleep 2
"${ADB[@]}" shell dumpsys gfxinfo "$PKG" framestats > "$OUT_DIR/05_idle_gfxinfo.txt" 2>&1 || true
"${ADB[@]}" shell dumpsys meminfo "$PKG" > "$OUT_DIR/05_idle_meminfo.txt" 2>&1 || true
"${ADB[@]}" shell dumpsys cpuinfo | grep -iE "load|$PKG|input" > "$OUT_DIR/05_idle_cpuinfo.txt" 2>&1 || true
log "[ok] Saved idle gfxinfo/meminfo/cpuinfo"

# 5. Active typing/swipe burst profiling (safe center-lower taps)
W="$("${ADB[@]}" shell wm size | awk -F'[ x]' '/Physical size/ {print $(NF-1); exit}' | tr -d '\r')"
H="$("${ADB[@]}" shell wm size | awk -F'[ x]' '/Physical size/ {print $NF; exit}' | tr -d '\r')"
if [ -n "${W:-}" ] && [ -n "${H:-}" ]; then
  MID_X=$((W / 2))
  ROW_Y=$((H * 78 / 100))
  SPACE_Y=$((H * 90 / 100))
  "${ADB[@]}" shell dumpsys gfxinfo "$PKG" reset >/dev/null 2>&1 || true
  for i in 1 2 3 4 5; do
    "${ADB[@]}" shell input tap "$((MID_X - 180))" "$ROW_Y" >/dev/null 2>&1 || true
    "${ADB[@]}" shell input tap "$MID_X" "$ROW_Y" >/dev/null 2>&1 || true
    "${ADB[@]}" shell input tap "$((MID_X + 180))" "$ROW_Y" >/dev/null 2>&1 || true
    "${ADB[@]}" shell input swipe "$((MID_X - 160))" "$SPACE_Y" "$((MID_X + 160))" "$SPACE_Y" 180 >/dev/null 2>&1 || true
  done
  sleep 1
  "${ADB[@]}" shell dumpsys gfxinfo "$PKG" framestats > "$OUT_DIR/06_active_gfxinfo.txt" 2>&1 || true
  "${ADB[@]}" shell dumpsys meminfo "$PKG" > "$OUT_DIR/06_active_meminfo.txt" 2>&1 || true
  "${ADB[@]}" shell dumpsys cpuinfo | grep -iE "load|$PKG|input" > "$OUT_DIR/06_active_cpuinfo.txt" 2>&1 || true
  "${ADB[@]}" shell dumpsys batterystats --charged "$PKG" | head -n 80 > "$OUT_DIR/06_batterystats.txt" 2>&1 || true
  log "[ok] Saved active gfxinfo/meminfo/cpuinfo/batterystats"
fi

# 6. Screenshots & optional screen-size / DPI matrix
"${ADB[@]}" exec-out screencap -p > "$OUT_DIR/screen_default.png" 2>/dev/null || true
if [ "$RUN_WM_SWEEP" -eq 1 ]; then
  ORIG_SIZE=1
  ORIG_DENSITY=1
  {
    echo "=== DEFAULT ==="
    "${ADB[@]}" shell wm size
    "${ADB[@]}" shell wm density
  } > "$OUT_DIR/07_window_metrics.txt"

  # Compact phone
  "${ADB[@]}" shell wm size 720x1600
  "${ADB[@]}" shell wm density 320
  sleep 1
  "${ADB[@]}" exec-out screencap -p > "$OUT_DIR/screen_compact_720x1600.png" 2>/dev/null || true

  # Foldable / Tablet (sw600dp+ for split layout check)
  "${ADB[@]}" shell wm size 1600x2560
  "${ADB[@]}" shell wm density 320
  sleep 1
  "${ADB[@]}" exec-out screencap -p > "$OUT_DIR/screen_wide_sw600dp.png" 2>/dev/null || true

  restore_display
  ORIG_SIZE=""
  ORIG_DENSITY=""
  log "[ok] Saved screen sweep screenshots (display restored)"
fi

# 7. Logcat excerpt for SereneType / crashes
"${ADB[@]}" logcat -d -t 500 | grep -iE "serenetype|AndroidRuntime|FATAL|ANR|Whisper|ONNX" > "$OUT_DIR/08_logcat_serene.txt" 2>&1 || true
log "[ok] Saved 08_logcat_serene.txt"

# Compact key stats into SUMMARY.txt
{
  echo ""
  echo "=== QUICK STATS ==="
  grep -E "Janky frames:|95th percentile:|99th percentile:" "$OUT_DIR/06_active_gfxinfo.txt" 2>/dev/null || true
  grep -E "TOTAL PSS:|TOTAL:" "$OUT_DIR/06_active_meminfo.txt" 2>/dev/null | head -n 3 || true
  head -n 2 "$OUT_DIR/04_a11y_audit.txt" 2>/dev/null || true
  echo ""
  echo "Done. Share or ask me to read $OUT_DIR/SUMMARY.txt and the .txt dumps."
} >> "$SUMMARY"

echo "[done] Audit complete -> $OUT_DIR"
