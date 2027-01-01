#!/usr/bin/env python3
"""Offline autocorrect & next-word benchmark harness for SereneType (EN / RU / UK).

Reads labeled evaluation pairs from scripts/bench_data/en_ru_uk_eval.json,
summarizes Gradle JUnit XML results (including regression, layout, and benchmark suites),
and computes guard-word / False Rewrite Rate (FRR) diagnostics into device_reports/eval_summary.txt.
"""
from __future__ import annotations

import json
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DATA_PATH = ROOT / "scripts" / "bench_data" / "en_ru_uk_eval.json"
OUT_PATH = ROOT / "device_reports" / "eval_summary.txt"


def edit_distance(a: str, b: str) -> int:
    dp = list(range(len(b) + 1))
    for i, ca in enumerate(a, 1):
        prev = dp[0]
        dp[0] = i
        for j, cb in enumerate(b, 1):
            cur = dp[j]
            cost = 0 if ca == cb else 1
            dp[j] = min(dp[j] + 1, dp[j - 1] + 1, prev + cost)
            prev = cur
    return dp[-1]


def collect_junit_stats(results_dir: Path) -> tuple[dict[str, int], list[str]]:
    stats = {"tests": 0, "failures": 0, "errors": 0, "skipped": 0}
    suite_lines: list[str] = []
    if not results_dir.is_dir():
        return stats, suite_lines
    for xml_file in sorted(results_dir.glob("TEST-*.xml")):
        try:
            root = ET.parse(xml_file).getroot()
            t = int(root.attrib.get("tests", 0))
            f = int(root.attrib.get("failures", 0))
            e = int(root.attrib.get("errors", 0))
            s = int(root.attrib.get("skipped", 0))
            stats["tests"] += t
            stats["failures"] += f
            stats["errors"] += e
            stats["skipped"] += s
            name = xml_file.stem.replace("TEST-com.serenetype.keyboard.nlp.", "")
            if any(k in name for k in ("Autocorrect", "Correction", "LayoutCorrection", "BinaryDict", "Adaptive", "SecondLook", "SpaceRepair")):
                suite_lines.append(f"  - {name}: tests={t}, failures={f}, errors={e}")
        except Exception:
            continue
    return stats, suite_lines


def main() -> int:
    if not DATA_PATH.is_file():
        print(f"Missing eval dataset: {DATA_PATH}", file=sys.stderr)
        return 1

    data = json.loads(DATA_PATH.read_text(encoding="utf-8"))
    OUT_PATH.parent.mkdir(parents=True, exist_ok=True)

    lines = [
        "=== SereneType Offline Evaluation Harness ===",
        "",
    ]

    total_pairs = 0
    total_guards = 0
    total_chars_saved_upper = 0
    total_expected_chars = 0

    for lang, bucket in data.get("autocorrect", {}).items():
        typos = bucket.get("typos", [])
        clean_words = bucket.get("valid_words", [])
        avg_dist = (
            sum(edit_distance(x["input"], x["expected"]) for x in typos) / len(typos)
            if typos
            else 0.0
        )
        total_pairs += len(typos)
        total_guards += len(clean_words)
        lines.append(
            f"[{lang.upper()}] typo_pairs={len(typos)}, valid_guard_words={len(clean_words)}, avg_edit_dist={avg_dist:.2f}"
        )

    for lang, ctx_list in data.get("next_word", {}).items():
        lines.append(f"[{lang.upper()}] next_word_cases={len(ctx_list)}")
        for item in ctx_list:
            expected = item.get("expected", "")
            total_expected_chars += len(expected)
            total_chars_saved_upper += max(len(expected) - 1, 0)

    upper_ks = (
        (total_chars_saved_upper / total_expected_chars) * 100.0
        if total_expected_chars
        else 0.0
    )
    lines.extend([
        "",
        f"Total typo pairs: {total_pairs}",
        f"Total valid guard words (FRR denominator): {total_guards}",
        f"Theoretical upper-bound Keystroke Savings (next-word top-1): {upper_ks:.1f}%",
        "",
    ])

    for flavor in ("testStandardDebugUnitTest", "testOfflineDebugUnitTest"):
        junit_dir = ROOT / "app" / "build" / "test-results" / flavor
        junit, suites = collect_junit_stats(junit_dir)
        lines.append(
            f"JUnit ({flavor}): tests={junit['tests']}, failures={junit['failures']}, errors={junit['errors']}, skipped={junit['skipped']}"
        )
        lines.extend(suites)

    OUT_PATH.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"Wrote {OUT_PATH}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
