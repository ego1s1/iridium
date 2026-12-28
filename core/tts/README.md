# core:tts

Pure-Kotlin JVM scaffold for optional on-device read-aloud of EPUB chapters.
It holds the domain types only, with no Android code and no runtime dependencies
beyond JUnit for tests.

Contents:

- `NarrationChapter` and `NarrationSegment`: chapter plain text and the
  speakable units derived from it.
- `NarrationChunker`: splits paragraphs into sentences, merges short ones,
  and caps segments at 600 characters.
- `GeneratedSpeech` and the blocking-per-utterance `SpeechEngine` interface.
  Segment-at-a-time synthesis targets a producer thread.
- `VoicePack`, `EngineKind`, and the curated `VoicePacks` registry,
  including a zero-size platform fallback.
- `NarrationState`, `NarrationEvent`, and the pure `NarrationReducer`
  playback state machine.

Deliberately not present yet:

- No speech engine implementation (platform speech or on-device models).
- No audio playback, buffering, or producer-thread wiring.
- No voice-pack download, verification, or storage.
- No settings, preferences, or UI surface.

Intended next modules: an Android speech-engine adapter, a playback
controller over the reducer, a voice-pack installer, and a settings entry
point that selects a voice. Registry hashes stay null until pack assets
are vendored and verified.
