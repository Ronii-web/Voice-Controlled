#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")" && pwd)"

echo "Downloading Sherpa-ONNX v2.0.4 Android AAR..."
mkdir -p "$ROOT_DIR/app/libs"
curl -fL -o "$ROOT_DIR/app/libs/sherpa-onnx-2.0.4.aar" \
  "https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.4/sherpa-onnx-2.0.4.aar"

echo "Downloading Silero VAD ONNX..."
mkdir -p "$ROOT_DIR/app/src/main/assets/vad"
curl -fL -o "$ROOT_DIR/app/src/main/assets/vad/silero_vad.onnx" \
  "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/silero_vad.onnx"

echo "Downloading Whisper base.en INT8 model..."
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT
curl -fL -o "$TMP_DIR/whisper.tar.bz2" \
  "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-whisper-base.en.tar.bz2"
tar -xjf "$TMP_DIR/whisper.tar.bz2" -C "$TMP_DIR"

mkdir -p "$ROOT_DIR/app/src/main/assets/whisper-base-en"
cp "$TMP_DIR/sherpa-onnx-whisper-base.en/base.en-encoder.int8.onnx" \
   "$TMP_DIR/sherpa-onnx-whisper-base.en/base.en-decoder.int8.onnx" \
   "$TMP_DIR/sherpa-onnx-whisper-base.en/base.en-tokens.txt" \
   "$ROOT_DIR/app/src/main/assets/whisper-base-en/"

echo "Done! All offline speech assets are ready. Build with: gradle assembleDebug"
