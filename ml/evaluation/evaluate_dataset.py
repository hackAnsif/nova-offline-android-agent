#!/usr/bin/env python3
"""
Validates ANDROGENT tool-calling JSONL dataset structure, schema validity,
and language coverage (en, ml, ml-en).
"""
import json
import re
import sys
from collections import Counter
from pathlib import Path

TOOL_RE = re.compile(r"<tool_call>\s*(\{.*?\})\s*</tool_call>", re.DOTALL)


def validate(dataset_path: Path) -> int:
    lang_counts = Counter()
    tool_counts = Counter()
    errors = 0

    with dataset_path.open("r", encoding="utf-8") as f:
        for idx, line in enumerate(f, start=1):
            line = line.strip()
            if not line:
                continue
            try:
                obj = json.loads(line)
                lang_counts[obj.get("lang", "unknown")] += 1
                msgs = obj["messages"]
                assistant = [m["content"] for m in msgs if m["role"] == "assistant"][-1]
                m = TOOL_RE.search(assistant)
                if not m:
                    raise ValueError("Missing <tool_call> tag")
                call = json.loads(m.group(1))
                if not call.get("tool") or not isinstance(call.get("arguments"), dict):
                    raise ValueError("Invalid tool call schema")
                tool_counts[call["tool"]] += 1
            except Exception as e:
                print(f"[ERROR] line {idx}: {e}")
                errors += 1

    print(f"Dataset: {dataset_path}")
    print(f"Languages: {dict(lang_counts)}")
    print(f"Tools: {dict(tool_counts)}")
    print(f"Errors: {errors}")
    return 1 if errors else 0


if __name__ == "__main__":
    path = Path(sys.argv[1] if len(sys.argv) > 1 else "ml/datasets/androgent_tool_calling_seed.jsonl")
    sys.exit(validate(path))
