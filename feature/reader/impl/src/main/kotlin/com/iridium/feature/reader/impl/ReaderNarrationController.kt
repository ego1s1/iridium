package com.iridium.feature.reader.impl

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.iridium.core.common.safeCatching
import com.iridium.core.data.NarrationTextSource
import com.iridium.core.model.Book
import com.iridium.core.model.ReaderPreferences
import com.iridium.core.tts.GeneratedSpeech
import com.iridium.core.tts.NarrationReducer
import com.iridium.core.tts.NarrationSegment
import com.iridium.core.tts.NarrationState
import com.iridium.core.tts.NarrationEvent
import com.iridium.core.tts.SpeechEngine
import com.iridium.core.tts.VoicePack
import com.iridium.core.tts.WordTiming
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.floor

/** Read-aloud chrome state surfaced to the reader top bar. */
internal data class ReaderNarrationUi(
    val playing: Boolean = false,
    val loading: Boolean = false,
    val voiceMissing: Boolean = false,
)

/** One spine chapter prepared for playback. */
private data class ChapterPlan(
    val archiveHref: String,
    val displayHref: String,
    val segments: List<NarrationSegment>,
    val totalWords: Int,
)

/**
 * Read-aloud playback for the reader: synthesis producer on IO, chunked
 * [AudioTrack] writes, a word ticker driven by the track's playback head,
 * page turns derived from segment position, and the JS word highlight.
 * Pause keeps the track and highlight; [stop] tears everything down.
 */
internal class ReaderNarrationController(
    private val scope: CoroutineScope,
    private val store: ReaderSessionStore,
    private val positions: ReaderPositionTracker,
    private val speechEngine: SpeechEngine,
    private val narrationTextSource: NarrationTextSource,
    private val bookProvider: () -> Book?,
    private val prefsProvider: () -> ReaderPreferences,
) {

    private val _ui = MutableStateFlow(ReaderNarrationUi())
    val ui: StateFlow<ReaderNarrationUi> = _ui.asStateFlow()

    private var narrationState: NarrationState = NarrationState.Idle
    private var playbackJob: Job? = null
    private var wrapJob: Job? = null
    private var tickerJob: Job? = null
    private var audioTrack: AudioTrack? = null
    private var wrappedHref: String? = null
    private var sessionId: Int = 0
    private var writtenFrames: Long = 0L
    private val headTracker = PlaybackHeadTracker()

    /** Play/pause/start toggle driven by the top-bar button. */
    fun toggle() {
        when {
            _ui.value.playing -> pause()
            narrationState is NarrationState.Paused -> resume()
            playbackJob?.isActive == true -> Unit
            else -> start()
        }
    }

    /** Pauses the track in place; the highlight and buffers stay put. */
    fun pause() {
        if (narrationState !is NarrationState.Playing) return
        safeCatching { audioTrack?.pause() }
        narrationState = NarrationReducer.reduce(narrationState, NarrationEvent.Pause)
        _ui.update { it.copy(playing = false) }
    }

    /** Resumes a paused session from the same buffer position. */
    fun resume() {
        if (narrationState !is NarrationState.Paused) return
        safeCatching { audioTrack?.play() }
        narrationState = NarrationReducer.reduce(narrationState, NarrationEvent.Play)
        _ui.update { it.copy(playing = true) }
    }

    /** Full teardown: jobs, track, highlight script, and UI reset. */
    fun stop() {
        sessionId += 1
        playbackJob?.cancel()
        playbackJob = null
        teardownSession()
    }

    private fun start() {
        if (playbackJob?.isActive == true) return
        _ui.update { it.copy(voiceMissing = false) }
        val prefs = prefsProvider()
        val voices = safeCatching { speechEngine.availableVoices() }.getOrDefault(emptyList())
        val voice = voices.firstOrNull { it.id == prefs.readAloudVoiceId } ?: voices.firstOrNull()
        if (voice == null) {
            _ui.update { it.copy(voiceMissing = true, playing = false, loading = false) }
            return
        }
        val book = bookProvider() ?: return
        val session = ++sessionId
        _ui.update { it.copy(loading = true) }
        narrationState = NarrationReducer.reduce(narrationState, NarrationEvent.LoadVoice(voice.id))
        playbackJob = scope.launch(Dispatchers.IO) {
            runPlayback(session, book, voice, prefs.readAloudRate)
        }
    }

    private suspend fun runPlayback(session: Int, book: Book, voice: VoicePack, speed: Float) {
        coroutineScope { runPlaybackLoop(session, book, voice, speed) }
    }

    private suspend fun CoroutineScope.runPlaybackLoop(
        session: Int,
        book: Book,
        voice: VoicePack,
        speed: Float,
    ) {
        val spine = narrationTextSource.chapterHrefs(book.sourcePath, book.sourceDisplayName)
        if (spine.isEmpty()) {
            if (session == sessionId) teardownSession()
            return
        }
        val locator = store.latestLocator.value
        val displayHref = locator?.href?.toString()?.substringBefore('#')
        val links = readingOrderHrefs()
        val startSpineIndex = if (displayHref != null) {
            spineIndexForDisplayHref(displayHref, links, spine).coerceIn(0, spine.lastIndex)
        } else {
            0
        }
        val startProgression = locator?.locations?.progression?.toFloat()?.coerceIn(0f, 1f) ?: 0f

        narrationState = NarrationReducer.reduce(narrationState, NarrationEvent.VoiceReady)
        narrationState = NarrationReducer.reduce(narrationState, NarrationEvent.Play)
        _ui.update { it.copy(loading = false, playing = true) }
        startWrapCollector()
        wrapCurrentPage()

        var prefetchedPlan: Deferred<ChapterPlan?>? = null
        var prefetchedSpeech: Deferred<GeneratedSpeech>? = null
        var firstChapter = true

        for (spineIndex in startSpineIndex..spine.lastIndex) {
            if (!currentCoroutineContext().isActive) break
            val plan = prefetchedPlan?.await() ?: loadChapterPlan(book, spine[spineIndex])
            prefetchedPlan = null
            if (plan != null) {
                var segmentIndex = if (firstChapter) {
                    resumeSegmentIndex(plan.segments, startProgression)
                } else {
                    0
                }
                firstChapter = false
                while (segmentIndex < plan.segments.size && currentCoroutineContext().isActive) {
                    val segment = plan.segments[segmentIndex]
                    maybeTurnPage(plan, segment)
                    val speech = prefetchedSpeech?.await() ?: synthesizeOnIo(segment.text, voice, speed)
                    prefetchedSpeech = null
                    if (segmentIndex + 1 < plan.segments.size) {
                        val nextText = plan.segments[segmentIndex + 1].text
                        prefetchedSpeech = async(Dispatchers.IO) {
                            synthesizeSpeech(nextText, voice, speed)
                        }
                    } else if (spineIndex < spine.lastIndex) {
                        val nextIndex = spineIndex + 1
                        prefetchedPlan = async(Dispatchers.IO) {
                            loadChapterPlan(book, spine[nextIndex])
                        }
                    }
                    playSegment(segment, speech)
                    narrationState = NarrationReducer.reduce(
                        narrationState,
                        NarrationEvent.SegmentFinished,
                    )
                    segmentIndex += 1
                }
                prefetchedSpeech?.cancel()
                prefetchedSpeech = null
                if (currentCoroutineContext().isActive && spineIndex < spine.lastIndex) {
                    withContext(Dispatchers.Main) { positions.completeTurn(true) }
                }
            }
        }
        prefetchedSpeech?.cancel()
        prefetchedPlan?.cancel()
        if (session == sessionId) teardownSession()
    }

    private suspend fun loadChapterPlan(book: Book, archiveHref: String): ChapterPlan? {
        val chapter = narrationTextSource.chapter(book.sourcePath, book.sourceDisplayName, archiveHref)
            ?: return null
        val segments = chapter.segments
        if (segments.isEmpty()) return null
        val displayHref = displayHrefForSpineHref(archiveHref, readingOrderHrefs())
        return ChapterPlan(
            archiveHref = archiveHref,
            displayHref = displayHref,
            segments = segments,
            totalWords = segments.sumOf { it.wordCount },
        )
    }

    private suspend fun synthesizeOnIo(text: String, voice: VoicePack, speed: Float): GeneratedSpeech =
        withContext(Dispatchers.IO) { synthesizeSpeech(text, voice, speed) }

    private fun synthesizeSpeech(text: String, voice: VoicePack, speed: Float): GeneratedSpeech =
        safeCatching { speechEngine.synthesize(text, voice, speed) }
            .getOrDefault(GeneratedSpeech(SHORT_EMPTY, FALLBACK_SAMPLE_RATE_HZ))

    private suspend fun playSegment(segment: NarrationSegment, speech: GeneratedSpeech) {
        if (speech.samples.isEmpty()) return
        val sampleRate = speech.sampleRateHz.takeIf { it > 0 } ?: FALLBACK_SAMPLE_RATE_HZ
        val track = ensureTrack(sampleRate)
        val segmentStartFrame = writtenFrames
        startTicker(segment, speech, segmentStartFrame, sampleRate)
        try {
            writeSamples(track, speech.samples)
        } finally {
            tickerJob?.cancel()
            tickerJob = null
        }
    }

    private suspend fun writeSamples(track: AudioTrack, samples: ShortArray) {
        var offset = 0
        while (offset < samples.size && currentCoroutineContext().isActive) {
            val end = minOf(offset + CHUNK_FRAMES, samples.size)
            val frameCount = end - offset
            val bytes = ByteArray(frameCount * BYTES_PER_FRAME)
            for (i in 0 until frameCount) {
                val sample = samples[offset + i].toInt()
                bytes[i * BYTES_PER_FRAME] = (sample and BYTE_MASK).toByte()
                bytes[i * BYTES_PER_FRAME + 1] = ((sample shr BITS_PER_BYTE) and BYTE_MASK).toByte()
            }
            val writtenBytes = safeCatching {
                track.write(bytes, 0, bytes.size, AudioTrack.WRITE_BLOCKING)
            }.getOrDefault(-1)
            if (writtenBytes <= 0) break
            val writtenFramesNow = writtenBytes / BYTES_PER_FRAME
            writtenFrames += writtenFramesNow
            offset += writtenFramesNow
        }
    }

    private fun ensureTrack(sampleRateHz: Int): AudioTrack {
        audioTrack?.let { existing ->
            if (existing.sampleRate == sampleRateHz) return existing
        }
        releaseTrack()
        val minBuffer = AudioTrack.getMinBufferSize(
            sampleRateHz,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val bufferBytes = if (minBuffer > 0) minBuffer * BUFFER_FACTOR else FALLBACK_BUFFER_BYTES
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRateHz)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(bufferBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        track.play()
        audioTrack = track
        writtenFrames = 0L
        headTracker.resetBaseline(track)
        return track
    }

    private fun releaseTrack() {
        val track = audioTrack ?: return
        audioTrack = null
        safeCatching { track.pause() }
        safeCatching { track.flush() }
        safeCatching { track.release() }
        writtenFrames = 0L
    }

    private fun startTicker(
        segment: NarrationSegment,
        speech: GeneratedSpeech,
        segmentStartFrame: Long,
        sampleRateHz: Int,
    ) {
        tickerJob?.cancel()
        tickerJob = scope.launch(Dispatchers.IO) {
            var lastWord = -1
            while (isActive) {
                val track = audioTrack ?: break
                val heardFrames = headTracker.poll(track)
                val elapsedFrames = (heardFrames - segmentStartFrame).coerceAtLeast(0L)
                val elapsedMs = elapsedFrames * 1000L / sampleRateHz
                val globalWord = segment.startWordIndex +
                    WordTiming.wordOffsetAt(segment.text, elapsedMs, speech.durationMs)
                if (globalWord != lastWord) {
                    lastWord = globalWord
                    val script = ReaderSpeechHighlighter.setWordScript(globalWord)
                    withContext(Dispatchers.Main) {
                        safeCatching { store.navigator?.evaluateJavascript(script) }
                    }
                }
                delay(TICK_MS)
            }
        }
    }

    private suspend fun maybeTurnPage(plan: ChapterPlan, segment: NarrationSegment) {
        val range = positions.chapterIndexRange(plan.displayHref) ?: return
        val total = positions.totalPositionCount()
        if (total <= 1) return
        val target = pageTargetIndex(range, segment.startWordIndex, plan.totalWords) ?: return
        if (target <= currentPositionIndex()) return
        val progression = target.toFloat() / (total - 1)
        withContext(Dispatchers.Main) { positions.seekTo(progression) }
    }

    private fun currentPositionIndex(): Int {
        val explicit = store.latestLocator.value?.locations?.position
        return if (explicit != null) {
            (explicit - 1).coerceAtLeast(0)
        } else {
            positions.indexAndCount().first
        }
    }

    private fun startWrapCollector() {
        wrapJob?.cancel()
        wrapJob = scope.launch {
            store.latestLocator
                .map { it?.href?.toString()?.substringBefore('#') }
                .distinctUntilChanged()
                .collect { href ->
                    if (href != null && href != wrappedHref) {
                        wrappedHref = href
                        safeCatching {
                            store.navigator?.evaluateJavascript(ReaderSpeechHighlighter.wrapScript())
                        }
                    }
                }
        }
    }

    private fun wrapCurrentPage() {
        val href = store.latestLocator.value?.href?.toString()?.substringBefore('#')
        wrappedHref = href
        evaluateScript(ReaderSpeechHighlighter.wrapScript())
    }

    /** Fire-and-forget page script from any caller; evals queue in order. */
    private fun evaluateScript(script: String) {
        scope.launch {
            safeCatching { store.navigator?.evaluateJavascript(script) }
        }
    }

    private fun teardownSession() {
        wrapJob?.cancel()
        wrapJob = null
        tickerJob?.cancel()
        tickerJob = null
        releaseTrack()
        narrationState = NarrationReducer.reduce(narrationState, NarrationEvent.Stop)
        evaluateScript(ReaderSpeechHighlighter.clearScript())
        wrappedHref = null
        _ui.value = ReaderNarrationUi()
    }

    private fun readingOrderHrefs(): List<String> =
        store.publication?.readingOrder.orEmpty().map {
            it.href.toString().substringBefore('#').trimStart('/')
        }

    private companion object {
        const val TICK_MS = 50L
        const val CHUNK_FRAMES = 4096
        const val BYTES_PER_FRAME = 2
        const val BITS_PER_BYTE = 8
        const val BYTE_MASK = 0xFF
        const val BUFFER_FACTOR = 4
        const val FALLBACK_BUFFER_BYTES = 16_384
        const val FALLBACK_SAMPLE_RATE_HZ = 24_000
        val SHORT_EMPTY = ShortArray(0)
    }
}

/**
 * Accumulates the track playback head across unsigned frame-counter wraps.
 * [poll] returns total frames heard since the track was created; segment
 * elapsed time is measured against the written-frame baseline at segment
 * start, so pausing (which freezes the head) freezes the estimate too.
 */
private class PlaybackHeadTracker {

    private var lastRawPosition: Int = 0
    private var totalHeardFrames: Long = 0L

    fun resetBaseline(track: AudioTrack) {
        lastRawPosition = safeCatching { track.playbackHeadPosition }.getOrDefault(0)
        totalHeardFrames = 0L
    }

    fun poll(track: AudioTrack): Long {
        val current = safeCatching { track.playbackHeadPosition }.getOrDefault(lastRawPosition)
        val delta = (current - lastRawPosition).toLong() and UNSIGNED_FRAME_MASK
        totalHeardFrames += delta
        lastRawPosition = current
        return totalHeardFrames
    }

    private companion object {
        const val UNSIGNED_FRAME_MASK = 0xFFFF_FFFFL
    }
}

/** Index of the segment containing [wordIndex] (0-based), or -1 when empty. */
internal fun segmentIndexAtWord(segments: List<NarrationSegment>, wordIndex: Int): Int {
    if (segments.isEmpty()) return -1
    val word = wordIndex.coerceAtLeast(0)
    segments.forEachIndexed { index, segment ->
        if (word < segment.startWordIndex + segment.wordCount) return index
    }
    return segments.lastIndex
}

/** Segment to resume at chapter [progression] (0f..1f), or -1 when empty. */
internal fun resumeSegmentIndex(segments: List<NarrationSegment>, progression: Float): Int {
    if (segments.isEmpty()) return -1
    val totalWords = segments.sumOf { it.wordCount }
    if (totalWords <= 0) return 0
    val word = floor(progression.coerceIn(0f, 1f) * totalWords)
        .toInt()
        .coerceIn(0, totalWords - 1)
    return segmentIndexAtWord(segments, word)
}

/** Fixed page index for a segment start, or null when it cannot be derived. */
internal fun pageTargetIndex(range: IntRange, segmentStartWord: Int, totalWords: Int): Int? {
    if (range.isEmpty() || totalWords <= 0) return null
    val count = range.last - range.first + 1
    val fraction = segmentStartWord.coerceIn(0, totalWords).toFloat() / totalWords
    val target = range.first + floor(fraction * count).toInt()
    return target.coerceIn(range.first, range.last)
}

/**
 * Spine index for a display (navigator) href: normalized equality against
 * reading-order links first, then file-name fallback (same matching the
 * search-hit locator resolution uses, inverted).
 */
internal fun spineIndexForDisplayHref(
    displayHref: String,
    linkHrefs: List<String>,
    spineHrefs: List<String>,
): Int {
    val display = normalizeNarrationHref(displayHref)
    val linkIndex = linkHrefs.indexOfFirst { normalizeNarrationHref(it) == display }
        .takeIf { it >= 0 }
        ?: linkHrefs.indexOfFirst { fileNameOf(it) == fileNameOf(display) }
    val linkHref = linkIndex.takeIf { it >= 0 }?.let { linkHrefs[it] }
    val target = linkHref ?: displayHref
    val normalizedTarget = normalizeNarrationHref(target)
    val spineIndex = spineHrefs.indexOfFirst { normalizeNarrationHref(it) == normalizedTarget }
    if (spineIndex >= 0) return spineIndex
    val byFile = spineHrefs.indexOfFirst { fileNameOf(it) == fileNameOf(normalizedTarget) }
    return if (byFile >= 0) byFile else 0
}

/** Display href for a spine href: matching reading-order link, else the spine href. */
internal fun displayHrefForSpineHref(spineHref: String, linkHrefs: List<String>): String {
    val normalizedSpine = normalizeNarrationHref(spineHref)
    val exact = linkHrefs.firstOrNull { normalizeNarrationHref(it) == normalizedSpine }
    if (exact != null) return exact
    return linkHrefs.firstOrNull { fileNameOf(it) == fileNameOf(normalizedSpine) } ?: spineHref
}

private fun normalizeNarrationHref(href: String): String =
    href.substringBefore('#').trimStart('/')

private fun fileNameOf(href: String): String = normalizeNarrationHref(href).substringAfterLast('/')
