package com.androgent.nova.inference

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
enum class PerformanceProfile(
    val displayName: String,
    val contextTokens: Int,
    val threads: Int,
    val maxOutputTokens: Int,
    val temperature: Float,
    val minRecommendedRamMb: Long
) {
    LOW_MEMORY(
        displayName = "Low Memory Mode",
        contextTokens = 1024,
        threads = 2,
        maxOutputTokens = 256,
        temperature = 0.2f,
        minRecommendedRamMb = 3072
    ),
    BALANCED(
        displayName = "Balanced Mode",
        contextTokens = 2048,
        threads = 4,
        maxOutputTokens = 512,
        temperature = 0.3f,
        minRecommendedRamMb = 6144
    ),
    HIGH_PERFORMANCE(
        displayName = "High Performance Mode",
        contextTokens = 4096,
        threads = 6,
        maxOutputTokens = 1024,
        temperature = 0.35f,
        minRecommendedRamMb = 8192
    )
}

@Serializable
data class BenchmarkMetrics(
    val modelLoadTimeMs: Long = 0L,
    val firstTokenLatencyMs: Long = 0L,
    val totalGenerationMs: Long = 0L,
    val estimatedTokens: Int = 0,
    val tokensPerSecond: Float = 0f,
    val peakRamMb: Long = 0L
)

data class InferenceResult(
    val text: String,
    val success: Boolean,
    val engineStatus: EngineStatus,
    val metrics: BenchmarkMetrics = BenchmarkMetrics(),
    val error: String? = null
)

@Serializable
enum class EngineStatus {
    UNLOADED,
    LOADING,
    READY,
    GENERATING,
    NATIVE_BACKEND_NOT_COMPILED,
    MODEL_FILE_MISSING,
    ERROR
}

interface OnDeviceInferenceEngine {
    val status: StateFlow<EngineStatus>
    val activeModelPath: StateFlow<String?>
    val activeProfile: StateFlow<PerformanceProfile>
    val lastMetrics: StateFlow<BenchmarkMetrics>

    suspend fun loadModel(modelPath: String, profile: PerformanceProfile): Boolean
    suspend fun unloadModel()
    suspend fun generate(prompt: String, maxTokens: Int? = null, temperature: Float? = null): InferenceResult
    fun isNativeBackendAvailable(): Boolean
}

object LlamaCppNative {
    val isLibraryLoaded: Boolean = runCatching {
        System.loadLibrary("nova_llama")
        true
    }.getOrDefault(false)

    external fun nativeIsBackendCompiled(): Boolean
    external fun nativeLoadModel(modelPath: String, nCtx: Int, nThreads: Int): Boolean
    external fun nativeUnloadModel()
    external fun nativeGenerate(prompt: String, maxTokens: Int, temperature: Float): String
}

/**
 * Production JNI wrapper for llama.cpp GGUF execution.
 * Never fabricates LLM responses when the native library or model weights are missing.
 */
class LlamaCppEngine : OnDeviceInferenceEngine {
    private val _status = MutableStateFlow(EngineStatus.UNLOADED)
    override val status: StateFlow<EngineStatus> = _status.asStateFlow()

    private val _activeModelPath = MutableStateFlow<String?>(null)
    override val activeModelPath: StateFlow<String?> = _activeModelPath.asStateFlow()

    private val _activeProfile = MutableStateFlow(PerformanceProfile.BALANCED)
    override val activeProfile: StateFlow<PerformanceProfile> = _activeProfile.asStateFlow()

    private val _lastMetrics = MutableStateFlow(BenchmarkMetrics())
    override val lastMetrics: StateFlow<BenchmarkMetrics> = _lastMetrics.asStateFlow()

    override fun isNativeBackendAvailable(): Boolean =
        LlamaCppNative.isLibraryLoaded && runCatching {
            LlamaCppNative.nativeIsBackendCompiled()
        }.getOrDefault(false)

    override suspend fun loadModel(modelPath: String, profile: PerformanceProfile): Boolean =
        withContext(Dispatchers.IO) {
            _activeProfile.value = profile
            _status.value = EngineStatus.LOADING
            val file = java.io.File(modelPath)
            if (!file.exists() || !file.canRead()) {
                _status.value = EngineStatus.MODEL_FILE_MISSING
                _activeModelPath.value = null
                return@withContext false
            }
            if (!isNativeBackendAvailable()) {
                _status.value = EngineStatus.NATIVE_BACKEND_NOT_COMPILED
                _activeModelPath.value = modelPath
                return@withContext false
            }
            val start = System.currentTimeMillis()
            val ok = runCatching {
                LlamaCppNative.nativeLoadModel(modelPath, profile.contextTokens, profile.threads)
            }.getOrDefault(false)
            val elapsed = System.currentTimeMillis() - start
            _lastMetrics.value = _lastMetrics.value.copy(modelLoadTimeMs = elapsed)
            if (ok) {
                _activeModelPath.value = modelPath
                _status.value = EngineStatus.READY
            } else {
                _status.value = EngineStatus.ERROR
            }
            ok
        }

    override suspend fun unloadModel() = withContext(Dispatchers.IO) {
        if (isNativeBackendAvailable()) {
            runCatching { LlamaCppNative.nativeUnloadModel() }
        }
        _activeModelPath.value = null
        _status.value = EngineStatus.UNLOADED
    }

    override suspend fun generate(
        prompt: String,
        maxTokens: Int?,
        temperature: Float?
    ): InferenceResult = withContext(Dispatchers.IO) {
        val profile = _activeProfile.value
        val limit = maxTokens ?: profile.maxOutputTokens
        val temp = temperature ?: profile.temperature

        if (!isNativeBackendAvailable()) {
            return@withContext InferenceResult(
                text = "",
                success = false,
                engineStatus = EngineStatus.NATIVE_BACKEND_NOT_COMPILED,
                error = "Native llama.cpp backend is not compiled in this APK. Build with -Pnova.enableNative=true -DLLAMA_CPP_DIR=<path>."
            )
        }
        if (_status.value != EngineStatus.READY) {
            return@withContext InferenceResult(
                text = "",
                success = false,
                engineStatus = _status.value,
                error = "No GGUF model loaded. Import a verified model in Model Manager."
            )
        }

        _status.value = EngineStatus.GENERATING
        val start = System.currentTimeMillis()
        val raw = runCatching {
            LlamaCppNative.nativeGenerate(prompt, limit, temp)
        }.getOrElse { ex ->
            _status.value = EngineStatus.ERROR
            return@withContext InferenceResult("", false, EngineStatus.ERROR, error = ex.message)
        }
        val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        _status.value = EngineStatus.READY

        if (raw.startsWith("ERROR:")) {
            return@withContext InferenceResult("", false, EngineStatus.ERROR, error = raw)
        }

        val approxTokens = (raw.length / 4).coerceAtLeast(1)
        val tps = (approxTokens * 1000f) / elapsed
        val runtime = Runtime.getRuntime()
        val usedRamMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)
        val metrics = _lastMetrics.value.copy(
            totalGenerationMs = elapsed,
            firstTokenLatencyMs = elapsed / approxTokens,
            estimatedTokens = approxTokens,
            tokensPerSecond = tps,
            peakRamMb = usedRamMb
        )
        _lastMetrics.value = metrics
        InferenceResult(text = raw, success = true, engineStatus = EngineStatus.READY, metrics = metrics)
    }
}
