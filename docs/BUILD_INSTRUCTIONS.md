# Build Instructions

## Standard Android Debug APK (No NDK Required)

```bash
gradle assembleDebug testDebugUnitTest
./scripts/check_offline_manifest.sh
```

## Full Native `llama.cpp` ARM64 Build

1. Install Android NDK & CMake 3.22.1 via Android SDK Manager.
2. Clone `llama.cpp` locally.
3. Build with:

```bash
gradle assembleDebug -Pnova.enableNative=true -DLLAMA_CPP_DIR=/path/to/llama.cpp
```

## ML Dataset Validation & QLoRA Fine-Tuning

```bash
python3 ml/evaluation/evaluate_dataset.py
python3 ml/finetuning/train_lora.py --dry-run
# On GPU machine:
python3 ml/finetuning/train_lora.py --base-model Qwen/Qwen3-1.7B
```
