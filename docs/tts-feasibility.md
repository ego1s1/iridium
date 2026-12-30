# On-device read-aloud feasibility

Read-aloud turns EPUB text into spoken audio on the phone. The feature is optional and off by default. This document records the feasibility verdict, the model shortlist, and the build order. Numbers carry a label. Measured means read from a primary file listing, paper, or a named-device benchmark. Claimed means a vendor or author assertion. Unknown means no primary source was found.

## Verdict

Build it in three tiers.

1. System speech ships first. It needs no download and no bundled size. It works as the instant path and as the fallback when a neural voice is missing.
2. A downloadable fast voice is the default neural tier. The voice must synthesize faster than real time on low-end phones. RTF below 1.0 is a hard requirement for gapless streaming.
3. A quality voice is opt-in. It downloads on request and runs only after a device speed check passes. Kokoro-class models measured at or below real time on mid-range phones. They stall as streaming voices.

Whole-book audio rendering is a later, separate unit. It renders chapter by chapter in the background while charging. It is not part of the first read-aloud release.

## Why the obvious quality pick is not the default

Kokoro-82M has the cleanest license in its class, Apache-2.0, and 28 English voices [measured, model card and sherpa speaker map]. Measured Android synthesis speed tells a different story. On a Galaxy S10 class device, sherpa-onnx at 4 threads measured RTF 1.133 for the English v0.19 build and RTF 2.423 for the int8 multi-language build [measured, VoicePing offline TTS evaluation]. A Fold3 and an S24 measured RTF about 1.04 to 1.06 [measured, Rok Retar benchmark]. RTF above 1.0 means synthesis takes longer than the audio it produces. The playback buffer drains and stays drained. Gaps appear mid-chapter. A nicer voice that stalls is a worse product than a plainer voice that does not. The limiter is single-core CPU speed at 24 kHz output.

Piper-class voices measure far faster on the same hardware. RTF 0.076 to 0.077 on the S10 class device [measured, VoicePing]. RTF 0.29 to 0.33 on a Snapdragon 685 budget phone [claimed, device author report]. The producer stays ahead of playback with room to spare.

## Model shortlist

All candidates run through sherpa-onnx. The wrapper owns the text frontend, phonemization, and session setup. Direct ONNX Runtime means owning that glue per model family. Start with the wrapper.

| Slot | Model | Size on device | License | Android speed | Quality evidence |
| --- | --- | --- | --- | --- | --- |
| Fast default | Piper int8, commercial-safe voice | 21.1 MB tarball [measured, sherpa release listing] | Per voice. See traps below | RTF 0.076 to 0.33 [measured, claimed] | No MOS found [unknown] |
| Fast default, alternate | Kitten Nano 0.8 int8 | 27.6 MB all-in [measured, HF file sizes summed] | Apache-2.0 per repo tag [measured] | RTF 0.387 for the older v0.2 fp16 build [measured]. Current build unknown | No MOS found [unknown] |
| Quality, opt-in | Kokoro-82M v1.0 int8 | About 142 MB all-in by summed release files [measured]. Exports vary, 83 to 142 MB [claimed, measured] | Apache-2.0 [measured] | RTF 1.04 to 2.42 [measured] | No MOS on card [unknown]. Arena placement above Piper class [claimed] |
| Quality watchlist | Pocket TTS, sherpa int8 | 198 MB extracted with encoder, about 125 MB synthesis-only [measured, sherpa file listing summed] | CC BY 4.0 for gated weights [measured]. Per-voice terms unchecked | Unknown on Android [unknown]. About 6x real time claimed on a laptop [claimed] | Strongest vendor human test in class, ELO 2016 ± 25 [measured by vendor, not independent] |
| Excluded | MMS-TTS | 145 MB checkpoint [measured, HF listing] | CC BY-NC 4.0 [measured]. No commercial use | Unknown [unknown] | Unknown [unknown] |
| Excluded | F5-TTS, Chatterbox, Parler-TTS | 335M params and up, GB-scale weights [measured, claimed] | F5 weights CC-BY-NC [measured] | Not faster than real time on CPU [claimed] | Strong, and irrelevant at this size |

Supertonic 3 also ships through sherpa-onnx at about 145 MB int8 [measured, rehost listing]. Its OpenRAIL-M weights carry use restrictions, including marking machine-generated audio [measured, license file]. That duty needs review before any use in a plain read-aloud feature. It stays off the shortlist until then.

### License traps in the fast tier

Piper splits rights three ways. The original engine was MIT. The maintained fork engine is GPL-3.0-or-later [measured, licensing docs]. Each voice inherits rights from its training data. The popular lessac voice trains on recordings limited to research use [measured]. It is not a safe ship default. The commercial-use list names clean English voices, including ljspeech and kristin on public-domain data [measured]. Ship the voice card with the voice. Re-check the exact revision downloaded, because voices were retrained under the same filenames.

The sherpa-onnx version fork decides the phonemizer question. Version 1 bundles espeak-ng inside the library. That path is GPL-3.0-or-later [measured]. Version 2 removes it to stay Apache-2.0 clean [measured]. Version 2 then needs a lexicon or an external phonemizer. Lexicon mode silently skips words that are missing from the lexicon [measured, sherpa FAQ]. Book text is full of names and invented words. Skipped words corrupt narration audibly. No configuration is Apache-clean, word-perfect, and zero-effort at once. Pick which constraint to relax before integration, and prove the pick on a proper-noun-heavy chapter.

## Android platform shape

Live narration uses AudioTrack streaming, not a player pipeline. One thread synthesizes the next segment while AudioTrack plays the current one. A bounded queue absorbs jitter. `flush()` is the seek primitive. `setPlaybackParams` can change speed at playback time, but model speed sounds better because prosody regenerates [inferred]. Media3 fits rendered chapter files. A Media3 playlist of finished files gives seek across chapters. A live synthesizing data source fights backward seek, because forward-only synthesis cannot replay audio that does not exist yet. Skip the live pipe.

Screen-off playback needs a foreground service of type `mediaPlayback`. Target SDK 36 needs the declaration in the manifest, the type permission, and the type passed at runtime through `ServiceCompat.startForeground`. Audio focus needs a manual listener on the AudioTrack path. Pause on loss and on headphone removal. Request `POST_NOTIFICATIONS` at the first play tap. Never block playback when the user denies it.

One sherpa-onnx defect shapes the API. Native code splits text by sentence and calls back per sentence. Reports describe aborts on Android when the callback is a Kotlin lambda, tied to invokedynamic compilation [claimed, upstream issues]. The safe shape calls plain `generate()` once per segment from app code. The scaffold interface in `:core:tts` already takes that shape. Segment splitting stays in app code, where seek granularity is under app control.

System speech is the fallback, not the product. It costs nothing and measured RTF 0.058 on the S10 class device, the fastest result in that benchmark [measured]. Voice quality, language coverage, and rate behavior vary by OEM engine [measured, platform API]. Some engines synthesize over the network for some voices. `onRangeStart` can drive word highlighting only when the engine supplies range timing. Treat highlight sync as best effort. Pause does not exist in system speech. Stop discards the queue, so resume re-speaks the current segment. Segment granularity makes that acceptable.

## Whole-book rendering math

A 100,000-word book at 155 words per minute runs 10.75 hours. That pace is a convention [estimated]. Storage for that book:

| Format | Per hour | Whole book |
| --- | --- | --- |
| WAV, 16 kHz mono | 115.2 MB | 1,239 MB |
| WAV, 24 kHz mono | 172.8 MB | 1,858 MB |
| Opus or AAC, 48 kbps mono | 21.6 MB | 232 MB |

All rows computed from the stated rates. One whole-book WAV also breaks chapter seek. Render per chapter.

Synthesis time for the same book, from measured RTF values. Piper on S10-class hardware at RTF 0.077 needs 0.83 hours of burst synthesis. Piper on Snapdragon 685 class hardware at RTF 0.31 needs 3.33 hours. Sustained multi-hour inference hits thermal limits that short benchmarks never reach, so apply a derating [estimated]. The honest planning band is 1.5 to 4 hours per 100,000-word book on a mid-range phone. Kokoro at RTF 1.05 to 2.42 needs 11 to 26 hours. That is not a feature users wait on casually.

Render through WorkManager, one idempotent job per chapter. Constraints are `batteryNotLow` and `storageNotLow`. Charging is a user choice, on by default for whole-book jobs. Poll thermal status between segments. Return a retry when throttling reaches moderate or worse. Encode to AAC or Opus at 48 kbps mono. The platform guarantees an AAC encoder path. It does not guarantee MP3 encoding.

## Store constraints

Google Play allows a 500 MB base download [measured, App Bundle FAQ]. The static sherpa-onnx library contributes about 8 to 10 MB compressed per device ABI [measured]. One bundled int8 Piper voice adds about 21 MB [measured]. Bundling fp32 Kokoro at about 320 MB [measured] would press the limit, so quality voices download at runtime. Pin SHA-256 for every model artifact. The upstream release ships a checksum file [measured]. Verify after download. Resume interrupted downloads through WorkManager. Declare the `mediaPlayback` service type in Play Console.

F-Droid adds three costs. It builds apps from source, so the sherpa-onnx AAR needs a build recipe or acceptance as a prebuilt free binary. Voice assets under non-commercial terms earn the Non-Free Assets anti-feature. Runtime voice downloads need clear user consent. The GPL phonemizer path is shippable on F-Droid but sets license duties for the binary. Decide the phonemizer posture with both stores in view.

## Fit with the existing app

The narration text source already exists. `ChapterIndexer` in core/data opens the book through `EpubSourceFactory` and the JVM engine, reads spine-ordered chapter bytes, and converts HTML to plain text through `HtmlText`. Paragraph breaks survive as line breaks. Narration reuses that pipeline and splits paragraphs into segments. It does not reuse the search index rows. Those rows are built lazily, can be absent at first play, and clip long chapters.

Two integration risks dominate. First, the display pipeline and the extraction pipeline use different href forms. The reader already carries a locator translation with a filename-matching fallback that collides when two chapters share a filename [measured in source]. Narration must drive page turns through the existing position tracker and respect its echo-suppression windows. Second, extraction must stay behind first paint. The reader defers book-wide parsing until after the first page renders, because competing with the WebView caused multi-second black screens [measured in source]. Narration startup follows the same sequencing. Books the JVM engine cannot open disable narration instead of crashing, even when the display toolkit opened them fine.

Voice settings follow the existing reader-preferences pattern. One model field, one DataStore key, one read line, one write line, one switch in the settings sheet. Rate and pitch are cosmetic edits in the existing controller terms, so they never trigger a page resubmit.

## Shape skipped, and why

Two shapes were considered for the scaffold. A feature module pair, api plus impl, matches the reader feature layout but forces Android types into the domain from day one. A pure JVM core module keeps chunking, the state machine, and the voice registry testable with plain JUnit and zero dependencies. The second shape won. The Android engine implementations land later behind the `SpeechEngine` interface, in the reader feature for the foreground-only first release.

## Build order

Each unit ends in a check. Do not advance on a red unit.

1. Domain scaffold. `:core:tts` with segments, chunker, reducer, voice registry, and the engine interface. Check: unit tests green.
2. System speech engine. Android implementation of `SpeechEngine` over the platform API, foreground only, wired to the reader play and pause actions. Check: emulator flow speaks a chapter, pause and resume work, back navigation stops audio.
3. Settings toggle. `readAloudEnabled`, rate, and voice fields through the datastore pattern above. Check: toggle persists across restart, defaults off.
4. Narration text source. Spine extraction into segments in core/data, page sync through the position tracker. Check: narration follows page turns on a multi-chapter book, sync loss degrades to audio-only instead of wrong pages.
5. Sherpa-onnx bake-off. One fast voice and Kokoro on the lowest-end target device. Measure median RTF with spread at fixed thread count on EPUB-realistic prose with names, numbers, and dialogue. Run a blind listen against system speech. Check: the default voice decision is recorded with device, thread count, and limiter attached. No default ships on laptop numbers.
6. Voice download flow. Runtime download with checksum verification and license display per voice. Check: corrupt download is rejected, airplane-mode play still works for installed voices.
7. Screen-off playback. `mediaPlayback` foreground service, audio focus, noisy receiver. Check: screen-off listening for ten minutes, phone-call interruption pauses and does not resume into a second voice.
8. Whole-book rendering. Per-chapter WorkManager jobs, thermal policy, AAC or Opus output. Check: a short book renders while charging, an interrupted render resumes at chapter granularity.

## Implementation note

The first neural voice wired is Kokoro-82M int8, downloaded at runtime as an opt-in in settings. The English v0.19 int8 package is 103,248,205 bytes with SHA-256 `c9f0dd393615805b0bab050c340834d5e684e732aec91c0e860cd30e982c08bd` [measured]. It runs through a vendored sherpa-onnx 1.13.8 static AAR in `:core:tts-engine`. Version 1 keeps the phonemizer inside the library, so rare words in book text get pronounced. The cost is license posture. The native library embeds GPL-3.0 phonemizer code. Notices live in `core/tts-engine/NOTICE.md`. The alternative, version 2 with a lexicon only, drops unknown words from the audio. That trade is explicit, not accidental.

Kokoro stays opt-in for the speed reason given above. Live Kokoro narration can gap on mid-range phones. The gate is the unit 5 device bake-off. Until that passes on a target device, playback with this voice is a user-chosen quality trade, not the silent default.

## Open decisions

- Phonemizer posture. Bundled GPL, external GPL phonemizer, or lexicon mode with skipped-word risk. Decide in unit 5 with a proper-noun test chapter.
- Fast default voice. Piper int8 on a commercial-safe voice, or Kitten Nano int8. Decide in unit 5. Speed is proven for Piper and promising but unproven for the current Kitten build.
- Kokoro gating. Device capability check at download time, or a per-device RTF probe at first run. The probe is more honest and costs one short synthesis.
- Highlight sync. Sentence-level page sync ships first. Word highlighting waits for evidence that target engines supply range timing.
