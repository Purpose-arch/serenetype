#!/usr/bin/env bash
set -euo pipefail

export PATH="/opt/homebrew/bin:/usr/local/bin:$PATH"
PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$PROJECT_DIR"

# Flags
SKIP_BUILD=0
SKIP_SERVERS=0
SKIP_DEVICE=0
INSTALL_APK=0
PLUGIN_PACKS="glide,lang_slavic,lang_west_eu"
LLM_MODEL=""

for arg in "$@"; do
  case "$arg" in
    --skip-build) SKIP_BUILD=1 ;;
    --skip-servers) SKIP_SERVERS=1 ;;
    --skip-device) SKIP_DEVICE=1 ;;
    --install-apk) INSTALL_APK=1 ;;
    --all-langs) PLUGIN_PACKS="glide,lang_slavic,lang_west_eu,lang_cjk,lang_mena_rtl,lang_indic" ;;
    --packs=*) PLUGIN_PACKS="${arg#*=}" ;;
    --llm-model=*) LLM_MODEL="${arg#*=}" ;;
    --help|-h)
      cat << 'EOF'
Usage: ./scripts/setup_and_check_serenetype.sh [options]

Options:
  --install-apk       Build & install onlineDebug APK onto connected phone
  --all-langs         Download all language packs (slavic, west_eu, cjk, mena_rtl, indic)
  --packs=LIST        Comma-separated packs (default: glide,lang_slavic,lang_west_eu)
  --llm-model=ID      Also download GGUF model (qwen3-0.6b-q4_k_m | qwen2.5-0.5b-q4_k_m | llama-3.2-1b-q4_k_m | qwen2.5-1.5b-q4_k_m)
  --skip-build        Skip Gradle tests, APK size check & compilation
  --skip-servers      Skip live HTTP checks of translation & AI servers
  --skip-device       Skip adb plugin installation & device health check
  -h, --help          Show this help
EOF
      exit 0
      ;;
  esac
done

RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; BLUE='\033[0;34m'; NC='\033[0m'
ok()   { echo -e "${GREEN}[OK]${NC}   $*"; }
warn() { echo -e "${YELLOW}[WARN]${NC} $*"; }
fail() { echo -e "${RED}[FAIL]${NC} $*"; }
info() { echo -e "${BLUE}[INFO]${NC} $*"; }

ERRORS=0
STAGING_DIR="$PROJECT_DIR/.cache/serenetype_plugins"
mkdir -p "$STAGING_DIR"

echo "============================================================"
echo "  SereneType — Setup, Plugin Installer & Live Server Check"
echo "  Date: $(date)"
echo "============================================================"

# ------------------------------------------------------------
# 1. Gradle build, unit tests & onlineRelease APK size check
# ------------------------------------------------------------
if [[ "$SKIP_BUILD" -eq 0 ]]; then
  echo ""
  info "=== Step 1: Gradle Tests, Compilation & APK Size Check ==="
  JAVA_FOUND=""
  for candidate in \
    "$(brew --prefix openjdk@17 2>/dev/null || true)/libexec/openjdk.jdk/Contents/Home" \
    "/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
    "$(/usr/libexec/java_home -v 17 2>/dev/null || true)"; do
    if [[ -n "$candidate" && -x "$candidate/bin/java" ]]; then
      JAVA_FOUND="$candidate"
      break
    fi
  done
  if [[ -n "$JAVA_FOUND" ]]; then
    export JAVA_HOME="$JAVA_FOUND"
    export PATH="$JAVA_HOME/bin:$PATH"
    ok "JAVA_HOME=$JAVA_HOME"
  else
    warn "JDK 17 not found; trying system java..."
  fi

  TASKS=(testFossDebugUnitTest verifyOnlineApkSize compileOnlineDebugKotlin compileOfflineLiteDebugKotlin compileOfflineFullDebugKotlin)
  if [[ "$INSTALL_APK" -eq 1 ]]; then
    TASKS+=(assembleOnlineDebug)
  fi

  if ./gradlew "${TASKS[@]}"; then
    ok "All Gradle checks passed (${TASKS[*]})"
  else
    fail "Gradle check failed!"
    ERRORS=$((ERRORS + 1))
  fi
fi

# ------------------------------------------------------------
# 2. Live Translation & AI Server Check (URLs parsed from app source)
# ------------------------------------------------------------
if [[ "$SKIP_SERVERS" -eq 0 ]]; then
  echo ""
  info "=== Step 2: Live Translation & AI Server Check ==="
  if python3 - "$PROJECT_DIR" << 'PYEOF'
import json, re, sys, urllib.request, urllib.error, urllib.parse
from pathlib import Path

root = Path(sys.argv[1])
src = root / "app/src/main/java/com/serenetype/keyboard"

def read_text(rel):
    return (src / rel).read_text(encoding="utf-8")

# Parse TranslationProviderId default URLs from TranslationEngine.kt
tr_kt = read_text("translate/TranslationEngine.kt")
providers = {}
for m in re.finditer(r'(\w+)\(\s*id\s*=\s*"([^"]+)",.*?defaultUrl\s*=\s*"([^"]+)"', tr_kt, re.S):
    providers[m.group(2)] = m.group(3).rstrip("/")

# Parse extra adapters from TranslationEnginesExtra.kt
extra_kt = read_text("translate/TranslationEnginesExtra.kt")
for m in re.finditer(r'class\s+(\w+)Engine.*?defaultInstance:\s*String\s*=\s*"([^"]+)"', extra_kt, re.S):
    providers[m.group(1).lower()] = m.group(2).rstrip("/")

# Parse AI providers from AiCompletionClient.kt
ai_kt = read_text("ai/AiCompletionClient.kt")
ai_providers = {}
for m in re.finditer(r'(\w+)\("([^"]+)",\s*"[^"]+",\s*"([^"]+)"', ai_kt):
    ai_providers[m.group(2)] = m.group(3).rstrip("/")

def http_req(url, method="GET", data=None, headers=None, timeout=12):
    hdrs = {"User-Agent": "SereneType-Android", "Accept": "application/json"}
    if headers:
        hdrs.update(headers)
    req = urllib.request.Request(url, data=data, headers=hdrs, method=method)
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            return resp.status, resp.read().decode("utf-8", errors="replace")
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", errors="replace")
    except Exception as e:
        return 0, str(e)

def extract_nested(obj, path):
    cur = obj
    for part in path.split("."):
        if isinstance(cur, dict):
            cur = cur.get(part)
        else:
            return ""
    return cur if isinstance(cur, str) else ""

tests = []
if "lingva" in providers:
    tests.append(("Lingva", providers["lingva"] + "/api/v1/en/ru/hello", "GET", None, "translation"))
if "mint" in providers:
    tests.append(("Wikimedia MinT", providers["mint"] + "/translate/en/ru", "POST", {"text": "hello"}, "translation"))
if "mozhi" in providers:
    tests.append(("Mozhi", providers["mozhi"] + "/api/translate?engine=google&from=en&to=ru&text=hello", "GET", None, "translated-text"))
if "mymemory" in providers:
    tests.append(("MyMemory", providers["mymemory"] + "/get?q=hello&langpair=en%7Cru", "GET", None, "responseData.translatedText"))
if "libre_translate" in providers:
    tests.append(("LibreTranslate", providers["libre_translate"] + "/translate", "POST", {"q": "hello", "source": "en", "target": "ru", "format": "text"}, "translatedText"))
if "simplytranslate" in providers:
    tests.append(("SimplyTranslate", providers["simplytranslate"] + "/api/translate/?engine=google&from=en&to=ru&text=hello", "GET", None, "translated_text"))
if "apertium" in providers:
    tests.append(("Apertium", providers["apertium"] + "/translate?langpair=eng%7Crus&q=hello", "GET", None, "responseData.translatedText"))

working = 0
for name, url, method, payload, key in tests:
    body_bytes = json.dumps(payload).encode("utf-8") if payload is not None else None
    hdrs = {"Content-Type": "application/json; charset=UTF-8"} if payload is not None else None
    code, body = http_req(url, method=method, data=body_bytes, headers=hdrs)
    val = ""
    if 200 <= code < 300:
        try:
            val = extract_nested(json.loads(body), key).strip()
        except Exception:
            val = ""
    if val:
        print(f"\033[0;32m[OK]\033[0m   Translator {name} (HTTP {code}): \"hello\" -> \"{val[:60]}\"")
        working += 1
    else:
        print(f"\033[1;33m[WARN]\033[0m Translator {name} unavailable (HTTP {code or 'ERR'})")

if working > 0:
    print(f"\033[0;32m[OK]\033[0m   Working public translation servers: {working}/{len(tests)} (auto-fallback active)")
else:
    print("\033[0;31m[FAIL]\033[0m 0 translation servers responded! Check internet connection / firewall.")
    sys.exit(1)

for pid, base in ai_providers.items():
    code, _ = http_req(base + "/models", timeout=8)
    if code == 0:
        if "localhost" in base or "127.0.0.1" in base:
            print(f"\033[0;34m[INFO]\033[0m AI endpoint {pid}: not running locally (optional)")
        else:
            print(f"\033[1;33m[WARN]\033[0m AI endpoint {pid}: unreachable")
    else:
        print(f"\033[0;32m[OK]\033[0m   AI endpoint {pid} reachable (HTTP {code})")
PYEOF
  then
    :
  else
    ERRORS=$((ERRORS + 1))
  fi
fi

# ------------------------------------------------------------
# 3. Download Plugins & Optional GGUF (URLs parsed from app source)
# ------------------------------------------------------------
echo ""
info "=== Step 3: Downloading Plugins to Staging Cache ==="
if python3 - "$PROJECT_DIR" "$STAGING_DIR" "$PLUGIN_PACKS" "$LLM_MODEL" << 'PYEOF'
import re, sys, urllib.request
from pathlib import Path

root = Path(sys.argv[1])
staging = Path(sys.argv[2])
requested = [p.strip() for p in sys.argv[3].split(",") if p.strip()]
llm_model_id = sys.argv[4].strip()

src = root / "app/src/main/java/com/serenetype/keyboard"
catalog_kt = (src / "plugins/PluginCatalog.kt").read_text(encoding="utf-8")
pm_kt = (src / "plugins/PluginManager.kt").read_text(encoding="utf-8")
llm_kt = (src / "plugins/LocalLlmPluginContract.kt").read_text(encoding="utf-8")

# Extract glide_engine URL from PluginCatalog.kt
glide_m = re.search(r'id\s*=\s*"glide_engine".*?downloadUrl\s*=\s*"([^"]+)"', catalog_kt, re.S)
glide_url = glide_m.group(1) if glide_m else ""

# Extract FrequencyWords URL template from PluginManager.kt
lang_url_m = re.search(r'val\s+langUrl\s*=\s*"([^"]+)"', pm_kt)
lang_url_tpl = lang_url_m.group(1) if lang_url_m else ""

# Extract language packs from PluginCatalog.kt
pack_langs = {}
for m in re.finditer(r'id\s*=\s*"(lang_[^"]+)".*?languageCodes\s*=\s*listOf\(([^)]*)\)', catalog_kt, re.S):
    codes = re.findall(r'"([a-z]+)"', m.group(2))
    if codes:
        pack_langs[m.group(1)] = codes

def download(url, dest):
    dest.parent.mkdir(parents=True, exist_ok=True)
    if dest.exists() and dest.stat().st_size > 100:
        return True
    tmp = dest.with_suffix(dest.suffix + ".tmp")
    try:
        req = urllib.request.Request(url, headers={"User-Agent": "SereneType-Android"})
        with urllib.request.urlopen(req, timeout=45) as resp, open(tmp, "wb") as f:
            while True:
                chunk = resp.read(65536)
                if not chunk:
                    break
                f.write(chunk)
        tmp.replace(dest)
        return dest.stat().st_size > 100
    except Exception:
        if tmp.exists():
            tmp.unlink()
        return False

failed = 0
for pack in requested:
    if pack == "glide":
        if not glide_url:
            print("\033[0;31m[FAIL]\033[0m glide_engine URL not found in PluginCatalog.kt")
            failed += 1
            continue
        dest = staging / "glide_engine" / "glide_lexicon.txt"
        if download(glide_url, dest):
            print(f"\033[0;32m[OK]\033[0m   glide_engine ready ({dest.stat().st_size // 1024} KB)")
        else:
            print("\033[0;31m[FAIL]\033[0m Failed to download glide_engine")
            failed += 1
    elif pack in pack_langs:
        langs = pack_langs[pack]
        ok_cnt = 0
        for lang in langs:
            remote = "zh_cn" if lang == "zh" else lang
            url = lang_url_tpl.replace("${remote}", remote).replace("$remote", remote)
            dest = staging / pack / f"{lang}_ext.txt"
            if url and download(url, dest):
                ok_cnt += 1
            else:
                print(f"\033[1;33m[WARN]\033[0m Skipped {lang} dictionary")
        if ok_cnt > 0:
            print(f"\033[0;32m[OK]\033[0m   {pack} ready ({ok_cnt}/{len(langs)} dictionaries)")
        else:
            print(f"\033[0;31m[FAIL]\033[0m {pack} failed (0 dictionaries downloaded)")
            failed += 1
    else:
        print(f"\033[1;33m[WARN]\033[0m Unknown pack: {pack}")

if llm_model_id:
    specs = {}
    for m in re.finditer(r'id\s*=\s*"([^"]+)".*?downloadUrl\s*=\s*"([^"]+)"', llm_kt, re.S):
        specs[m.group(1)] = m.group(2)
    url = specs.get(llm_model_id)
    if not url:
        print(f"\033[0;31m[FAIL]\033[0m Unknown --llm-model={llm_model_id}. Valid: {', '.join(specs.keys())}")
        failed += 1
    else:
        filename = url.split("/")[-1]
        dest = staging / "llm_models" / filename
        print(f"\033[0;34m[INFO]\033[0m Downloading {filename}...")
        if download(url, dest):
            print(f"\033[0;32m[OK]\033[0m   GGUF ready: {filename} ({dest.stat().st_size // (1024*1024)} MB)")
        else:
            print(f"\033[0;31m[FAIL]\033[0m Failed to download {filename}")
            failed += 1

sys.exit(1 if failed else 0)
PYEOF
then
  :
else
  ERRORS=$((ERRORS + 1))
fi

# ------------------------------------------------------------
# 4. Push Plugins & Verify App on Connected Android Device
# ------------------------------------------------------------
if [[ "$SKIP_DEVICE" -eq 0 ]]; then
  echo ""
  info "=== Step 4: Installing APK / Plugins on Android Device ==="
  if ! command -v adb >/dev/null 2>&1; then
    warn "adb not found in PATH — plugins downloaded to $STAGING_DIR"
  else
    SERIAL="$(adb devices | awk 'NR>1 && $2=="device" {print $1; exit}')"
    if [[ -z "${SERIAL:-}" ]]; then
      warn "No connected Android device found. Plug in phone (USB debugging ON) and re-run with --skip-build --skip-servers."
      info "Plugins are already cached at: $STAGING_DIR"
    else
      ok "Connected device: $SERIAL"
      ADB=(adb -s "$SERIAL")

      if [[ "$INSTALL_APK" -eq 1 ]]; then
        APK="$(find "$PROJECT_DIR/app/build/outputs/apk/online/debug" -name '*.apk' 2>/dev/null | head -n 1 || true)"
        if [[ -n "$APK" && -f "$APK" ]]; then
          info "Installing $APK..."
          INSTALL_OUT="$("${ADB[@]}" install -r -d "$APK" 2>&1 || true)"
          if echo "$INSTALL_OUT" | grep -q "Success"; then
            ok "APK installed"
          elif echo "$INSTALL_OUT" | grep -qE "INSTALL_FAILED_UPDATE_INCOMPATIBLE|INSTALL_FAILED_VERSION_DOWNGRADE"; then
            warn "Could not overwrite existing APK (different signature or newer CI versionCode installed on phone)."
            info "Keep your CI build and install plugins in Settings -> Plugins, OR uninstall the phone app first and re-run with --install-apk."
            echo "$INSTALL_OUT" | tail -n 2
          else
            fail "APK install failed:"
            echo "$INSTALL_OUT"
            ERRORS=$((ERRORS + 1))
          fi
        else
          warn "onlineDebug APK not found; skipping install"
        fi
      fi

      PKG="$("${ADB[@]}" shell pm list packages | grep -oE 'com\.serenetype\.keyboard(\.[a-z]+)?' | head -n 1 | tr -d '\r' || true)"
      if [[ -z "$PKG" ]]; then
        warn "SereneType package not installed on device yet (run with --install-apk)"
      else
        ok "Detected package: $PKG"
        if "${ADB[@]}" shell run-as "$PKG" true 2>/dev/null; then
          DE_BASE="/data/user_de/0/$PKG/files"
          TMP_REMOTE="/data/local/tmp/serene_plugins_$$"
          "${ADB[@]}" shell "rm -rf '$TMP_REMOTE' && mkdir -p '$TMP_REMOTE'"
          NOW_MS="$(python3 -c 'import time; print(int(time.time()*1000))')"

          for dir in "$STAGING_DIR"/*; do
            [[ -d "$dir" ]] || continue
            pname="$(basename "$dir")"
            [[ "$pname" == "llm_models" ]] && continue
            "${ADB[@]}" push "$dir" "$TMP_REMOTE/$pname" >/dev/null
            marker="{\"id\":\"$pname\",\"version\":1,\"installedAt\":$NOW_MS}"
            "${ADB[@]}" shell "run-as '$PKG' sh -c \"mkdir -p '$DE_BASE/plugins/$pname' '$DE_BASE/dicts' && cp -r '$TMP_REMOTE/$pname/.' '$DE_BASE/plugins/$pname/' && printf '%s' '$marker' > '$DE_BASE/plugins/$pname/.installed.json'\""
            if [[ "$pname" == lang_* ]]; then
              "${ADB[@]}" shell "run-as '$PKG' sh -c \"cp '$TMP_REMOTE/$pname/'*_ext.txt '$DE_BASE/dicts/' 2>/dev/null || true\""
            fi
            ok "Installed plugin into app device-protected storage: $pname"
          done

          if [[ -d "$STAGING_DIR/llm_models" ]]; then
            for gguf in "$STAGING_DIR/llm_models"/*.gguf; do
              [[ -f "$gguf" ]] || continue
              gname="$(basename "$gguf")"
              "${ADB[@]}" push "$gguf" "$TMP_REMOTE/$gname" >/dev/null
              "${ADB[@]}" shell "run-as '$PKG' sh -c \"mkdir -p '$DE_BASE/plugins/serenetype-offline-ai-llamacpp/models' && cp '$TMP_REMOTE/$gname' '$DE_BASE/plugins/serenetype-offline-ai-llamacpp/models/$gname'\""
              ok "Copied GGUF model to plugin directory: $gname"
            done
          fi

          "${ADB[@]}" shell "rm -rf '$TMP_REMOTE'"
          "${ADB[@]}" shell am force-stop "$PKG" >/dev/null 2>&1 || true
          ok "Restarted $PKG to reload plugins immediately"
        else
          warn "Installed $PKG is a release build (run-as disabled by Android security)."
          info "Install debug build with --install-apk for direct USB plugin push, OR download plugins inside Settings → Plugins."
        fi

        if "${ADB[@]}" shell ime list -s | grep -q "$PKG"; then
          ok "SereneType IME is enabled in Android settings"
        else
          warn "SereneType IME is not enabled yet (Settings → System → Keyboard → On-screen keyboard)"
        fi

        CRASHES="$("${ADB[@]}" logcat -d -t 300 2>/dev/null | grep -iE "FATAL EXCEPTION|ANR in $PKG" | head -n 5 || true)"
        if [[ -z "$CRASHES" ]]; then
          ok "No recent FATAL/ANR entries for $PKG in logcat"
        else
          fail "Detected crash/ANR in logcat:"
          echo "$CRASHES"
          ERRORS=$((ERRORS + 1))
        fi
      fi
    fi
  fi
fi

echo ""
echo "============================================================"
if [[ "$ERRORS" -eq 0 ]]; then
  ok "DONE — 0 errors! Everything checked & ready."
else
  fail "DONE with $ERRORS error(s) — check output above."
  exit 1
fi
