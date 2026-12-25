#!/usr/bin/env bash
set -euo pipefail

cat <<'EOF'
ANDROGENT (NOVA) — Local Model Setup Instructions
=================================================
Large model weights are never committed to Git.
Recommended Apache 2.0 GGUF models (push to app files/models/ via adb):

1. Primary (4 GB+ RAM): Qwen/Qwen3-1.7B (Q4_K_M GGUF, ~1.12 GB)
2. Lightweight Fallback (2.5 GB+ RAM): Qwen/Qwen3-0.6B (Q4_K_M GGUF, ~440 MB)
3. High-Performance / Multimodal (6 GB+ RAM): google/gemma-4-E2B-it (Apache 2.0)

Example ADB push:
  adb push Qwen3-1.7B-Q4_K_M.gguf /sdcard/Android/data/com.androgent.nova/files/models/
EOF
