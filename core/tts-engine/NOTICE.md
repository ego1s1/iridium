# Third-party notices

This module vendors and downloads the following components. License texts
ship inside the vendored archive and the downloaded model archive.

## Vendored inference runtime

- sherpa-onnx 1.13.8, static-link ONNX Runtime flavour, Apache License 2.0.
- File: `libs/sherpa-onnx-static-link-onnxruntime-1.13.8.aar`
- Provenance: https://github.com/k2-fsa/sherpa-onnx/releases/download/v1.13.8/sherpa-onnx-static-link-onnxruntime-1.13.8.aar
- Size: 38,691,998 bytes
- SHA-256: `b22c3fc1b6a45666d28892bb2f7694beeb77a8362d7ebd77c1a5431ec9435471`

## Downloaded voice model

- Kokoro-82M, English int8 (`kokoro-int8-en-v0_19`), Apache License 2.0.
  The model files include the upstream `LICENSE` and `README.md`.
- Provenance: https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/kokoro-int8-en-v0_19.tar.bz2
- Size: 103,248,205 bytes
- SHA-256: `c9f0dd393615805b0bab050c340834d5e684e732aec91c0e860cd30e982c08bd`

## Embedded grapheme-to-phoneme data

- espeak-ng data is embedded in the sherpa-onnx v1 native library and in
  the model archive (`espeak-ng-data/`). espeak-ng is licensed under
  GPL-3.0. Upstream sources: https://github.com/espeak-ng/espeak-ng

## Archive extraction

- Apache Commons Compress 1.27.1, Apache License 2.0. Resolved from Maven
  Central (see `gradle/libs.versions.toml`), not vendored.
