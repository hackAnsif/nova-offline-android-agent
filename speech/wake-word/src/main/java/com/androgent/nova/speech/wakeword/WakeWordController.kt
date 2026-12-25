package com.androgent.nova.speech.wakeword

/**
 * Optional wake-word interface.
 * Disabled by default to preserve battery and privacy; requires an explicit foreground service
 * and user consent with a visible microphone indicator before any continuous listening.
 */
data class WakeWordConfig(
    val enabled: Boolean = false,
    val keyword: String = "Hey Nova",
    val engine: String = "sherpa-onnx-kws (optional pack not bundled)"
)

class WakeWordController {
    var config: WakeWordConfig = WakeWordConfig()
        private set

    fun isAvailable(): Boolean = false

    fun updateConfig(newConfig: WakeWordConfig) {
        config = newConfig
    }
}
