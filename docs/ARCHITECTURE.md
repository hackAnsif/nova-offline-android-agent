# ANDROGENT (NOVA) Architecture

```text
User (Text / Voice / Home-Screen Widget)
        │
        ▼
┌─────────────────────────────────────────────┐
│        NovaAgentOrchestrator (12 stages)    │
│  1. InputInterpreter (EN / ML / Manglish)   │
│  2. IntentRecognizer & 3. NLU               │
│  4. ReasoningEngine  (On-Device llama.cpp)  │
│  5. TaskPlanner & 6. ToolSelectionEngine    │
│  7. PermissionManager (Confirmation Gate)   │
│  8. ActionExecutionEngine (Typed ToolCall)  │
│  9. ResultObserver & 10. ErrorRecovery      │
│ 11. LocalMemory (Room DB)                   │
│ 12. ResponseGenerator                       │
└─────────────────────────────────────────────┘
        │
        ├──► ToolRegistry (16 typed Android tools; NO shell execution)
        ├──► Android Integrations (Apps, WhatsApp/SMS drafts, Camera, Gallery, SAF, Alarm, Timer, Calendar, Torch, Settings)
        ├──► 3D Engine (Procedural Cube, Sphere, Cylinder, Tea Cup, Vase, Gear -> OBJ / GLB)
        ├──► Offline Speech (ASR push-to-talk, local TTS, optional wake-word)
        └──► Room Local Memory (Notes, Reminders, Conversations, JSON Export / Wipe)
```
