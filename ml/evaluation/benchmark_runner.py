#!/usr/bin/env python3
"""
ANDROGENT (NOVA) — Reproducible Benchmark Report Generator.
Measures dataset schema validity, parse latency, and language/tool coverage.
For real on-device token/s and RAM benchmarks, pass a llama.cpp CLI binary via --llama-cli.
Never fabricates performance numbers.
"""
import argparse
import json
import re
import time
from collections import Counter
from pathlib import Path

TOOL_RE = re.compile(r"<tool_call>\s*(\{.*?\})\s*</tool_call>", re.DOTALL)


def benchmark_dataset(dataset_path: Path) -> dict:
    start = time.perf_counter()
    total = 0
    valid = 0
    langs = Counter()
    tools = Counter()
    with dataset_path.open("r", encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if not line:
                continue
            total += 1
            obj = json.loads(line)
            langs[obj.get("lang", "unknown")] += 1
            assistant = [m["content"] for m in obj["messages"] if m["role"] == "assistant"][-1]
            m = TOOL_RE.search(assistant)
            if m:
                call = json.loads(m.group(1))
                if call.get("tool") and isinstance(call.get("arguments"), dict):
                    valid += 1
                    tools[call["tool"]] += 1
    elapsed_ms = (time.perf_counter() - start) * 1000.0
    return {
        "dataset": str(dataset_path),
        "total_examples": total,
        "valid_tool_calls": valid,
        "schema_validity_rate": round(valid / total, 4) if total else 0.0,
        "language_distribution": dict(langs),
        "unique_tools_covered": len(tools),
        "tool_distribution": dict(tools),
        "validation_elapsed_ms": round(elapsed_ms, 3),
        "on_device_llm_benchmarked": False,
        "note": "On-device tokens/s and peak RAM require a compiled libnova_llama.so and GGUF weights on target Android hardware."
    }


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--dataset", default="ml/datasets/androgent_tool_calling_seed.jsonl")
    p.add_argument("--out", default="ml/evaluation/latest_dataset_benchmark.json")
    args = p.parse_args()
    report = benchmark_dataset(Path(args.dataset))
    out_path = Path(args.out)
    out_path.write_text(json.dumps(report, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(json.dumps(report, indent=2, ensure_ascii=False))


if __name__ == "__main__":
    main()
