package com.iridium.feature.settings.impl

import com.iridium.core.ttsengine.VoiceDownloadState
import org.junit.Assert.assertEquals
import org.junit.Test

class ReadAloudVoiceMappingTest {

    @Test
    fun `idle maps to not downloaded unless installed`() {
        assertEquals(
            ReadAloudVoiceUi.NotDownloaded,
            VoiceDownloadState.Idle.toReadAloudUi(installed = false),
        )
        assertEquals(
            ReadAloudVoiceUi.Ready,
            VoiceDownloadState.Idle.toReadAloudUi(installed = true),
        )
    }

    @Test
    fun `downloading keeps its fraction unless installed`() {
        assertEquals(
            ReadAloudVoiceUi.Downloading(0.4f),
            VoiceDownloadState.Downloading(0.4f).toReadAloudUi(installed = false),
        )
        assertEquals(
            ReadAloudVoiceUi.Ready,
            VoiceDownloadState.Downloading(0.4f).toReadAloudUi(installed = true),
        )
    }

    @Test
    fun `extracting maps through unless installed`() {
        assertEquals(
            ReadAloudVoiceUi.Extracting,
            VoiceDownloadState.Extracting.toReadAloudUi(installed = false),
        )
        assertEquals(
            ReadAloudVoiceUi.Ready,
            VoiceDownloadState.Extracting.toReadAloudUi(installed = true),
        )
    }

    @Test
    fun `ready maps to ready`() {
        assertEquals(
            ReadAloudVoiceUi.Ready,
            VoiceDownloadState.Ready.toReadAloudUi(installed = false),
        )
        assertEquals(
            ReadAloudVoiceUi.Ready,
            VoiceDownloadState.Ready.toReadAloudUi(installed = true),
        )
    }

    @Test
    fun `failed keeps its reason unless installed`() {
        assertEquals(
            ReadAloudVoiceUi.Failed("network unavailable"),
            VoiceDownloadState.Failed("network unavailable").toReadAloudUi(installed = false),
        )
        assertEquals(
            ReadAloudVoiceUi.Ready,
            VoiceDownloadState.Failed("network unavailable").toReadAloudUi(installed = true),
        )
    }
}
