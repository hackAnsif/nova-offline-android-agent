#!/usr/bin/env bash
set -euo pipefail

# Convert a merged Hugging Face checkpoint to GGUF and quantize for Android ARM64.
# Usage: ./ml/quantization/convert_and_quantize.sh <merged_hf_dir> <llama_cpp_dir> [Q4_K_M]

HF_DIR="${1:?Usage: $0 <merged_hf_dir> <llama_cpp_dir> [quant_type]}"
LLAMA_DIR="${2:?Usage: $0 <merged_hf_dir> <llama_cpp_dir> [quant_type]}"
QUANT="${3:-Q4_K_M}"
OUT_DIR="ml/export"
mkdir -p "$OUT_DIR"

FP16_GGUF="$OUT_DIR/androgent-model-f16.gguf"
QUANT_GGUF="$OUT_DIR/androgent-model-${QUANT}.gguf"

python3 "$LLAMA_DIR/convert_hf_to_gguf.py" "$HF_DIR" --outfile "$FP16_GGUF" --outtype f16
"$LLAMA_DIR/build/bin/llama-quantize" "$FP16_GGUF" "$QUANT_GGUF" "$QUANT"
sha256sum "$QUANT_GGUF" > "${QUANT_GGUF}.sha256"

echo "[ANDROGENT] Exported $QUANT_GGUF and SHA-256 checksum."
