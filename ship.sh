#!/usr/bin/env bash
set -euo pipefail

# Usage:
#   ./ship.sh none "docs: update README"        # Push with [skip ci]
#   ./ship.sh beta "fix: autocorrect edge case"  # Run checks & publish beta pre-release
#   ./ship.sh release "release: v1.4"            # Run checks & publish stable release

MODE="${1:-}"
MSG="${2:-}"

if [[ -z "$MODE" || -z "$MSG" ]]; then
  echo "Usage: ./ship.sh <none|beta|release> \"commit message\""
  exit 1
fi

case "$MODE" in
  none)
    FULL_MSG="$MSG [skip ci]"
    ;;
  beta)
    FULL_MSG="$MSG"
    ;;
  release)
    FULL_MSG="$MSG [release]"
    ;;
  *)
    echo "Unknown mode: '$MODE'. Use: none | beta | release"
    exit 1
    ;;
esac

if [[ ! -f "app/build.gradle.kts" ]]; then
  echo "Error: run ./ship.sh from the SereneType repository root."
  exit 1
fi

# 1. Enforce 800-line Kotlin modularity limit (beta/release)
if [[ "$MODE" != "none" ]]; then
  BAD=$(find app/src/main/java app/src/offline/java -name '*.kt' -exec wc -l {} + 2>/dev/null | awk '$1 >= 800 && $2 != "total" {print}')
  if [[ -n "$BAD" ]]; then
    echo "Error: Kotlin files >= 800 lines found:"
    echo "$BAD"
    exit 1
  fi
fi

# 2. Block tracked secrets or build artifacts
TRACKED_SECRETS=$(git ls-files '*.jks' '*.keystore' 'keystore.properties' '*.b64')
if [[ -n "$TRACKED_SECRETS" ]]; then
  echo "Error: secret/keystore files are tracked in git:"
  echo "$TRACKED_SECRETS"
  exit 1
fi

TRACKED_CACHE=$(git ls-files 'app/.cxx' 'app/.cxx/*' '.cxx' '.cxx/*' 'dist/*' '*.apk')
if [[ -n "$TRACKED_CACHE" ]]; then
  echo "Error: build cache or APK artifacts are tracked in git:"
  echo "$TRACKED_CACHE"
  exit 1
fi

# 3. Run unit tests before beta/release pushes
if [[ "$MODE" != "none" ]]; then
  if [[ -z "${JAVA_HOME:-}" && -d "/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home" ]]; then
    export JAVA_HOME="/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home"
  fi
  echo "Running unit tests (standard + offline)..."
  ./gradlew :app:testStandardDebugUnitTest :app:testOfflineDebugUnitTest --no-daemon
fi

# 4. Stage tracked modifications & non-ignored new files with pre-commit summary
git add -A
STAGED_BAD=$(git diff --cached --name-only | grep -E '(^app/\.cxx/|^\.cxx/|\.jks$|\.keystore$|^keystore\.properties$|\.b64$|\.apk$|^dist/)' || true)
if [[ -n "$STAGED_BAD" ]]; then
  echo "Error: refusing to commit forbidden files:"
  echo "$STAGED_BAD"
  exit 1
fi

if git diff --cached --quiet; then
  if [[ "$MODE" == "release" ]]; then
    git commit --allow-empty -m "$FULL_MSG"
  else
    echo "Nothing to commit."
    exit 0
  fi
else
  echo "Committing:"
  git diff --cached --stat
  git commit -m "$FULL_MSG"
fi

BRANCH=$(git rev-parse --abbrev-ref HEAD)
git push origin "$BRANCH"
echo ""
echo "Pushed (${MODE}) to origin/${BRANCH}."
