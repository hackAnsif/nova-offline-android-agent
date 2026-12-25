# Contributing to ANDROGENT (NOVA)

1. Keep the offline-only privacy contract: **never** add `android.permission.INTERNET`, cloud SDKs, or telemetry.
2. Never commit large model weights (`*.gguf`, `*.safetensors`, `*.onnx`, `*.bin`) to Git.
3. Never report an untrained model as fine-tuned or fabricate benchmark metrics.
4. Run `gradle assembleDebug testDebugUnitTest`, `./scripts/check_offline_manifest.sh`, and `python3 ml/evaluation/evaluate_dataset.py` before opening a pull request.
