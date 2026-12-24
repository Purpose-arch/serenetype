#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT_FILE="${PROJECT_DIR}/serenetype_adb_logs.txt"
MODE="live"
INSTALL_DEBUG=1
FLAVOR="${FLAVOR:-online}"

for arg in "$@"; do
  case "${arg}" in
    --dump)
      MODE="dump"
      INSTALL_DEBUG=0
      ;;
    --no-install)
      INSTALL_DEBUG=0
      ;;
    --help|-h)
      echo "Использование:"
      echo "  ./scripts/capture_adb_logs.sh              # собрать и установить debug (online), затем live-запись (стоп по Ctrl+C)"
      echo "  FLAVOR=offlineFull ./scripts/capture_adb_logs.sh  # выбрать другой flavor (online/foss/offlineLite/offlineFull)"
      echo "  ./scripts/capture_adb_logs.sh --no-install # не пересобирать/не устанавливать, сразу live-запись"
      echo "  ./scripts/capture_adb_logs.sh --dump       # снять только полезные логи из текущего буфера"
      exit 0
      ;;
    *)
      echo "[ERROR] Неизвестный флаг: ${arg}. Запусти с --help."
      exit 1
      ;;
  esac
done

if ! command -v adb >/dev/null 2>&1; then
  echo "[ERROR] adb не найден в PATH. Установи Android Platform Tools."
  exit 1
fi

DEVICE="$(adb devices | awk 'NR>1 && $2=="device" {print $1; exit}')"
if [[ -z "${DEVICE}" ]]; then
  echo "[ERROR] Подключённое Android-устройство не найдено. Проверь кабель и отладку по USB."
  exit 1
fi

echo "[INFO] Устройство: ${DEVICE}"

# Сначала собираем и устанавливаем свежую debug-сборку из папки проекта
if [[ "${INSTALL_DEBUG}" -eq 1 ]]; then
  if [[ -z "${JAVA_HOME:-}" && -d "/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home" ]]; then
    export JAVA_HOME="/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home"
  fi
  if [[ -z "${ANDROID_HOME:-}" && -d "/opt/homebrew/share/android-commandlinetools" ]]; then
    export ANDROID_HOME="/opt/homebrew/share/android-commandlinetools"
  fi
  FLAVOR_CAP="$(printf '%s' "${FLAVOR}" | awk '{print toupper(substr($0,1,1)) substr($0,2)}')"
  GRADLE_TASK=":app:assemble${FLAVOR_CAP}Debug"
  APK_PATH="${PROJECT_DIR}/app/build/outputs/apk/${FLAVOR}/debug/app-${FLAVOR}-debug.apk"
  INSTALLED_MAX_VC="$(adb -s "${DEVICE}" shell pm list packages | grep -i serenetype | sed 's/package://g' | tr -d '\r' | while IFS= read -r p; do
    [[ -z "${p}" ]] && continue
    adb -s "${DEVICE}" shell dumpsys package "${p}" | grep -oE 'versionCode=[0-9]+' | head -n 1 | cut -d= -f2 || true
  done | sort -nr | head -n 1 || true)"
  GRADLE_ARGS=("${GRADLE_TASK}")
  if [[ -n "${INSTALLED_MAX_VC}" && "${INSTALLED_MAX_VC}" =~ ^[0-9]+$ ]]; then
    NEXT_VC=$((INSTALLED_MAX_VC + 1))
    echo "[INFO] На устройстве найден versionCode=${INSTALLED_MAX_VC}, собираю с -PversionCodeOverride=${NEXT_VC}"
    GRADLE_ARGS+=("-PversionCodeOverride=${NEXT_VC}")
  fi
  echo "[INFO] Собираю debug-версию (${GRADLE_TASK}) из ${PROJECT_DIR}..."
  "${PROJECT_DIR}/gradlew" -p "${PROJECT_DIR}" "${GRADLE_ARGS[@]}"
  echo "[INFO] Устанавливаю ${APK_PATH} на ${DEVICE} (adb install -r)..."
  adb -s "${DEVICE}" install -r "${APK_PATH}"
  echo "[OK]   Debug-версия (${FLAVOR}Debug) установлена на ${DEVICE}."
  echo ""
fi

# Определяем установленные пакеты SereneType
PKGS="$(adb -s "${DEVICE}" shell pm list packages | grep -i serenetype | sed 's/package://g' | tr -d '\r' || true)"

# Полезные логи:
# 1) Любые краши, нативные падения, ANR, исключения и стектрейсы (включая continuation-строки AndroidRuntime / DEBUG / System.err)
# 2) Только W / E / F строки (warning, error, fatal), относящиеся к SereneType, IME, ONNX/Whisper или ошибкам верификации
# Исключаем шумные системные D/I/V строки (Oplus*, VRR, SceneScorer, DRS_LOG, SurfaceFlinger и т.п.)
CRASH_RE='FATAL EXCEPTION|AndroidRuntime|F DEBUG|F libc|DEBUG[[:space:]]+:|SIGABRT|SIGSEGV|SIGBUS|SIGILL|SIGFPE|JNI DETECTED ERROR|Abort message:|ANR in |System\.err|Caused by:|VerifyError|NoSuchMethodError|NoClassDefFoundError|ClassNotFoundException|UnsatisfiedLinkError|OutOfMemoryError'
APP_WEF_RE='[[:space:]][WEF][[:space:]].*(serenetype|SereneInputMethod|InputMethodService|InputMethodManager|InputConnection|BinaryDict|AutoCorrect|onnxruntime|whisper|llama|DataStore|KeyboardUI|KeyboardMainCardBody|KeyDetector)'
EXCLUDE_RE='OplusThermalStats|NumThreads_120|NumThreads_Def|QuickStartUtils_Oplus|OplusScrollToTop|OplusViewDebug|TransparentWindowDetector|InteractionJankMonitor|Access denied finding property'

FILTER_REGEX="(${CRASH_RE}|${APP_WEF_RE})"

write_header() {
  {
    echo "============================================================"
    echo "SereneType ADB Log Capture (${MODE}, flavor=${FLAVOR})"
    echo "Date:   $(date)"
    echo "Device: ${DEVICE}"
    echo "Model:  $(adb -s "${DEVICE}" shell getprop ro.product.model | tr -d '\r')"
    echo "Android:$(adb -s "${DEVICE}" shell getprop ro.build.version.release | tr -d '\r') (SDK $(adb -s "${DEVICE}" shell getprop ro.build.version.sdk | tr -d '\r'))"
    echo "Filter: crashes, exceptions, ANR, native aborts, and W/E/F for SereneType/IME"
    echo "Packages:"
    if [[ -n "${PKGS}" ]]; then
      while IFS= read -r pkg; do
        [[ -z "${pkg}" ]] && continue
        ver_info="$(adb -s "${DEVICE}" shell dumpsys package "${pkg}" | grep -E "versionCode=|versionName=" | head -n 2 | tr -d '\r' | xargs)"
        echo "  - ${pkg} (${ver_info})"
      done <<< "${PKGS}"
    else
      echo "  (none found)"
    fi
    echo "============================================================"
    echo ""
  } > "${OUT_FILE}"
}

filter_stream() {
  grep --line-buffered -iE "${FILTER_REGEX}" \
    | grep --line-buffered -viE "${EXCLUDE_RE}" \
    || true
}

finish_capture() {
  local lines
  lines="$(wc -l < "${OUT_FILE}" 2>/dev/null | tr -d ' ' || echo 0)"
  echo ""
  echo "### END OF LOGS ###" >> "${OUT_FILE}" 2>/dev/null || true
  echo "[OK]   Остановлено. Записано ${lines} строк в:"
  echo "       ${OUT_FILE}"
}

if [[ "${MODE}" == "dump" ]]; then
  echo "[INFO] Режим --dump: снимаю только полезные логи из текущего буфера..."
  write_header
  adb -s "${DEVICE}" logcat -b main,system,crash -d -v threadtime 2>&1 \
    | filter_stream \
    >> "${OUT_FILE}"
  echo "" >> "${OUT_FILE}"
  echo "### END OF LOGS ###" >> "${OUT_FILE}"
  LINES="$(wc -l < "${OUT_FILE}" | tr -d ' ')"
  echo "[OK]   Готово! Сохранено ${LINES} строк в:"
  echo "       ${OUT_FILE}"
else
  echo "[INFO] Очищаю старый буфер logcat..."
  adb -s "${DEVICE}" logcat -c || true
  write_header
  echo ""
  echo ">>> Потоковая запись запущена -> ${OUT_FILE}"
  echo ">>> Пишутся только краши, исключения, ANR и W/E/F логи SereneType/IME."
  echo ">>> Нажми Ctrl+C, когда закончишь воспроизводить баг."
  echo ""

  trap 'finish_capture; exit 0' INT TERM

  # -b main,system,crash + line-buffered tee: строки пишутся на диск мгновенно по мере прихода
  adb -s "${DEVICE}" logcat -b main,system,crash -v threadtime 2>&1 \
    | filter_stream \
    | tee -a "${OUT_FILE}"

  finish_capture
fi
