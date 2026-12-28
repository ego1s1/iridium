package com.iridium.core.ttsengine

import java.io.File

/**
 * On-disk layout for downloadable voice models.
 *
 * Pure file logic with no Android or native dependencies, so it is unit
 * testable on the JVM. Each voice lives in `<rootDir>/<voiceId>/` and counts
 * as installed only when every required file is present and non-empty.
 */
class VoiceModelStore(
    val rootDir: File,
) {

    /** Directory holding the unpacked model for [voiceId]. */
    fun installDir(voiceId: String): File = File(rootDir, voiceId)

    /** True when [voiceId] has a complete model on disk. */
    fun isInstalled(voiceId: String): Boolean = hasRequiredFiles(installDir(voiceId))

    /** Deletes the model for [voiceId]. True when something was removed. */
    fun delete(voiceId: String): Boolean = installDir(voiceId).deleteRecursively()

    companion object {
        /**
         * Files that must exist under a model directory for the pack to be
         * usable. Paths use `/` separators on every platform.
         */
        val REQUIRED_FILES: List<String> = listOf(
            "model.int8.onnx",
            "voices.bin",
            "tokens.txt",
            "espeak-ng-data/phontab",
        )
    }
}

/** True when [dir] contains every file in [VoiceModelStore.REQUIRED_FILES]. */
internal fun hasRequiredFiles(dir: File): Boolean =
    dir.isDirectory && VoiceModelStore.REQUIRED_FILES.all { relative ->
        val file = File(dir, relative)
        file.isFile && file.length() > 0L
    }
