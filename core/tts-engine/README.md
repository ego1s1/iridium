# tts-engine

Android library that synthesizes speech with a vendored native inference
runtime (`libs/sherpa-onnx-static-link-onnxruntime-1.13.8.aar`). It
implements the `SpeechEngine` interface from `:core:tts` on top of the
Kokoro English int8 model pack.

## What it does

- Downloads the voice model archive at runtime (`VoiceDownloader`),
  verifies its SHA-256 against a pinned hash, unpacks the `.tar.bz2`
  with path-traversal guards, and only then installs it
  (`VoiceModelStore`).
- Lazily builds one native synthesis instance from the installed model
  and synthesizes utterances on a background dispatcher, serialized
  behind a mutex (`KokoroSpeechEngine`).
- Reports the Kokoro pack through `availableVoices()` only when the
  model is fully installed on disk.

## What it does not do

- No audio playback. Callers receive PCM samples from
  `SpeechEngine.synthesize()` and decide how to play them.
- No UI. Download progress is exposed as a `StateFlow` for callers to
  render however they like.
- No model bundling. The 103 MB voice archive is never shipped in the
  APK; it is fetched on demand and deleted on request.

Model layout, provenance, and licenses live in `NOTICE.md`.
