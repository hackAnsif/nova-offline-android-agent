package com.androgent.nova.models

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import com.androgent.nova.inference.PerformanceProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File
import java.security.MessageDigest

@Serializable
data class ModelManifest(
    val id: String,
    val displayName: String,
    val family: String,
    val role: String,
    val sourceRepo: String,
    val license: String,
    val parameters: String,
    val quantization: String,
    val approxSizeMb: Int,
    val minRamMb: Int,
    val languages: String,
    val sha256: String = "",
    val fineTuned: Boolean = false
)

data class DeviceCapabilities(
    val totalRamMb: Long,
    val availableRamMb: Long,
    val cpuCores: Int,
    val primaryAbi: String,
    val androidVersion: Int,
    val recommendedProfile: PerformanceProfile
)

object DeviceCapabilityDetector {
    fun detect(context: Context): DeviceCapabilities {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val totalMb = memInfo.totalMem / (1024L * 1024L)
        val availMb = memInfo.availMem / (1024L * 1024L)
        val cores = Runtime.getRuntime().availableProcessors()
        val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"
        val profile = recommendProfile(totalMb)
        return DeviceCapabilities(
            totalRamMb = totalMb,
            availableRamMb = availMb,
            cpuCores = cores,
            primaryAbi = abi,
            androidVersion = Build.VERSION.SDK_INT,
            recommendedProfile = profile
        )
    }

    fun recommendProfile(totalRamMb: Long): PerformanceProfile = when {
        totalRamMb >= 9500L -> PerformanceProfile.HIGH_PERFORMANCE
        totalRamMb >= 5500L -> PerformanceProfile.BALANCED
        else -> PerformanceProfile.LOW_MEMORY
    }
}

/**
 * Manages verified local GGUF model manifests, file validation (SHA-256), and local storage.
 * No internet downloads happen inside the offline app binary.
 */
class LocalModelManager(private val modelsDir: File) {
    init {
        if (!modelsDir.exists()) modelsDir.mkdirs()
    }

    val catalog: List<ModelManifest> = listOf(
        ModelManifest(
            id = "qwen3-1.7b-q4km",
            displayName = "Qwen3 1.7B Instruct (Q4_K_M)",
            family = "Qwen3",
            role = "Primary",
            sourceRepo = "Qwen/Qwen3-1.7B",
            license = "Apache-2.0",
            parameters = "1.7B",
            quantization = "Q4_K_M",
            approxSizeMb = 1120,
            minRamMb = 4096,
            languages = "119 languages incl. English & Malayalam",
            fineTuned = false
        ),
        ModelManifest(
            id = "qwen3-0.6b-q4km",
            displayName = "Qwen3 0.6B Instruct (Q4_K_M)",
            family = "Qwen3",
            role = "Lightweight Fallback",
            sourceRepo = "Qwen/Qwen3-0.6B",
            license = "Apache-2.0",
            parameters = "0.6B",
            quantization = "Q4_K_M",
            approxSizeMb = 440,
            minRamMb = 2560,
            languages = "119 languages incl. English & Malayalam",
            fineTuned = false
        ),
        ModelManifest(
            id = "gemma4-e2b-it-q4",
            displayName = "Gemma 4 E2B-IT (Multimodal)",
            family = "Gemma 4",
            role = "High-Performance / Multimodal",
            sourceRepo = "google/gemma-4-E2B-it",
            license = "Apache-2.0",
            parameters = "E2B (Effective 2B)",
            quantization = "Q4_K_M / LiteRT 4-bit",
            approxSizeMb = 1480,
            minRamMb = 6144,
            languages = "Multilingual (text, image, audio)",
            fineTuned = false
        ),
        ModelManifest(
            id = "androgent-qwen3-1.7b-lora",
            displayName = "ANDROGENT Qwen3-1.7B Custom LoRA",
            family = "Qwen3 + ANDROGENT LoRA",
            role = "Custom Pipeline Target (Untrained locally)",
            sourceRepo = "ml/finetuning/train_lora.py",
            license = "Apache-2.0",
            parameters = "1.7B + LoRA r=16",
            quantization = "Q4_K_M",
            approxSizeMb = 1120,
            minRamMb = 4096,
            languages = "EN / ML / Manglish tool-calling dataset",
            fineTuned = false
        )
    )

    fun listInstalledModelFiles(): List<File> =
        modelsDir.listFiles { file ->
            file.isFile && (file.extension.equals("gguf", ignoreCase = true) ||
                file.extension.equals("task", ignoreCase = true) ||
                file.extension.equals("litertlm", ignoreCase = true))
        }?.sortedBy { it.name } ?: emptyList()

    suspend fun computeSha256(file: File): String = withContext(Dispatchers.IO) {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            var read = input.read(buffer)
            while (read >= 0) {
                if (read > 0) digest.update(buffer, 0, read)
                read = input.read(buffer)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }

    suspend fun validateModelFile(file: File, expectedSha256: String? = null): ValidationStatus {
        if (!file.exists()) return ValidationStatus.Missing
        if (file.length() < 1024L) return ValidationStatus.Corrupt("File is too small to be a valid model binary.")
        if (!expectedSha256.isNullOrBlank()) {
            val actual = computeSha256(file)
            if (!actual.equals(expectedSha256, ignoreCase = true)) {
                return ValidationStatus.ChecksumMismatch(expectedSha256, actual)
            }
        }
        return ValidationStatus.Valid(file.absolutePath, file.length())
    }

    fun getModelsDirectory(): File = modelsDir

    sealed class ValidationStatus {
        data class Valid(val path: String, val sizeBytes: Long) : ValidationStatus()
        data object Missing : ValidationStatus()
        data class Corrupt(val reason: String) : ValidationStatus()
        data class ChecksumMismatch(val expected: String, val actual: String) : ValidationStatus()
    }
}
