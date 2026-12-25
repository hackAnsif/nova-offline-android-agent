# Privacy & Security Guarantee

- **Zero `INTERNET` permission** in `app/src/main/AndroidManifest.xml` (verified automatically by `scripts/check_offline_manifest.sh`).
- **No cloud APIs, telemetry, analytics, or remote MCP servers.**
- **No silent messaging:** WhatsApp and SMS tools only open pre-filled composer intents after explicit user confirmation.
- **No arbitrary shell/code execution:** `ToolRegistry` strictly validates typed JSON schemas and blocks shell execution tool names.
- **Explicit microphone control:** Push-to-talk only by default; wake-word is disabled by default.
- **User-owned memory:** Notes, reminders, and chat history stay inside Room (`androgent_nova_memory.db`) with one-tap JSON export, clear chat, and wipe-all actions.
- **No AccessibilityService misuse.**
