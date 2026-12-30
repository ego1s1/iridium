package com.iridium.feature.reader.impl

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.SystemClock
import com.iridium.core.common.safeCatching
import com.iridium.core.data.NarrationBookSession
import com.iridium.core.data.NarrationTextSource
import com.iridium.core.model.Book
import com.iridium.core.model.ReaderPreferences
import com.iridium.core.tts.GeneratedSpeech
import com.iridium.core.tts.NarrationReducer
import com.iridium.core.tts.NarrationSegment
import com.iridium.core.tts.NarrationState
import com.iridium.core.tts.NarrationEvent
import com.iridium.core.tts.SpeechEngine
import com.iridium.core.tts.SynthesisTimeoutException
import com.iridium.core.tts.VoicePack
import com.iridium.core.tts.WordTiming
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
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
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import kotlin.math.floor
import org.readium.r2.shared.publication.Locator

/** Read-aloud chrome state surfaced to the reader top bar. */
internal data class ReaderNarrationUi(
    val playing: Boolean = false,
    val loading: Boolean = false,
    val voiceMissing: Boolean = false,
    val error: String? = null,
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
@Suppress("TooManyFunctions", "LargeClass") // Playback, nav-watch, wrap, and ticker all live in this controller.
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
    private var navJob: Job? = null
    private var restartJob: Job? = null
    private var sessionPlayUptimeMs: Long = 0L
    private var lastRestartUptimeMs: Long? = null
    private val restartUptimes = mutableListOf<Long>()
    private var lastOwnSeekUptime: Long = 0L
    private var lastAutoTurnUptime: Long = 0L
    private var lastSeenLocatorKey: String? = null
    private var sessionStartLocatorKey: String? = null
    private var isFirstNavEmission: Boolean = true
    private var audioTrack: AudioTrack? = null
    private var trackSessionId: Int = -1
    private var tickerSessionId: Int = -1
    private var wrappedHref: String? = null
    private var sessionId: Int = 0
    private var writtenFrames: Long = 0L
    private val headTracker = PlaybackHeadTracker()
    @Volatile
    private var pauseGate: CompletableDeferred<Unit> = CompletableDeferred<Unit>().apply { complete(Unit) }
    private var navRestartCount: Int = 0
    private var navStopCount: Int = 0
    private var navIgnoreCount: Int = 0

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
        pauseGate = CompletableDeferred()
        safeCatching { audioTrack?.pause() }
        narrationState = NarrationReducer.reduce(narrationState, NarrationEvent.Pause)
        _ui.update { it.copy(playing = false) }
    }

    /** Resumes a paused session from the same buffer position. */
    fun resume() {
        if (narrationState !is NarrationState.Paused) return
        safeCatching { audioTrack?.play() }
        narrationState = NarrationReducer.reduce(narrationState, NarrationEvent.Play)
        sessionPlayUptimeMs = SystemClock.uptimeMillis()
        _ui.update { it.copy(playing = true) }
        pauseGate.complete(Unit)
    }

    private suspend fun awaitProducerGate() {
        while (currentCoroutineContext().isActive) {
            if (narrationState !is NarrationState.Paused) return
            pauseGate.await()
        }
    }

    /** Full teardown: jobs, track, highlight script, and UI reset. */
    fun stop() {
        val stoppingSession = sessionId
        sessionId += 1
        restartJob?.cancel()
        restartJob = null
        playbackJob?.cancel()
        playbackJob = null
        teardownSession(reason = "stop session=$stoppingSession")
    }

    private fun start() {
        if (playbackJob?.isActive == true || restartJob?.isActive == true) return
        val book = bookProvider()
        if (book == null) {
            logWarn("start aborted reason=no-book")
            _ui.update { it.copy(voiceMissing = false, playing = false, loading = false, error = ERROR_NO_BOOK) }
            return
        }
        _ui.update { it.copy(voiceMissing = false, loading = true, error = null) }
        pauseGate = CompletableDeferred<Unit>().apply { complete(Unit) }
        val session = ++sessionId
        startNavCollector()
        playbackJob = scope.launch(Dispatchers.IO) {
            runPlayback(session, book)
        }
    }

    @Suppress("TooGenericExceptionCaught") // Any producer failure must surface as a visible error, not kill playback silently.
    private suspend fun runPlayback(session: Int, book: Book) {
        coroutineScope {
            val prefs = prefsProvider()
            val voices = safeCatching { speechEngine.availableVoices() }.getOrDefault(emptyList())
            val voice = voices.firstOrNull { it.id == prefs.readAloudVoiceId } ?: voices.firstOrNull()
            logInfo("voice resolution result=${voice?.id ?: "none"} available=${voices.size}")
            if (voice == null) {
                if (session == sessionId) {
                    resetRestartBudget()
                    failSession(session, ERROR_VOICE_MISSING, voiceMissing = true)
                }
                return@coroutineScope
            }
            narrationState = NarrationReducer.reduce(narrationState, NarrationEvent.LoadVoice(voice.id))
            try {
                runPlaybackLoop(session, book, voice, prefs.readAloudRate)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logWarn("playback loop failed session=$session error=${e.javaClass.simpleName}: ${e.message}")
                if (session == sessionId) failSession(session, ERROR_PLAYBACK_FAILED)
            }
        }
    }

    private fun failSession(session: Int, message: String, voiceMissing: Boolean = false) {
        if (session != sessionId) return
        logWarn("session failed session=$session error=$message")
        teardownSession(resetUi = false, reason = message)
        _ui.update {
            it.copy(
                playing = false,
                loading = false,
                error = message,
                voiceMissing = voiceMissing || it.voiceMissing,
            )
        }
    }

    // The loop owns prefetch state, the failure counter, and chapter turns in one pass.
    @Suppress(
        "LongMethod", "CyclomaticComplexMethod", "LoopWithTooManyJumpStatements", "TooGenericExceptionCaught",
    )
    private suspend fun CoroutineScope.runPlaybackLoop(
        session: Int,
        book: Book,
        voice: VoicePack,
        speed: Float,
    ) {
        val bookSession = narrationTextSource.openSession(book.sourcePath, book.sourceDisplayName)
        if (bookSession == null) {
            if (session == sessionId) failSession(session, ERROR_BOOK_OPEN_FAILED)
            return
        }
        try {
            val spine = bookSession.hrefs()
            if (spine.isEmpty()) {
                if (session == sessionId) failSession(session, ERROR_NO_CHAPTERS)
                return
            }
            val locator = awaitLocatorSnapshot()
            val displayHref = locator?.href?.toString()?.substringBefore('#')
            val links = readingOrderHrefs()
            val startSpineIndex = if (displayHref != null) {
                spineIndexForDisplayHref(displayHref, links, spine).coerceIn(0, spine.lastIndex)
            } else {
                0
            }
            val startProgression = startFraction(
                explicitPosition = locator?.locations?.position,
                chapterRange = displayHref?.let { positions.chapterIndexRange(it) },
                inChapterProgression = locator?.locations?.progression?.toFloat(),
            )
            logInfo(
                "loop start session=$session spineSize=${spine.size} " +
                    "startSpineIndex=$startSpineIndex startFraction=$startProgression",
            )

            narrationState = NarrationReducer.reduce(narrationState, NarrationEvent.VoiceReady)
            narrationState = NarrationReducer.reduce(narrationState, NarrationEvent.Play)
            sessionPlayUptimeMs = SystemClock.uptimeMillis()
            _ui.update { it.copy(loading = false, playing = true, error = null) }
            startWrapCollector()
            wrapCurrentPage()

            var prefetchedPlan: Deferred<ChapterPlan?>? = null
            var prefetchedSpeech: Deferred<GeneratedSpeech>? = null
            var firstChapter = true
            var consecutiveFailures = 0

            for (spineIndex in startSpineIndex..spine.lastIndex) {
                if (!currentCoroutineContext().isActive) break
                val plan = prefetchedPlan?.await() ?: loadChapterPlan(bookSession, spine[spineIndex])
                prefetchedPlan = null
                if (plan == null) {
                    logWarn("chapter plan skipped spineIndex=$spineIndex href=${spine[spineIndex]}")
                    if (spineIndex == startSpineIndex) {
                        prefetchedSpeech?.cancel()
                        prefetchedPlan?.cancel()
                        if (session == sessionId) failSession(session, ERROR_CHAPTER_LOAD_FAILED)
                        return
                    }
                    continue
                }
                var segmentIndex = if (firstChapter) {
                    resumeSegmentIndex(plan.segments, startProgression)
                } else {
                    0
                }
                firstChapter = false
                while (segmentIndex < plan.segments.size && currentCoroutineContext().isActive) {
                    awaitProducerGate()
                    if (!currentCoroutineContext().isActive || session != sessionId) break
                    val segment = plan.segments[segmentIndex]
                    val speech = try {
                        prefetchedSpeech?.await() ?: synthesizeOnIo(segment.text, voice, speed)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: SynthesisTimeoutException) {
                        prefetchedSpeech = null
                        consecutiveFailures += 1
                        narrationState = NarrationReducer.reduce(
                            narrationState,
                            NarrationEvent.SegmentFailed("synthesis timeout: ${e.message ?: "timeout"}"),
                        )
                        logWarn(
                            "segment synthesis timeout failure segment=$segmentIndex " +
                                "consecutiveFailures=$consecutiveFailures/${SEGMENT_FAILURE_LIMIT}",
                        )
                        if (consecutiveFailures >= SEGMENT_FAILURE_LIMIT) {
                            prefetchedPlan?.cancel()
                            if (session == sessionId) failSession(session, ERROR_REPEATED_SEGMENT_FAILURES)
                            return
                        }
                        segmentIndex += 1
                        continue
                    } catch (e: Exception) {
                        prefetchedSpeech = null
                        consecutiveFailures += 1
                        narrationState = NarrationReducer.reduce(
                            narrationState,
                            NarrationEvent.SegmentFailed("synthesis failed: ${e.message ?: e.javaClass.simpleName}"),
                        )
                        logWarn(
                            "segment synthesis failure reason=${e.javaClass.simpleName} segment=$segmentIndex " +
                                "consecutiveFailures=$consecutiveFailures/${SEGMENT_FAILURE_LIMIT}",
                        )
                        if (consecutiveFailures >= SEGMENT_FAILURE_LIMIT) {
                            prefetchedPlan?.cancel()
                            if (session == sessionId) failSession(session, ERROR_REPEATED_SEGMENT_FAILURES)
                            return
                        }
                        segmentIndex += 1
                        continue
                    }
                    prefetchedSpeech = null
                    if (segmentIndex + 1 < plan.segments.size) {
                        val nextText = plan.segments[segmentIndex + 1].text
                        prefetchedSpeech = async(Dispatchers.IO) {
                            awaitProducerGate()
                            synthesizeSpeech(nextText, voice, speed)
                        }
                    } else if (spineIndex < spine.lastIndex) {
                        val nextIndex = spineIndex + 1
                        prefetchedPlan = async(Dispatchers.IO) {
                            loadChapterPlan(bookSession, spine[nextIndex])
                        }
                    }
                    if (speech.samples.isEmpty()) {
                        consecutiveFailures += 1
                        narrationState = NarrationReducer.reduce(
                            narrationState,
                            NarrationEvent.SegmentFailed("empty audio"),
                        )
                        logWarn(
                            "segment empty audio failure segment=$segmentIndex " +
                                "consecutiveFailures=$consecutiveFailures/${SEGMENT_FAILURE_LIMIT}",
                        )
                        if (consecutiveFailures >= SEGMENT_FAILURE_LIMIT) {
                            prefetchedSpeech?.cancel()
                            prefetchedPlan?.cancel()
                            if (session == sessionId) failSession(session, ERROR_REPEATED_SEGMENT_FAILURES)
                            return
                        }
                        segmentIndex += 1
                        continue
                    }
                    val played = playSegment(session, plan, segment, speech)
                    if (!played) {
                        if (!currentCoroutineContext().isActive || session != sessionId) break
                        consecutiveFailures += 1
                        narrationState = NarrationReducer.reduce(
                            narrationState,
                            NarrationEvent.SegmentFailed("audio write failed"),
                        )
                        logWarn(
                            "segment write failure segment=$segmentIndex " +
                                "consecutiveFailures=$consecutiveFailures/${SEGMENT_FAILURE_LIMIT}",
                        )
                        if (consecutiveFailures >= SEGMENT_FAILURE_LIMIT) {
                            prefetchedSpeech?.cancel()
                            prefetchedPlan?.cancel()
                            if (session == sessionId) failSession(session, ERROR_REPEATED_SEGMENT_FAILURES)
                            return
                        }
                        segmentIndex += 1
                        continue
                    }
                    consecutiveFailures = 0
                    narrationState = NarrationReducer.reduce(
                        narrationState,
                        NarrationEvent.SegmentFinished,
                    )
                    segmentIndex += 1
                }
                prefetchedSpeech?.cancel()
                prefetchedSpeech = null
                if (currentCoroutineContext().isActive && spineIndex < spine.lastIndex) {
                    withContext(Dispatchers.Main) {
                        positions.completeTurn(true)
                        lastOwnSeekUptime = SystemClock.uptimeMillis()
                        lastAutoTurnUptime = lastOwnSeekUptime
                    }
                }
            }
            prefetchedSpeech?.cancel()
            prefetchedPlan?.cancel()
            if (session == sessionId) teardownSession(reason = "playback finished session=$session")
        } finally {
            safeCatching { bookSession.close() }
        }
    }

    private suspend fun loadChapterPlan(bookSession: NarrationBookSession, archiveHref: String): ChapterPlan? {
        val chapter = bookSession.chapter(archiveHref)
        if (chapter == null) {
            logWarn("chapter plan skipped href=$archiveHref reason=load-failed")
            return null
        }
        val segments = chapter.segments
        if (segments.isEmpty()) {
            logWarn("chapter plan skipped href=$archiveHref reason=empty")
            return null
        }
        val displayHref = displayHrefForSpineHref(archiveHref, readingOrderHrefs())
        val plan = ChapterPlan(
            archiveHref = archiveHref,
            displayHref = displayHref,
            segments = segments,
            totalWords = segments.sumOf { it.wordCount },
        )
        logInfo("chapter plan loaded href=$archiveHref segments=${segments.size} words=${plan.totalWords}")
        return plan
    }

    private suspend fun synthesizeOnIo(text: String, voice: VoicePack, speed: Float): GeneratedSpeech =
        withContext(Dispatchers.IO) { synthesizeSpeech(text, voice, speed) }

    private fun synthesizeSpeech(text: String, voice: VoicePack, speed: Float): GeneratedSpeech =
        speechEngine.synthesize(text, voice, speed)

    @Suppress("LoopWithTooManyJumpStatements") // Chunk loop exits on cancel, session change, or a failed retry.
    private suspend fun playSegment(
        session: Int,
        plan: ChapterPlan,
        segment: NarrationSegment,
        speech: GeneratedSpeech,
    ): Boolean {
        if (speech.samples.isEmpty()) return false
        val sampleRate = speech.sampleRateHz.takeIf { it > 0 } ?: FALLBACK_SAMPLE_RATE_HZ
        var track = ensureTrack(sampleRate, session)
        var segmentStartFrame = writtenFrames
        startTicker(session, plan, segment, speech, segmentStartFrame, sampleRate)
        var recreated = false
        try {
            var offset = 0
            while (offset < speech.samples.size && currentCoroutineContext().isActive) {
                awaitProducerGate()
                if (!currentCoroutineContext().isActive || session != sessionId) break
                val end = minOf(offset + CHUNK_FRAMES, speech.samples.size)
                val frameCount = end - offset
                val bytes = ByteArray(frameCount * BYTES_PER_FRAME)
                for (i in 0 until frameCount) {
                    val sample = speech.samples[offset + i].toInt()
                    bytes[i * BYTES_PER_FRAME] = (sample and BYTE_MASK).toByte()
                    bytes[i * BYTES_PER_FRAME + 1] = ((sample shr BITS_PER_BYTE) and BYTE_MASK).toByte()
                }
                fun writeChunk(currentTrack: AudioTrack): Int =
                    safeCatching {
                        currentTrack.write(bytes, 0, bytes.size, AudioTrack.WRITE_BLOCKING)
                    }.getOrDefault(-1)
                var writtenBytes = writeChunk(track)
                if (isAudioWriteFailure(writtenBytes)) {
                    logWarn(
                        "audio write failure writtenBytes=$writtenBytes offset=$offset recreated=$recreated",
                    )
                    if (recreated) return false
                    recreated = true
                    releaseTrack(trackSessionId)
                    track = ensureTrack(sampleRate, session)
                    segmentStartFrame = writtenFrames
                    startTicker(session, plan, segment, speech, segmentStartFrame, sampleRate)
                    writtenBytes = writeChunk(track)
                    if (isAudioWriteFailure(writtenBytes)) {
                        logWarn(
                            "audio write retry failure writtenBytes=$writtenBytes offset=$offset",
                        )
                        return false
                    }
                }
                val writtenFramesNow = writtenBytes / BYTES_PER_FRAME
                writtenFrames += writtenFramesNow
                offset += writtenFramesNow
            }
            return offset >= speech.samples.size
        } finally {
            cancelTicker(session)
        }
    }

    private fun ensureTrack(sampleRateHz: Int, session: Int = sessionId): AudioTrack {
        audioTrack?.let { existing ->
            if (existing.sampleRate == sampleRateHz && trackSessionId == session) {
                safeCatching { existing.play() }
                return existing
            }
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
        trackSessionId = session
        writtenFrames = 0L
        headTracker.resetBaseline(track)
        return track
    }

    private fun releaseTrack(expectedSession: Int = trackSessionId) {
        if (trackSessionId != expectedSession) return
        val track = audioTrack ?: return
        audioTrack = null
        trackSessionId = -1
        safeCatching { track.pause() }
        safeCatching { track.flush() }
        safeCatching { track.release() }
        writtenFrames = 0L
    }

    private fun cancelTicker(expectedSession: Int = tickerSessionId) {
        if (tickerSessionId != expectedSession) return
        val job = tickerJob ?: run {
            tickerSessionId = -1
            return
        }
        tickerJob = null
        tickerSessionId = -1
        job.cancel()
    }

    @Suppress("TooGenericExceptionCaught") // A ticker failure must surface as an error instead of dying silently.
    private fun startTicker(
        session: Int,
        plan: ChapterPlan,
        segment: NarrationSegment,
        speech: GeneratedSpeech,
        segmentStartFrame: Long,
        sampleRateHz: Int,
    ) {
        tickerJob?.cancel()
        tickerSessionId = session
        tickerJob = scope.launch(Dispatchers.IO) {
            try {
                var lastWord = -1
                while (isActive && tickerSessionId == session) {
                    val track = audioTrack ?: break
                    val heardFrames = headTracker.poll(track)
                    val elapsedFrames = (heardFrames - segmentStartFrame).coerceAtLeast(0L)
                    val elapsedMs = elapsedFrames * 1000L / sampleRateHz
                    val globalWord = segment.startWordIndex +
                        WordTiming.wordOffsetAt(segment.text, elapsedMs, speech.durationMs)
                    if (globalWord != lastWord) {
                        lastWord = globalWord
                        val script = ReaderSpeechHighlighter.setWordScript(globalWord)
                        val range = positions.chapterIndexRange(plan.displayHref)
                        val target = range?.let { pageTargetIndex(it, globalWord, plan.totalWords) }
                        val now = SystemClock.uptimeMillis()
                        val turn = shouldAutoTurnPage(target, currentPositionIndex(), now, lastAutoTurnUptime)
                        withContext(Dispatchers.Main) {
                            safeCatching { store.navigator?.evaluateJavascript(script) }
                            if (turn) {
                                positions.completeTurn(true)
                                lastOwnSeekUptime = now
                                lastAutoTurnUptime = now
                            }
                        }
                    }
                    delay(TICK_MS)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logWarn("ticker failed session=$session error=${e.javaClass.simpleName}: ${e.message}")
                if (tickerSessionId == session) {
                    tickerJob?.cancel()
                    tickerJob = null
                    tickerSessionId = -1
                }
                if (session == sessionId && _ui.value.playing) {
                    _ui.update { it.copy(error = ERROR_PLAYBACK_FAILED) }
                }
            }
        }
    }

    private suspend fun awaitLocatorSnapshot(): Locator? {
        store.latestLocator.value?.let { return it }
        return withTimeoutOrNull(LOCATOR_WAIT_MS) {
            store.latestLocator.filterNotNull().first()
        } ?: store.latestLocator.value
    }

    private fun currentPositionIndex(): Int {
        val explicit = store.latestLocator.value?.locations?.position
        return if (explicit != null) {
            (explicit - 1).coerceAtLeast(0)
        } else {
            positions.indexAndCount().first
        }
    }

    private fun startNavCollector() {
        val collectorSession = sessionId
        val startKey = store.latestLocator.value.locatorKey(positions.totalPositionCount())
        sessionStartLocatorKey = startKey
        lastSeenLocatorKey = startKey
        lastOwnSeekUptime = SystemClock.uptimeMillis()
        isFirstNavEmission = true
        val previous = navJob
        navJob = scope.launch {
            store.latestLocator.collect { locator ->
                if (collectorSession == sessionId) {
                    val nowMs = SystemClock.uptimeMillis()
                    pruneRestartWindow(nowMs)
                    val key = locator.locatorKey(positions.totalPositionCount())
                    val decision = narrationNavDecision(
                        playing = narrationState is NarrationState.Playing,
                        paused = narrationState is NarrationState.Paused,
                        incomingKey = key,
                        lastSeenKey = lastSeenLocatorKey,
                        startKey = sessionStartLocatorKey,
                        isFirstEmission = isFirstNavEmission,
                        nowMs = nowMs,
                        lastOwnSeekMs = lastOwnSeekUptime,
                        sessionAgeMs = if (sessionPlayUptimeMs == 0L) {
                            Long.MAX_VALUE
                        } else {
                            nowMs - sessionPlayUptimeMs
                        },
                        msSinceLastRestart = lastRestartUptimeMs?.let { nowMs - it } ?: Long.MAX_VALUE,
                        restartsInWindow = restartUptimes.size,
                    )
                    lastSeenLocatorKey = key
                    isFirstNavEmission = false
                    when (decision) {
                        NarrationNavDecision.Ignore -> {
                            navIgnoreCount += 1
                        }
                        NarrationNavDecision.RestartFromHere -> {
                            navRestartCount += 1
                            logDebug(
                                "nav decision=restart restartCount=$navRestartCount " +
                                    "stopCount=$navStopCount ignoreCount=$navIgnoreCount",
                            )
                            restartFromHere()
                        }
                        NarrationNavDecision.StopToIdle -> {
                            navStopCount += 1
                            logDebug(
                                "nav decision=stop restartCount=$navRestartCount " +
                                    "stopCount=$navStopCount ignoreCount=$navIgnoreCount",
                            )
                            stop()
                        }
                    }
                }
            }
        }
        previous?.cancel()
    }

    private fun pruneRestartWindow(nowMs: Long) {
        restartUptimes.removeAll { it <= nowMs - RESTART_WINDOW_MS }
    }

    private fun resetRestartBudget() {
        restartUptimes.clear()
        lastRestartUptimeMs = null
        sessionPlayUptimeMs = 0L
    }

    private fun restartFromHere() {
        if (restartJob?.isActive == true) return
        val nowMs = SystemClock.uptimeMillis()
        pruneRestartWindow(nowMs)
        restartUptimes.add(nowMs)
        lastRestartUptimeMs = nowMs
        sessionId += 1
        restartJob = scope.launch {
            val oldPlayback = playbackJob
            playbackJob = null
            oldPlayback?.cancel()
            if (oldPlayback != null) {
                withTimeoutOrNull(RESTART_JOIN_TIMEOUT_MS) { oldPlayback.join() }
            }
            teardownSession(resetUi = false, preserveNavCollector = true)
            _ui.update { it.copy(playing = true, loading = false) }
            restartJob = null
            start()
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
                        evaluateWrap(href)
                        delay(WRAP_RETRY_MS)
                        safeCatching {
                            store.navigator?.evaluateJavascript(ReaderSpeechHighlighter.wrapScript())
                        }
                    }
                }
        }
    }

    private suspend fun evaluateWrap(href: String?) {
        safeCatching {
            store.navigator?.evaluateJavascript(ReaderSpeechHighlighter.wrapScript())
        }
        wrappedHref = href
    }

    private fun wrapCurrentPage() {
        val href = store.latestLocator.value?.href?.toString()?.substringBefore('#')
        scope.launch {
            evaluateWrap(href)
            delay(WRAP_RETRY_MS)
            safeCatching {
                store.navigator?.evaluateJavascript(ReaderSpeechHighlighter.wrapScript())
            }
        }
    }

    /** Fire-and-forget page script from any caller; evals queue in order. */
    private fun evaluateScript(script: String) {
        scope.launch {
            safeCatching { store.navigator?.evaluateJavascript(script) }
        }
    }

    private fun teardownSession(
        resetUi: Boolean = true,
        preserveNavCollector: Boolean = false,
        reason: String = "teardown",
    ) {
        logInfo("teardown reason=$reason session=$sessionId")
        pauseGate.complete(Unit)
        wrapJob?.cancel()
        wrapJob = null
        if (!preserveNavCollector) {
            navJob?.cancel()
            navJob = null
        }
        cancelTicker()
        releaseTrack()
        narrationState = NarrationReducer.reduce(narrationState, NarrationEvent.Stop)
        evaluateScript(ReaderSpeechHighlighter.clearScript())
        wrappedHref = null
        if (resetUi) {
            resetRestartBudget()
            _ui.value = ReaderNarrationUi()
        }
    }

    private fun logWarn(message: String) {
        safeCatching { android.util.Log.w(TAG, message) }
    }

    private fun logInfo(message: String) {
        safeCatching { android.util.Log.i(TAG, message) }
    }

    private fun logDebug(message: String) {
        safeCatching { android.util.Log.d(TAG, message) }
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
        const val BUFFER_FACTOR = 8
        const val LOCATOR_WAIT_MS = 1500L
        const val WRAP_RETRY_MS = 400L
        const val RESTART_JOIN_TIMEOUT_MS = 1500L
        const val RESTART_WINDOW_MS = 15_000L
        const val SEGMENT_FAILURE_LIMIT = 3
        const val FALLBACK_BUFFER_BYTES = 16_384
        const val FALLBACK_SAMPLE_RATE_HZ = 24_000
        const val TAG = "ReadAloud"
        const val ERROR_NO_BOOK = "No book is open for read aloud"
        const val ERROR_VOICE_MISSING = "No voice is available for read aloud"
        const val ERROR_BOOK_OPEN_FAILED = "Could not open this book for read aloud"
        const val ERROR_NO_CHAPTERS = "No readable chapters found in this book"
        const val ERROR_CHAPTER_LOAD_FAILED = "Could not load the current chapter for read aloud"
        const val ERROR_REPEATED_SEGMENT_FAILURES = "Read aloud stopped after repeated audio failures"
        const val ERROR_PLAYBACK_FAILED = "Read aloud stopped unexpectedly"
    }
}

/** True when an [AudioTrack] write result is a failure, including sub-frame writes. */
internal fun isAudioWriteFailure(writtenBytes: Int): Boolean =
    writtenBytes <= 0 || writtenBytes in 1..7

/**
 * Accumulates the track playback head across unsigned frame-counter wraps.
 * [poll] returns total frames heard since the track was created; segment
 * elapsed time is measured against the written-frame baseline at segment
 * start, so pausing (which freezes the head) freezes the estimate too.
 * A negative raw delta is a track reset unless the last raw position sits in
 * the genuine wrap zone just below [Int.MAX_VALUE].
 */
internal class PlaybackHeadTracker {

    private var lastRawPosition: Int = 0
    private var totalHeardFrames: Long = 0L

    fun resetBaseline(track: AudioTrack) {
        lastRawPosition = safeCatching { track.playbackHeadPosition }.getOrDefault(0)
        totalHeardFrames = 0L
    }

    fun poll(track: AudioTrack): Long {
        val current = safeCatching { track.playbackHeadPosition }.getOrDefault(lastRawPosition)
        return pollRaw(current)
    }

    internal fun pollRaw(current: Int): Long {
        val rawDelta = current.toLong() - lastRawPosition.toLong()
        val delta = when {
            rawDelta >= 0L -> rawDelta
            lastRawPosition >= Int.MAX_VALUE - WRAP_ZONE -> rawDelta + UNSIGNED_FRAME_COUNT
            else -> 0L
        }
        totalHeardFrames += delta
        lastRawPosition = current
        return totalHeardFrames
    }

    private companion object {
        const val WRAP_ZONE = 1_000_000
        const val UNSIGNED_FRAME_COUNT = 4_294_967_296L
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

/**
 * In-chapter start fraction for a locator snapshot. Prefers the explicit
 * 1-based book position against the chapter page range, falling back to the
 * in-chapter progression, then 0. Clamped to 0..1.
 */
internal fun startFraction(
    explicitPosition: Int?,
    chapterRange: IntRange?,
    inChapterProgression: Float?,
): Float {
    if (explicitPosition != null && chapterRange != null && !chapterRange.isEmpty()) {
        val count = chapterRange.last - chapterRange.first + 1
        val offset = (explicitPosition - 1) - chapterRange.first
        return (offset.toFloat() / count).coerceIn(0f, 1f)
    }
    return inChapterProgression?.coerceIn(0f, 1f) ?: 0f
}

/** True when the ticker should turn one page forward. */
internal fun shouldAutoTurnPage(
    targetPageIndex: Int?,
    currentPageIndex: Int,
    nowMs: Long,
    lastAutoTurnMs: Long,
    minIntervalMs: Long = 1500L,
): Boolean =
    targetPageIndex != null &&
        targetPageIndex > currentPageIndex &&
        nowMs - lastAutoTurnMs >= minIntervalMs

/** Outcome of observing a locator change during a narration session. */
internal sealed interface NarrationNavDecision {
    data object Ignore : NarrationNavDecision
    data object RestartFromHere : NarrationNavDecision
    data object StopToIdle : NarrationNavDecision
}

/**
 * Decides whether a locator emission is user navigation to follow. The
 * controller's own turns echo back through the locator inside [graceMs] and
 * are ignored, as are repeats of the last seen key and the first emission
 * when it equals the session start key. While playing, emissions inside
 * [settleMs] of entering Playing and inside [minRestartIntervalMs] of the
 * last restart are ignored, and a fourth restart inside the caller window
 * stops to idle instead of restarting again.
 */
internal fun narrationNavDecision(
    playing: Boolean,
    paused: Boolean,
    incomingKey: String?,
    lastSeenKey: String?,
    startKey: String?,
    isFirstEmission: Boolean,
    nowMs: Long,
    lastOwnSeekMs: Long,
    graceMs: Long = 1000L,
    sessionAgeMs: Long = Long.MAX_VALUE,
    msSinceLastRestart: Long = Long.MAX_VALUE,
    restartsInWindow: Int = 0,
    settleMs: Long = 2500L,
    minRestartIntervalMs: Long = 2000L,
    maxRestartsInWindow: Int = 3,
): NarrationNavDecision {
    return when {
        !playing && !paused -> NarrationNavDecision.Ignore
        incomingKey == null -> NarrationNavDecision.Ignore
        incomingKey == lastSeenKey -> NarrationNavDecision.Ignore
        isFirstEmission && incomingKey == startKey -> NarrationNavDecision.Ignore
        nowMs - lastOwnSeekMs <= graceMs -> NarrationNavDecision.Ignore
        playing && restartsInWindow >= maxRestartsInWindow -> NarrationNavDecision.StopToIdle
        playing && sessionAgeMs < settleMs -> NarrationNavDecision.Ignore
        playing && msSinceLastRestart < minRestartIntervalMs -> NarrationNavDecision.Ignore
        playing -> NarrationNavDecision.RestartFromHere
        else -> NarrationNavDecision.StopToIdle
    }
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

private fun Locator?.locatorKey(pageCount: Int): String? {
    if (this == null) return null
    val href = href.toString().substringBefore('#')
    val place = locations.position?.toString()
        ?: locations.progression?.let { floor(it * pageCount.coerceAtLeast(1)).toInt().toString() }
        ?: ""
    return "$href|$place"
}

private fun normalizeNarrationHref(href: String): String =
    href.substringBefore('#').trimStart('/')

private fun fileNameOf(href: String): String = normalizeNarrationHref(href).substringAfterLast('/')
