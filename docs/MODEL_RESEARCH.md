# Model Research & Comparative Selection Report (December 2026)

## Selection Objective

Select open-weight language models balancing:
1. Reasoning and structured tool-calling accuracy.
2. Multilingual coverage (English, Malayalam `ml`, and Malayalam-English code-mixed "Manglish").
3. RAM footprint and Q4 GGUF file size for mid-range ARM64 Android devices (4–8 GB RAM).
4. Permissive redistribution license (Apache 2.0 preferred).
5. Proven LoRA/QLoRA fine-tuning and `llama.cpp` GGUF compatibility.

## Candidate Comparison

| Model | Params | License | Multilingual / Malayalam | Tool Calling | Est. Q4 Size | Min RAM | Runtime |
|---|---|---|---|---|---|---|---|
| **Qwen/Qwen3-1.7B** | 1.7B dense | **Apache 2.0** | 119 languages incl. Indic/Malayalam | Strong (native `<tool_call>` / dual think/non-think) | ~1.12 GB | 4 GB | `llama.cpp` (GGUF) |
| **Qwen/Qwen3-0.6B** | 0.6B dense | **Apache 2.0** | 119 languages | Good for compact routing | ~440 MB | 2.5 GB | `llama.cpp` (GGUF) |
| **google/gemma-4-E2B-it** | Effective 2B | **Apache 2.0** | Strong multilingual + multimodal (text/image/audio) | Strong native agentic tool calling | ~1.48 GB | 6 GB | LiteRT / `llama.cpp` |
| **google/gemma-4-E4B-it** | Effective 4B | **Apache 2.0** | Strong multilingual + multimodal | Very strong | ~2.6 GB | 8+ GB | LiteRT / `llama.cpp` |
| **HuggingFaceTB/SmolLM3-3B** | 3B dense | **Apache 2.0** | 6 native languages (weak Malayalam coverage) | Strong XML/JSON tool calling | ~1.9 GB | 6 GB | `llama.cpp` (GGUF) |
| **google/functiongemma-270m-it** | 270M | Gemma License (non-Apache) | English-focused | Specialized mobile function calling | ~220 MB | 1.5 GB | LiteRT / GGUF |

## Final Selection

- **Primary Model:** `Qwen/Qwen3-1.7B` (Q4_K_M GGUF, Apache 2.0) — best balance of ARM64 speed, memory footprint, Apache 2.0 licensing, mature Unsloth/PEFT QLoRA fine-tuning, and 119-language support.
- **Lightweight Fallback:** `Qwen/Qwen3-0.6B` (Q4_K_M GGUF, Apache 2.0) — for low-memory devices (≤4 GB RAM).
- **High-Performance / Multimodal Option:** `google/gemma-4-E2B-it` (Apache 2.0) — ideal for flagship devices wanting on-device image/audio understanding alongside text.
- **Offline Speech (ASR & TTS):** `k2-fsa/sherpa-onnx` (Apache 2.0) as the target pluggable offline speech runtime (Zipformer/Whisper/IndicConformer ONNX packs for English & Malayalam), with Android's offline `SpeechRecognizer` (`EXTRA_PREFER_OFFLINE=true`) and local `TextToSpeech` as built-in zero-download baselines.
