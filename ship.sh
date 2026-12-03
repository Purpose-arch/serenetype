#!/usr/bin/env bash
set -euo pipefail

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

git add -A
if git diff --cached --quiet; then
  if [[ "$MODE" == "release" ]]; then
    git commit --allow-empty -m "$FULL_MSG"
  else
    echo "Nothing to commit."
    exit 0
  fi
else
  git commit -m "$FULL_MSG"
fi

git push origin main
