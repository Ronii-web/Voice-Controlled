#!/usr/bin/env python3
"""
Live laptop voice-system tester (v4 — Whisper base.en INT8 + Silero VAD + 'Roni' Wake Word).
Fixes:
  - Uses OpenAI Whisper base.en INT8 (74M params, trained on 680k hrs incl. Indian English)
  - Removes manual pre-roll duplication (Silero VAD already buffers speech onset!)
  - Supports BOTH:
      1. One breath: "Roni go home", "Roni open YouTube", "Roni scroll down", "Roni click on Settings"
      2. Two steps:  "Roni" -> 8s awake window -> "Go back"
"""
import argparse
import re
import time
from pathlib import Path

import numpy as np
import sherpa_onnx

ASSETS_DIR = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "assets"
VAD_MODEL = ASSETS_DIR / "vad" / "silero_vad.onnx"
MOONSHINE_DIR = ASSETS_DIR / "moonshine-tiny-en-int8"
WHISPER_DIR = Path("/tmp/whisper-base-en/sherpa-onnx-whisper-base.en")

WAKE_WORD_VARIANTS = {
    "roni", "ronnie", "rony", "ronny", "ronni", "rani", "rooney",
    "rouni", "rounik", "ron", "rohini", "roney", "rhoni", "bonnie"
}
STANDALONE_WAKE_VARIANTS = {
    "roni", "ronnie", "rony", "ronny", "ronni", "rani", "rooney",
    "rouni", "rounik", "rohini", "roney", "rhoni"
}

EXACT_RULES = {
    "stop listening": ("STOP_LISTENING", None),
    "go home": ("HOME", None),
    "return home": ("HOME", None),
    "home screen": ("HOME", None),
    "home": ("HOME", None),
    "go back": ("BACK", None),
    "move back": ("BACK", None),
    "step back": ("BACK", None),
    "come back": ("BACK", None),
    "press back": ("BACK", None),
    "back": ("BACK", None),
    "show recent apps": ("RECENTS", None),
    "recent apps": ("RECENTS", None),
    "recents": ("RECENTS", None),
    "swipe left": ("SWIPE_LEFT", None),
    "go left": ("SWIPE_LEFT", None),
    "left": ("SWIPE_LEFT", None),
    "swipe right": ("SWIPE_RIGHT", None),
    "go right": ("SWIPE_RIGHT", None),
    "right": ("SWIPE_RIGHT", None),
    "scroll up": ("SCROLL_UP", None),
    "swipe up": ("SCROLL_UP", None),
    "move up": ("SCROLL_UP", None),
    "up": ("SCROLL_UP", None),
    "scroll down": ("SCROLL_DOWN", None),
    "swipe down": ("SCROLL_DOWN", None),
    "move down": ("SCROLL_DOWN", None),
    "down": ("SCROLL_DOWN", None),
    "increase volume": ("VOLUME_UP", None),
    "volume up": ("VOLUME_UP", None),
    "decrease volume": ("VOLUME_DOWN", None),
    "volume down": ("VOLUME_DOWN", None),
    "mute": ("VOLUME_MUTE", None),
    "lock phone": ("LOCK_SCREEN", None),
    "lock screen": ("LOCK_SCREEN", None),
    "open notifications": ("NOTIFICATIONS", None),
    "notifications": ("NOTIFICATIONS", None),
    "open quick settings": ("QUICK_SETTINGS", None),
    "quick settings": ("QUICK_SETTINGS", None),
    "increase brightness": ("BRIGHTNESS_UP", None),
    "decrease brightness": ("BRIGHTNESS_DOWN", None),
    "next": ("NEXT", None),
    "previous": ("PREVIOUS", None),
}

PREFIX_RULES = [
    ("set brightness to ", "SET_BRIGHTNESS"),
    ("set brightness ", "SET_BRIGHTNESS"),
    ("click on ", "CLICK"),
    ("tap on ", "CLICK"),
    ("press on ", "CLICK"),
    ("click ", "CLICK"),
    ("tap ", "CLICK"),
    ("press ", "CLICK"),
    ("select ", "CLICK"),
    ("open up ", "OPEN"),
    ("open ", "OPEN"),
    ("launch ", "OPEN"),
    ("start ", "OPEN"),
]


def normalize_text(text: str) -> str:
    norm = re.sub(r"[^a-z0-9\s]", " ", text.lower())
    return re.sub(r"\s+", " ", norm).strip()


def extract_after_wake_word(raw_text: str):
    norm = normalize_text(raw_text)
    if not norm:
        return (False, "")

    tokens = norm.split()
    idx = 0
    while idx < len(tokens) and tokens[idx] in ("hey", "hi", "hello", "ok", "okay"):
        idx += 1

    if idx < len(tokens):
        word = tokens[idx]
        if len(tokens) - idx == 1:
            if word in STANDALONE_WAKE_VARIANTS:
                return (True, "")
        else:
            if word in WAKE_WORD_VARIANTS:
                remainder = " ".join(tokens[idx + 1:]).strip()
                return (True, remainder)

    return (False, norm)


def parse_single_clause(clause: str):
    norm = normalize_text(clause)
    for p in ("hey ", "ok ", "okay ", "please ", "can you ", "just "):
        if norm.startswith(p) and len(norm) > len(p):
            norm = norm[len(p):].strip()
    for s in (" please", " now"):
        if norm.endswith(s) and len(norm) > len(s):
            norm = norm[:-len(s)].strip()

    if not norm:
        return None
    if norm in EXACT_RULES:
        return EXACT_RULES[norm]
    for prefix, action in PREFIX_RULES:
        if norm.startswith(prefix):
            target = norm[len(prefix):].strip()
            for f in ("on ", "the "):
                if target.startswith(f) and len(target) > len(f):
                    target = target[len(f):].strip()
            if target:
                return (action, target)
    return ("UNKNOWN", None)


def parse_commands(text: str):
    clauses = [c.strip() for c in re.split(r"[.!?;,]+", text) if c.strip()]
    results = []
    for c in clauses:
        parsed = parse_single_clause(c)
        if parsed is not None:
            results.append((c, parsed[0], parsed[1]))
    return results if results else [(text, "UNKNOWN", None)]


def create_recognizer(engine: str):
    t0 = time.perf_counter()
    if engine == "whisper":
        rec = sherpa_onnx.OfflineRecognizer.from_whisper(
            encoder=str(WHISPER_DIR / "base.en-encoder.int8.onnx"),
            decoder=str(WHISPER_DIR / "base.en-decoder.int8.onnx"),
            tokens=str(WHISPER_DIR / "base.en-tokens.txt"),
            language="en",
            task="transcribe",
            num_threads=4,
            provider="cpu",
            debug=False,
        )
        print(f"[INFO] Whisper base.en INT8 loaded in {(time.perf_counter() - t0)*1000:.0f} ms", flush=True)
        return rec
    else:
        rec = sherpa_onnx.OfflineRecognizer.from_moonshine(
            preprocessor=str(MOONSHINE_DIR / "preprocess.onnx"),
            encoder=str(MOONSHINE_DIR / "encode.int8.onnx"),
            uncached_decoder=str(MOONSHINE_DIR / "uncached_decode.int8.onnx"),
            cached_decoder=str(MOONSHINE_DIR / "cached_decode.int8.onnx"),
            tokens=str(MOONSHINE_DIR / "tokens.txt"),
            num_threads=4,
            provider="cpu",
            debug=False,
        )
        print(f"[INFO] Moonshine tiny INT8 loaded in {(time.perf_counter() - t0)*1000:.0f} ms", flush=True)
        return rec


def create_vad(threshold: float, min_silence: float):
    cfg = sherpa_onnx.VadModelConfig()
    cfg.silero_vad.model = str(VAD_MODEL)
    cfg.silero_vad.threshold = threshold
    cfg.silero_vad.min_silence_duration = min_silence
    cfg.silero_vad.min_speech_duration = 0.10
    cfg.silero_vad.window_size = 512
    cfg.silero_vad.max_speech_duration = 7.0
    cfg.sample_rate = 16000
    cfg.num_threads = 1
    cfg.provider = "cpu"
    return sherpa_onnx.VoiceActivityDetector(cfg, buffer_size_in_seconds=30)


def normalize_segment_for_asr(samples: np.ndarray, target_peak: float = 0.78, max_gain: float = 10.0) -> np.ndarray:
    peak = float(np.max(np.abs(samples))) if len(samples) else 0.0
    if peak < 0.004 or peak >= target_peak:
        return samples
    gain = min(max_gain, max(1.0, target_peak / peak))
    return np.tanh(samples * gain).astype(np.float32)


class SoftVoiceAgc:
    def __init__(self, max_boost: float = 6.0, target_rms: float = 0.14):
        self.max_boost = max_boost
        self.target_rms = target_rms
        self.noise_floor = 0.0025
        self.current_gain = 2.0

    def process(self, samples: np.ndarray) -> np.ndarray:
        raw_rms = float(np.sqrt(np.mean(samples ** 2)))
        if raw_rms < self.noise_floor:
            self.noise_floor = self.noise_floor * 0.85 + raw_rms * 0.15
        elif raw_rms < self.noise_floor * 2.0:
            self.noise_floor = self.noise_floor * 0.992 + raw_rms * 0.008
        self.noise_floor = max(0.0005, min(0.025, self.noise_floor))

        gate = max(0.0016, self.noise_floor * 1.35)
        if raw_rms > gate:
            desired = max(1.0, min(self.max_boost, self.target_rms / raw_rms))
        else:
            desired = min(1.8, self.max_boost)
        alpha = 0.35 if desired > self.current_gain else 0.12
        self.current_gain = self.current_gain * (1.0 - alpha) + desired * alpha
        boosted = samples * self.current_gain
        return np.where(np.abs(boosted) > 0.70, np.tanh(boosted), boosted).astype(np.float32)


def decode_samples(rec, samples: np.ndarray, sample_rate: int = 16000):
    t0 = time.perf_counter()
    stream = rec.create_stream()
    stream.accept_waveform(sample_rate, normalize_segment_for_asr(samples))
    rec.decode_stream(stream)
    text = stream.result.text.strip()
    ms = (time.perf_counter() - t0) * 1000
    return text, ms


def run_live_mic(rec, vad, seconds: int, awake_window_sec: float = 8.0):
    import sounddevice as sd

    sample_rate = 16000
    block_size = 512
    awake_until = 0.0
    agc = SoftVoiceAgc(max_boost=6.0)

    print(f"\n=== WHISPER base.en + SOFT-VOICE AGC + 'RONI' WAKE WORD — LISTENING FOR {seconds if seconds > 0 else '∞'}s ===", flush=True)
    print("Speak SOFTLY / in a normal low voice:", flush=True)
    print("  • 'Roni' -> 'Go home' / 'Scroll down' / 'Open YouTube' / 'Click on Settings' / 'Go back'\n", flush=True)

    start_time = time.time()
    last_bar_time = 0.0

    with sd.InputStream(channels=1, samplerate=sample_rate, dtype="float32", blocksize=block_size) as stream:
        while True:
            now = time.time()
            if seconds > 0 and (now - start_time) >= seconds:
                break
            data, _ = stream.read(block_size)
            samples = agc.process(data[:, 0].copy())
            rms = float(np.sqrt(np.mean(samples ** 2)))

            vad.accept_waveform(samples)
            speech_now = vad.is_speech_detected()

            if now - last_bar_time >= 0.25:
                last_bar_time = now
                bars = int(min(18, rms * 100))
                mode = "AWAKE!" if now < awake_until else "SLEEP "
                status = "SPEECH" if speech_now else "idle  "
                print(
                    f"\r[{mode}] {'#' * bars}{'.' * (18 - bars)} rms={rms:.3f} | {status}  ",
                    end="",
                    flush=True,
                )

            while not vad.empty():
                seg = np.array(vad.front.samples, dtype=np.float32)
                vad.pop()
                dur = len(seg) / sample_rate
                if dur < 0.15:
                    continue

                text, ms = decode_samples(rec, seg, sample_rate)
                if not text:
                    continue

                wake_hit, after_wake = extract_after_wake_word(text)
                is_awake = time.time() < awake_until

                if wake_hit and not after_wake:
                    awake_until = time.time() + awake_window_sec
                    print(f"\n>>> HEARD ({dur:.2f}s -> {ms:.0f} ms): \"{text}\" -> [WAKE WORD 'RONI' ACTIVATED! Listening {awake_window_sec:.0f}s...]\n", flush=True)
                elif wake_hit and after_wake:
                    awake_until = time.time() + awake_window_sec
                    parsed_list = parse_commands(after_wake)
                    print(f"\n>>> HEARD ({dur:.2f}s -> {ms:.0f} ms): \"{text}\" -> [WAKE + COMMAND]", flush=True)
                    for clause, action, target in parsed_list:
                        print(f"    EXECUTE: {action}" + (f" ({target})" if target else "") + f"  [from: '{clause}']", flush=True)
                    print("", flush=True)
                elif is_awake:
                    parsed_list = parse_commands(text)
                    print(f"\n>>> HEARD ({dur:.2f}s -> {ms:.0f} ms): \"{text}\" -> [AWAKE COMMAND]", flush=True)
                    for clause, action, target in parsed_list:
                        print(f"    EXECUTE: {action}" + (f" ({target})" if target else "") + f"  [from: '{clause}']", flush=True)
                    awake_until = 0.0
                    print("    [Returned to sleep — say 'Roni' for next task]\n", flush=True)
                else:
                    print(f"\n>>> IGNORED (no 'Roni' wake word, {ms:.0f} ms): \"{text}\"\n", flush=True)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--engine", choices=["whisper", "moonshine"], default="whisper")
    parser.add_argument("--seconds", type=int, default=30)
    parser.add_argument("--threshold", type=float, default=0.18)
    parser.add_argument("--silence", type=float, default=0.35)
    args = parser.parse_args()

    rec = create_recognizer(args.engine)
    vad = create_vad(args.threshold, args.silence)
    run_live_mic(rec, vad, args.seconds)


if __name__ == "__main__":
    main()
