#!/usr/bin/env python3
"""Generate 6 original 48 kHz mono PCM16 WAV sound cues for Knowledge Explorer.
Pure Python standard library; zero third-party samples or network calls.
"""
import math
import random
import struct
import wave
from pathlib import Path

RAW = Path(__file__).resolve().parents[1] / "app/src/main/res/raw"
RATE = 48000


def render_cue(name, *layers):
    rng = random.Random("knowledge/" + name)
    buf = [0.0] * RATE
    end = 0
    for delay_ms, duration_ms, start_hz, end_hz, gain, voice in layers:
        count = max(1, round(duration_ms * RATE / 1000))
        offset = round(delay_ms * RATE / 1000)
        end = max(end, offset + count)
        phase = 0.0
        for n in range(count):
            t = n / count
            hz = start_hz * (end_hz / start_hz) ** t
            phase += math.tau * hz / RATE
            attack = min(1.0, t * (10.0 if voice == "soft" else 48.0))
            env = attack * (math.sin(math.pi * 0.5 * (1.0 - t)) ** 2)
            v = math.sin(phase)
            if voice == "bell":
                v += 0.34 * math.sin(2.004 * phase) + 0.16 * math.sin(3.01 * phase)
                env *= math.exp(-2.3 * t)
            elif voice == "wood":
                v += 0.45 * math.sin(2.71 * phase) + 0.14 * math.sin(4.15 * phase)
                env *= math.exp(-3.4 * t)
            elif voice == "chime":
                v += 0.28 * math.sin(2.0 * phase) + 0.12 * math.sin(4.0 * phase)
                env *= math.exp(-1.9 * t)
            elif voice == "soft":
                v += 0.18 * math.sin(2.0 * phase)
            elif voice == "spark":
                v += 0.25 * math.sin(3.0 * phase) + 0.08 * rng.uniform(-1.0, 1.0)
                env *= math.exp(-3.0 * t)
            buf[offset + n] += gain * env * v
    out = buf[:end]
    peak = max(abs(x) for x in out) or 1.0
    rms = math.sqrt(sum(x * x for x in out) / end) or 1.0
    scale = min(22000.0 / peak, 4200.0 / rms)
    samples = [max(-32767, min(32767, round(x * scale))) for x in out]
    RAW.mkdir(parents=True, exist_ok=True)
    target = RAW / f"cue_{name}.wav"
    with wave.open(str(target), "wb") as track:
        track.setparams((1, 2, RATE, 0, "NONE", "not compressed"))
        track.writeframes(struct.pack(f"<{end}h", *samples))
    print(f"WROTE {target.name} ({end / RATE * 1000:.0f} ms)")


if __name__ == "__main__":
    # Card reveal: warm ascending chime
    render_cue(
        "reveal",
        (0, 150, 523.25, 523.25, 0.75, "soft"),
        (65, 210, 659.25, 659.25, 0.85, "bell"),
        (135, 260, 783.99, 783.99, 0.70, "chime"),
    )
    # Bookmark toggle: crisp light pop
    render_cue(
        "bookmark",
        (0, 95, 660.0, 880.0, 0.85, "bell"),
        (48, 125, 987.77, 987.77, 0.65, "soft"),
    )
    # Badge / Wonder stamp unlocked: bright sparkle triad
    render_cue(
        "badge",
        (0, 170, 587.33, 587.33, 0.80, "chime"),
        (75, 185, 739.99, 739.99, 0.85, "chime"),
        (150, 290, 880.0, 880.0, 0.90, "bell"),
        (210, 260, 1174.66, 1174.66, 0.55, "spark"),
    )
    # Board piece step: gentle wooden knock
    render_cue(
        "step",
        (0, 82, 340.0, 250.0, 0.95, "wood"),
        (36, 56, 520.0, 460.0, 0.35, "soft"),
    )
    # Explorer coin reward: twin brass chime
    render_cue(
        "coin",
        (0, 145, 987.77, 987.77, 0.80, "bell"),
        (68, 210, 1479.98, 1479.98, 0.88, "chime"),
    )
    # Round / Expedition victory: uplifting 4-note fanfare
    render_cue(
        "victory",
        (0, 160, 523.25, 523.25, 0.78, "bell"),
        (90, 160, 659.25, 659.25, 0.82, "bell"),
        (180, 175, 783.99, 783.99, 0.86, "chime"),
        (275, 360, 1046.50, 1046.50, 0.95, "chime"),
    )
