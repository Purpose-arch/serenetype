#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$PROJECT_DIR"

export PATH="/opt/homebrew/bin:/usr/local/bin:$PATH"

FLAVOR="offlineFull"
SKIP_BUILD=false
SIDE_BY_SIDE=false

for arg in "$@"; do
  case "$arg" in
    offlineFull|offlineLite|foss|online)
      FLAVOR="$arg"
      ;;
    --skip-build)
      SKIP_BUILD=true
      ;;
    --side-by-side)
      SIDE_BY_SIDE=true
      ;;
    -h|--help)
      cat <<'USAGE'
Использование:
  ./scripts/debug_space_autocorrect_crash.sh [offlineFull|offlineLite|foss|online] [--skip-build] [--side-by-side]

Опции:
  offlineFull|offlineLite|foss|online  Флейвор для debug-сборки (по умолчанию: offlineFull)
  --skip-build                         Не пересобирать APK, установить уже существующий debug APK
  --side-by-side                       Собрать с суффиксом .dbg (не затирает release-версию на телефоне)
USAGE
      exit 0
      ;;
    *)
      echo "[ERROR] Неизвестный аргумент: $arg"
      echo "        Запусти с --help для справки."
      exit 1
      ;;
  esac
done

case "$FLAVOR" in
  offlineFull)
    GRADLE_TASK="assembleOfflineFullDebug"
    APK_SUBDIR="offlineFull"
    APK_NAME="app-offlineFull-debug.apk"
    BASE_PKG="com.serenetype.keyboard"
    PKG_SUFFIX=".offlinefull"
    ;;
  offlineLite)
    GRADLE_TASK="assembleOfflineLiteDebug"
    APK_SUBDIR="offlineLite"
    APK_NAME="app-offlineLite-debug.apk"
    BASE_PKG="com.serenetype.keyboard"
    PKG_SUFFIX=".offlinelite"
    ;;
  foss)
    GRADLE_TASK="assembleFossDebug"
    APK_SUBDIR="foss"
    APK_NAME="app-foss-debug.apk"
    BASE_PKG="com.serenetype.keyboard"
    PKG_SUFFIX=""
    ;;
  online)
    GRADLE_TASK="assembleOnlineDebug"
    APK_SUBDIR="online"
    APK_NAME="app-online-debug.apk"
    BASE_PKG="com.serenetype.keyboard"
    PKG_SUFFIX=""
    ;;
esac

if [[ "$SIDE_BY_SIDE" == true ]]; then
  PKG="${BASE_PKG}.dbg${PKG_SUFFIX}"
else
  PKG="${BASE_PKG}${PKG_SUFFIX}"
fi

STAMP="$(date +%Y%m%d_%H%M%S)"
OUT_FILE="${PROJECT_DIR}/serenetype_space_crash_${STAMP}.txt"
LATEST_LINK="${PROJECT_DIR}/serenetype_space_crash_latest.txt"
LIVE_LOG="$(mktemp "${TMPDIR:-/tmp}/serenetype_live_log.XXXXXX")"
LIVE_PID=""

cleanup() {
  if [[ -n "$LIVE_PID" ]] && kill -0 "$LIVE_PID" 2>/dev/null; then
    kill "$LIVE_PID" 2>/dev/null || true
    wait "$LIVE_PID" 2>/dev/null || true
  fi
  rm -f "$LIVE_LOG"
}
trap cleanup EXIT

echo "============================================================"
echo "  SereneType — Debug Install & Space Autocorrect Crash Catch"
echo "============================================================"
echo "[INFO] Флейвор: $FLAVOR | Пакет: $PKG | Side-by-side: $SIDE_BY_SIDE"

# 1. JDK
if [[ -z "${JAVA_HOME:-}" ]] || [[ ! -x "${JAVA_HOME}/bin/java" ]]; then
  if [[ -d "/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home" ]]; then
    export JAVA_HOME="/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home"
  elif /usr/libexec/java_home -v 17 >/dev/null 2>&1; then
    export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
  elif [[ -d "/Applications/Android Studio.app/Contents/jbr/Contents/Home" ]]; then
    export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
  elif [[ -d "/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home" ]]; then
    export JAVA_HOME="/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home"
  fi
fi
if [[ -n "${JAVA_HOME:-}" ]] && [[ -x "${JAVA_HOME}/bin/java" ]]; then
  export PATH="${JAVA_HOME}/bin:$PATH"
  echo "[OK]   JAVA_HOME: $JAVA_HOME"
elif [[ "$SKIP_BUILD" == false ]]; then
  echo "[ERROR] JDK не найден. Установи openjdk@17: brew install openjdk@17"
  exit 1
fi

# 2. ADB
if ! command -v adb >/dev/null 2>&1; then
  echo "[ERROR] adb не найден в PATH. Установи Android Platform Tools."
  exit 1
fi

DEVICE="$(adb devices | awk 'NR>1 && $2=="device" {print $1; exit}')"
if [[ -z "$DEVICE" ]]; then
  echo "[ERROR] Подключённое Android-устройство не найдено. Проверь кабель и отладку по USB."
  exit 1
fi
echo "[OK]   Устройство: $DEVICE ($(adb -s "$DEVICE" shell getprop ro.product.model | tr -d '\r'))"

# 3. Build debug APK
APK_PATH="${PROJECT_DIR}/app/build/outputs/apk/${APK_SUBDIR}/debug/${APK_NAME}"
if [[ "$SKIP_BUILD" == false ]]; then
  echo "[BUILD] Собираю ${GRADLE_TASK}..."
  GRADLE_ARGS=("$GRADLE_TASK" "--no-daemon")
  if [[ "$SIDE_BY_SIDE" == true ]]; then
    GRADLE_ARGS+=("-PdevTestSuffix=.dbg" "-PdevTestTag=DBG")
  fi
  ./gradlew "${GRADLE_ARGS[@]}"
else
  echo "[SKIP] Пропускаю сборку (--skip-build)"
fi

if [[ ! -f "$APK_PATH" ]]; then
  echo "[ERROR] Debug APK не найден: $APK_PATH"
  exit 1
fi

# 4. Install debug APK
echo "[ADB]  Устанавливаю ${APK_NAME}..."
INSTALL_ERR=""
if ! INSTALL_ERR="$(adb -s "$DEVICE" install -r -t "$APK_PATH" 2>&1)"; then
  echo "$INSTALL_ERR"
  if echo "$INSTALL_ERR" | grep -q "INSTALL_FAILED_UPDATE_INCOMPATIBLE"; then
    echo ""
    echo "[HINT] На телефоне уже стоит release-версия с другой подписью."
    echo "       Перезапусти скрипт с флагом --side-by-side:"
    echo "       ./scripts/debug_space_autocorrect_crash.sh ${FLAVOR} --side-by-side"
  fi
  exit 1
fi
echo "[OK]   Установлено: $PKG"

# 5. Enable IME if possible
IME_ID="${PKG}/com.serenetype.keyboard.ime.SereneInputMethodService"
if adb -s "$DEVICE" shell ime enable "$IME_ID" >/dev/null 2>&1; then
  echo "[OK]   IME включён: $IME_ID"
fi
if adb -s "$DEVICE" shell ime set "$IME_ID" >/dev/null 2>&1; then
  echo "[OK]   IME выбран по умолчанию: $IME_ID"
else
  echo "[INFO] Выбери клавиатуру вручную в настройках Android: $IME_ID"
fi

# 6. Clear old logs and start live watcher
echo "[ADB]  Очищаю буфер logcat..."
adb -s "$DEVICE" logcat -c || true
adb -s "$DEVICE" logcat -b crash -c || true

LOG_FILTER='serenetype|AndroidRuntime|FATAL EXCEPTION|SIGABRT|SIGSEGV|JNI DETECTED|DEBUG|libc|onnxruntime|libonnxruntime|NeuralOnnx|NeuralModel|BinaryDict|AutoCorrect|Autocorrect|DictionaryEngine|TextInputProcessor|ComposingSession|SafeInputConnection|InputConnection|System\.err|ANR in'

adb -s "$DEVICE" logcat -v threadtime 2>&1 \
  | grep --line-buffered -iE "$LOG_FILTER" \
  | tee "$LIVE_LOG" &
LIVE_PID=$!

echo ""
echo "============================================================"
echo "  ЗАПИСЬ ИДЁТ В РЕАЛЬНОМ ВРЕМЕНИ"
echo "  1. Открой любое текстовое поле (например, заметки)."
echo "  2. Введи слово с опечаткой (например, «привт» или «teh»)."
echo "  3. Нажми ПРОБЕЛ, чтобы сработало автоисправление и произошёл краш."
echo "  4. Если не упало — попробуй ещё раз, затем нажми ENTER здесь."
echo "============================================================"
read -r _ || true

# Stop live watcher
if [[ -n "$LIVE_PID" ]] && kill -0 "$LIVE_PID" 2>/dev/null; then
  kill "$LIVE_PID" 2>/dev/null || true
  wait "$LIVE_PID" 2>/dev/null || true
  LIVE_PID=""
fi

# 7. Write full diagnostic report
{
  echo "============================================================"
  echo "SereneType Space Autocorrect Crash Report (DEBUG)"
  echo "Date:      $(date)"
  echo "Device:    ${DEVICE}"
  echo "Model:     $(adb -s "$DEVICE" shell getprop ro.product.model | tr -d '\r')"
  echo "Android:   $(adb -s "$DEVICE" shell getprop ro.build.version.release | tr -d '\r') (SDK $(adb -s "$DEVICE" shell getprop ro.build.version.sdk | tr -d '\r'))"
  echo "ABI:       $(adb -s "$DEVICE" shell getprop ro.product.cpu.abi | tr -d '\r')"
  echo "Flavor:    ${FLAVOR} (side-by-side=${SIDE_BY_SIDE})"
  echo "Package:   ${PKG}"
  VER_INFO="$(adb -s "$DEVICE" shell dumpsys package "$PKG" | grep -E "versionCode=|versionName=" | head -n 2 | tr -d '\r' | xargs || true)"
  echo "Version:   ${VER_INFO}"
  echo "============================================================"
  echo ""
  echo "### 1. CRASH BUFFER (logcat -b crash -d) ###"
  adb -s "$DEVICE" logcat -b crash -d -v threadtime 2>&1 || true
  echo ""
  echo "### 2. LIVE FILTERED LOGCAT ###"
  cat "$LIVE_LOG" || true
  echo ""
  echo "### 3. DROPBOX (latest data_app_crash / data_app_native_crash) ###"
  adb -s "$DEVICE" shell dumpsys dropbox --print data_app_crash data_app_native_crash 2>&1 \
    | tail -n 160 || true
  echo ""
  echo "### END OF REPORT ###"
} > "$OUT_FILE"

cp -f "$OUT_FILE" "$LATEST_LINK"

LINES="$(wc -l < "$OUT_FILE" | tr -d ' ')"
echo ""
echo "============================================================"
echo "[OK]   Отчёт сохранён (${LINES} строк):"
echo "       ${OUT_FILE}"
echo "       Копия: ${LATEST_LINK}"
echo "============================================================"
echo "[SUMMARY] Автоматическая выжимка ключевых ошибок:"
SUMMARY_MATCHES="$(grep -iE "FATAL EXCEPTION|Caused by:|Abort message:|JNI DETECTED|SIGABRT|SIGSEGV|NullPointerException|IndexOutOfBoundsException|IllegalStateException|IllegalArgumentException|ClassNotFoundException|NoSuchMethodError|UnsatisfiedLinkError|OutOfMemoryError" "$OUT_FILE" | head -n 25 || true)"
if [[ -n "$SUMMARY_MATCHES" ]]; then
  echo "$SUMMARY_MATCHES"
else
  echo "  (Явных краш-сигнатур не найдено — проверь полный файл отчёта.)"
fi
echo ""
