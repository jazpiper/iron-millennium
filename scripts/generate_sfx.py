#!/usr/bin/env python3
"""
Iron Millennium — Procedural SFX Synthesizer
Generates 16-bit 44.1kHz mono WAV sound effects using only the Python standard library.
"""

import math
import os
import random
import struct
import wave

SAMPLE_RATE = 44100
OUT_DIR = os.path.join(os.path.dirname(__file__), "..", "assets", "audio", "sfx")
os.makedirs(OUT_DIR, exist_ok=True)


def write_wav(filename: str, samples: list[float]):
    filepath = os.path.join(OUT_DIR, filename)
    with wave.open(filepath, "w") as wav_file:
        wav_file.setnchannels(1)  # Mono
        wav_file.setsampwidth(2)  # 16-bit
        wav_file.setframerate(SAMPLE_RATE)
        raw_data = bytearray()
        for s in samples:
            # Clamp between -1.0 and 1.0
            clamped = max(-1.0, min(1.0, s))
            int_val = int(clamped * 32767.0)
            raw_data.extend(struct.pack("<h", int_val))
        wav_file.writeframes(raw_data)
    print(f"Generated: {filepath} ({len(samples)} samples, {len(samples)/SAMPLE_RATE:.2f}s)")


def gen_red_alert_klaxon():
    """Defcon 1 Red Alert Siren (Wailing between 750Hz and 1100Hz)"""
    duration = 2.0  # 2 seconds
    total_samples = int(SAMPLE_RATE * duration)
    samples = []
    phase = 0.0

    for i in range(total_samples):
        t = i / SAMPLE_RATE
        # 1 Hz wailing frequency modulation
        freq = 850 + 250 * math.sin(2 * math.pi * 1.5 * t)
        phase += 2 * math.pi * freq / SAMPLE_RATE
        # Square-ish sine wave for retro alarm buzzer sound
        val = math.sin(phase)
        buzzer = math.tanh(val * 2.5) * 0.7
        samples.append(buzzer)
    write_wav("alert_klaxon.wav", samples)


def gen_radar_ping():
    """High-pitched submarine/radar sonar ping with exponential decay"""
    duration = 1.5
    total_samples = int(SAMPLE_RATE * duration)
    samples = []
    base_freq = 2400.0

    for i in range(total_samples):
        t = i / SAMPLE_RATE
        envelope = math.exp(-3.5 * t)  # Exponential decay
        val = math.sin(2 * math.pi * base_freq * t) * envelope * 0.8
        samples.append(val)
    write_wav("radar_ping.wav", samples)


def gen_teletype_key():
    """Mechanical teletype/typewriter strike with ink impact snap"""
    duration = 0.12
    total_samples = int(SAMPLE_RATE * duration)
    samples = []

    for i in range(total_samples):
        t = i / SAMPLE_RATE
        noise = (random.random() * 2 - 1) * math.exp(-60 * t)
        click = math.sin(2 * math.pi * 800 * t) * math.exp(-40 * t)
        val = (noise * 0.6 + click * 0.4) * 0.8
        samples.append(val)
    write_wav("teletype_key.wav", samples)


def gen_radio_chirp():
    """Tactical radio start/end beep (Motorola/Harris chirp)"""
    duration = 0.18
    total_samples = int(SAMPLE_RATE * duration)
    samples = []

    for i in range(total_samples):
        t = i / SAMPLE_RATE
        if t < 0.08:
            freq = 1750
        elif t < 0.16:
            freq = 2100
        else:
            freq = 1200
        noise = (random.random() * 2 - 1) * 0.1
        tone = math.sin(2 * math.pi * freq * t) * 0.6
        samples.append(tone + noise)
    write_wav("radio_chirp.wav", samples)


def gen_classified_stamp():
    """Heavy low-frequency wooden stamp thud approving classified orders"""
    duration = 0.45
    total_samples = int(SAMPLE_RATE * duration)
    samples = []

    for i in range(total_samples):
        t = i / SAMPLE_RATE
        # Low thud (75Hz dropping to 40Hz)
        freq = 75 - 35 * (t / duration)
        thud = math.sin(2 * math.pi * freq * t) * math.exp(-12 * t)
        snap = (random.random() * 2 - 1) * math.exp(-80 * t) * 0.5
        samples.append((thud * 0.8 + snap * 0.3))
    write_wav("classified_stamp.wav", samples)


def gen_bunker_ambient():
    """Dark low-frequency ventilation hum with subtle tension rhythm (4-second loop)"""
    duration = 4.0
    total_samples = int(SAMPLE_RATE * duration)
    samples = []

    for i in range(total_samples):
        t = i / SAMPLE_RATE
        # Deep 55Hz rumble + 110Hz harmonic
        rumble = math.sin(2 * math.pi * 55 * t) * 0.35 + math.sin(2 * math.pi * 110 * t) * 0.15
        # Subtle heartbeat pulse every 1 second
        beat_phase = (t % 1.0)
        pulse = math.exp(-15 * beat_phase) * 0.25 if beat_phase < 0.3 else 0.0
        # Air ventilation noise
        air = (random.random() * 2 - 1) * 0.04
        samples.append(rumble + pulse + air)
    write_wav("bunker_ambient.wav", samples)


if __name__ == "__main__":
    print("Synthesizing Iron Millennium procedural SFX pack...")
    gen_red_alert_klaxon()
    gen_radar_ping()
    gen_teletype_key()
    gen_radio_chirp()
    gen_classified_stamp()
    gen_bunker_ambient()
    print("All procedural SFX generated successfully in assets/audio/sfx/")
