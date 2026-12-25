# ANDROGENT (NOVA) — Fully Offline Autonomous Android AI Agent

**ANDROGENT** (architecture codename: **NOVA — Neural Offline Virtual Assistant**) is an independent, open-source, **100% offline** Android AI agent built with Kotlin, Jetpack Compose, Room, C++/JNI (`llama.cpp` bridge), procedural 3D generation, home-screen widgets, and a QLoRA fine-tuning pipeline.

> **Zero Cloud Dependencies:** The released Android manifest intentionally omits `android.permission.INTERNET`. No Gemini/OpenAI/Claude APIs, no cloud LLM inference, no analytics, no telemetry, and no remote MCP servers.

## Key Features Implemented

- **Modular Android Architecture (17 Gradle Modules):** Clean separation across `ai-engine`, `android-integration`, `speech`, `integrations`, `3d-engine`, `local-memory`, and `app`.
- **12-Component Autonomous Agent (`NovaAgentOrchestrator`):** InputInterpreter → IntentRecognizer (English, Malayalam, Manglish) → TaskPlanner → ToolSelectionEngine → PermissionManager (confirmation gates for sensitive actions) → ActionExecutionEngine → ResultObserver → ErrorRecovery → LocalMemory → ResponseGenerator.
- **Strict Typed Tool Registry (`ToolRegistry`):** 16 registered local tools with JSON schema validation, structured `<tool_call>` parsing, and security guards blocking arbitrary shell execution.
- **Native On-Device Inference Bridge (`llama.cpp` JNI):** C++17 JNI wrapper (`nova_llama_jni.cpp` + `CMakeLists.txt`), `PerformanceProfile` (`LOW_MEMORY`, `BALANCED`, `HIGH_PERFORMANCE`), `DeviceCapabilityDetector`, and SHA-256 `LocalModelManager`.
- **Procedural 3D Engine (`3d-engine`):** Locally generates Cube, Sphere, Cylinder, Tea Cup (with handle), Vase, and Gear meshes and exports valid `.obj` and binary glTF 2.0 `.glb` files.
- **Offline Voice & Home-Screen Widgets:** Push-to-talk offline `SpeechRecognizer` (`EXTRA_PREFER_OFFLINE`), local `TextToSpeech` with Malayalam voice availability detection, plus **ANDROGENT Voice** and **ANDROGENT Quick Actions** home-screen widgets.
- **Local Memory & Privacy Dashboard:** Room database for conversations, notes, and reminders with one-tap JSON export, clear chat, and wipe-all memory controls.
- **Real ML Fine-Tuning Pipeline (`/ml`):** QLoRA fine-tuning script (`train_lora.py`), seed EN/ML/Manglish tool-calling dataset (`androgent_tool_calling_seed.jsonl`), dataset validator, and GGUF quantization script.

## Current Implementation Status (Honest Report)

| Component | Status |
|---|---|
| Android app shell + 10 Compose screens (Dark/Light themes) | Implemented |
| Offline-only manifest (zero `INTERNET` permission) | Implemented & verified by CI script |
| Typed `ToolRegistry` + 16 native Android tools | Implemented |
| 12-component `NovaAgentOrchestrator` + confirmation dialogs | Implemented & unit tested |
| Procedural 3D generator (OBJ & GLB export) | Implemented & unit tested |
| Room local memory (export/clear/wipe) | Implemented |
| Home-screen widgets (Voice + Quick Actions) | Implemented |
| C++ `llama.cpp` JNI bridge | Written (requires NDK + `LLAMA_CPP_DIR` to compile native `.so`) |
| Custom QLoRA fine-tuning pipeline | Scripts & seed dataset ready (**not yet trained on GPU**) |
| Bundled `.gguf` weights / `sherpa-onnx` packs | Excluded from Git by policy; see `scripts/download_model_instructions.sh` |

## Documentation

- [Model Research Report](docs/MODEL_RESEARCH.md)
- [Model Licenses & Sources](docs/MODEL_LICENSES.md)
- [Architecture Overview](docs/ARCHITECTURE.md)
- [Privacy & Security Guarantee](docs/PRIVACY.md)
- [Build Instructions](docs/BUILD_INSTRUCTIONS.md)
- [Roadmap](docs/ROADMAP.md)
- [Contributing Guide](CONTRIBUTING.md)

## Quick Build

```bash
gradle assembleDebug testDebugUnitTest
./scripts/check_offline_manifest.sh
python3 ml/evaluation/evaluate_dataset.py
```

Licensed under the [Apache License 2.0](LICENSE).
