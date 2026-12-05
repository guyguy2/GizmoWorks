#!/usr/bin/env python3
"""
Deterministic 22050 Hz 16-bit mono PCM WAV synthesizer for Gizmo Works.
1990s Amiga Paula / 16-bit tinker workshop mechanical foley & chiptune music:
- 24 SFX in app/src/main/assets/sfx/ peak-normalized to -0.7 dB.
- 2 seamless periodic loops (motor_hum_loop.wav, fan_whir_loop.wav) peak-normalized to -4.0 dB.
- 3 original music tracks (title_theme.wav, workshop_theme.wav, sim_run_theme.wav) peak-normalized to -6.0 dB.
"""

from __future__ import annotations

import os
import wave
import numpy as np
from scipy import signal

SR = 22050
SFX_PEAK = 10.0 ** (-0.7 / 20.0)   # ~0.9226 (-0.7 dB)
LOOP_PEAK = 10.0 ** (-4.0 / 20.0)  # ~0.6310 (-4.0 dB)
BGM_PEAK = 10.0 ** (-6.0 / 20.0)   # ~0.5012 (-6.0 dB)

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SFX_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sfx")
MUSIC_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "music")


def t_axis(dur_sec: float) -> np.ndarray:
    n = int(round(dur_sec * SR))
    return np.arange(n, dtype=np.float64) / SR


def lowpass(x: np.ndarray, cutoff_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    c = max(20.0, min(cutoff_hz, nyq - 50.0)) / nyq
    sos = signal.butter(order, c, btype="lowpass", output="sos")
    return signal.sosfilt(sos, x)


def highpass(x: np.ndarray, cutoff_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    c = max(20.0, min(cutoff_hz, nyq - 50.0)) / nyq
    sos = signal.butter(order, c, btype="highpass", output="sos")
    return signal.sosfilt(sos, x)


def bandpass(x: np.ndarray, lo_hz: float, hi_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    lo = max(20.0, min(lo_hz, nyq - 150.0)) / nyq
    hi = max(lo + 0.005, min(hi_hz, nyq - 50.0) / nyq)
    sos = signal.butter(order, [lo, hi], btype="bandpass", output="sos")
    return signal.sosfilt(sos, x)


def sine_sweep(f_start: float, f_end: float, dur_sec: float, exp_curve: bool = True) -> np.ndarray:
    t = t_axis(dur_sec)
    u = t / max(dur_sec, 1e-6)
    freq = f_start * ((f_end / f_start) ** u) if exp_curve else (f_start + (f_end - f_start) * u)
    phase = 2.0 * np.pi * np.cumsum(freq) / SR
    return np.sin(phase)


def pulse_wave(freq: float, dur_sec: float, duty: float = 0.25) -> np.ndarray:
    t = t_axis(dur_sec)
    phase = (t * freq) % 1.0
    return np.where(phase < duty, 1.0, -1.0)


def pulse_sweep(
    f_start: float,
    f_end: float,
    dur_sec: float,
    duty: float = 0.25,
    exp_curve: bool = True,
) -> np.ndarray:
    t = t_axis(dur_sec)
    u = t / max(dur_sec, 1e-6)
    freq = f_start * ((f_end / f_start) ** u) if exp_curve else (f_start + (f_end - f_start) * u)
    phase = np.cumsum(freq / SR) % 1.0
    return np.where(phase < duty, 1.0, -1.0)


def triangle_wave(freq: float, dur_sec: float) -> np.ndarray:
    t = t_axis(dur_sec)
    return 2.0 * np.abs(2.0 * ((t * freq) % 1.0) - 1.0) - 1.0


def chip_noise(dur_sec: float, step_div: int = 6, seed: int = 1993) -> np.ndarray:
    n = int(round(dur_sec * SR))
    if n <= 0:
        return np.zeros(0, dtype=np.float64)
    rng = np.random.default_rng(seed)
    div = max(1, int(step_div))
    m = (n + div - 1) // div
    raw = np.where(rng.random(m) >= 0.5, 1.0, -1.0)
    return np.repeat(raw, div)[:n]


def env_ad(n: int, attack_sec: float, decay_power: float = 1.6) -> np.ndarray:
    if n <= 0:
        return np.zeros(0, dtype=np.float64)
    a = max(1, int(round(attack_sec * SR)))
    a = min(a, n)
    out = np.ones(n, dtype=np.float64)
    out[:a] = np.linspace(0.0, 1.0, a, endpoint=False)
    if n > a:
        rem = np.linspace(1.0, 0.0, n - a)
        out[a:] = rem ** decay_power
    return out


def apply_env(x: np.ndarray, attack_sec: float, decay_power: float = 1.6) -> np.ndarray:
    return x * env_ad(len(x), attack_sec, decay_power)


def write_wav(path: str, samples: np.ndarray, target_peak: float) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    x = np.nan_to_num(samples, nan=0.0, posinf=0.0, neginf=0.0).astype(np.float64)
    x = x - np.mean(x)
    peak = float(np.max(np.abs(x)))
    if peak > 1e-9:
        x = x * (target_peak / peak)
    pcm = np.clip(np.round(x * 32767.0), -32768, 32767).astype(np.int16)
    with wave.open(path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        wf.writeframes(pcm.tobytes())


def render_note(freq: float, dur_sec: float, duty: float = 0.25, wave_type: str = "pulse") -> np.ndarray:
    n = int(round(dur_sec * SR))
    if freq <= 0.0 or n <= 0:
        return np.zeros(max(0, n), dtype=np.float64)
    if wave_type == "tri":
        raw = triangle_wave(freq, dur_sec)
    elif wave_type == "sine":
        raw = np.sin(2.0 * np.pi * freq * t_axis(dur_sec))
    else:
        raw = pulse_wave(freq, dur_sec, duty)
    env = env_ad(n, 0.006, 1.25)
    fade = min(n, int(round(0.015 * SR)))
    if fade > 1:
        env[-fade:] *= np.linspace(1.0, 0.0, fade)
    return raw[:n] * env


def sequence_notes(events: list[tuple[float, float, float]], wave_type: str = "pulse", duty: float = 0.25) -> np.ndarray:
    if not events:
        return np.zeros(0, dtype=np.float64)
    total_sec = max(s + d for s, d, _ in events)
    buf = np.zeros(int(round(total_sec * SR)), dtype=np.float64)
    for start_sec, dur_sec, freq in events:
        if freq <= 0.0:
            continue
        note = render_note(freq, dur_sec, duty=duty, wave_type=wave_type)
        idx = int(round(start_sec * SR))
        end = min(len(buf), idx + len(note))
        if end > idx:
            buf[idx:end] += note[: end - idx]
    return buf


# ---------------------------------------------------------------------------
# 24 Workshop SFX (-0.7 dB peak) + 2 Seamless Loops (-4.0 dB peak)
# ---------------------------------------------------------------------------

def generate_sfx_and_loops() -> None:
    def sfx(name: str, samples: np.ndarray) -> None:
        write_wav(os.path.join(SFX_DIR, f"{name}.wav"), samples, SFX_PEAK)

    # 1. part_pickup
    s = apply_env(sine_sweep(340.0, 620.0, 0.075), 0.004, 1.5)
    sfx("part_pickup", s)

    # 2. part_snap
    s = apply_env(sine_sweep(580.0, 220.0, 0.085) * 0.7 + bandpass(chip_noise(0.085, 4, 11), 800, 3200) * 0.4, 0.002, 2.2)
    sfx("part_snap", s)

    # 3. part_rotate
    s = apply_env(pulse_sweep(440.0, 560.0, 0.055, 0.35), 0.003, 2.0)
    sfx("part_rotate", lowpass(s, 3600))

    # 4. part_delete
    s = apply_env(sine_sweep(380.0, 140.0, 0.11), 0.004, 1.7)
    sfx("part_delete", s)

    # 5. wire_connect
    s = sequence_notes([(0.0, 0.06, 523.25), (0.045, 0.09, 783.99)], "pulse", 0.3)
    sfx("wire_connect", lowpass(s, 4200))

    # 6. lever_play
    s = sequence_notes([(0.0, 0.07, 293.66), (0.06, 0.11, 587.33)], "pulse", 0.35)
    sfx("lever_play", lowpass(s, 4500))

    # 7. lever_stop
    s = sequence_notes([(0.0, 0.07, 440.0), (0.06, 0.11, 220.0)], "pulse", 0.35)
    sfx("lever_stop", lowpass(s, 3600))

    # 8. bounce_tennis
    s = apply_env(sine_sweep(520.0, 290.0, 0.095), 0.003, 1.8)
    sfx("bounce_tennis", s)

    # 9. bounce_basket
    s = apply_env(sine_sweep(260.0, 125.0, 0.12), 0.003, 1.6)
    sfx("bounce_basket", s)

    # 10. thud_bowling
    s = apply_env(sine_sweep(145.0, 48.0, 0.16) * 0.9 + lowpass(chip_noise(0.16, 8, 22), 550) * 0.45, 0.002, 2.1)
    sfx("thud_bowling", s)

    # 11. trampoline_boing
    t = t_axis(0.26)
    f = 220.0 + 180.0 * np.sin(2.0 * np.pi * 16.0 * t) * np.exp(-5.0 * t) + 210.0 * t
    s = apply_env(np.sin(2.0 * np.pi * np.cumsum(f) / SR), 0.004, 1.4)
    sfx("trampoline_boing", s)

    # 12. domino_clack
    s = apply_env(bandpass(chip_noise(0.065, 2, 33), 1200, 4500), 0.001, 2.8) + apply_env(sine_sweep(980.0, 420.0, 0.065) * 0.4, 0.001, 2.6)
    sfx("domino_clack", s)

    # 13. crate_shatter
    s = apply_env(bandpass(chip_noise(0.28, 3, 44), 450, 3800) * 0.8 + sine_sweep(210.0, 65.0, 0.28) * 0.6, 0.002, 1.7)
    sfx("crate_shatter", s)

    # 14. balloon_pop
    s = apply_env(highpass(chip_noise(0.12, 2, 55), 600) * 0.85 + sine_sweep(420.0, 80.0, 0.12) * 0.7, 0.001, 2.5)
    sfx("balloon_pop", s)

    # 15. scissors_snip
    s = apply_env(bandpass(chip_noise(0.095, 1, 66), 2400, 6800), 0.001, 2.5) + apply_env(sine_sweep(1900.0, 900.0, 0.095) * 0.35, 0.001, 2.6)
    sfx("scissors_snip", s)

    # 16. glove_boing
    t = t_axis(0.22)
    f = 180.0 + 260.0 * np.exp(-8.0 * t) + 120.0 * np.sin(2.0 * np.pi * 22.0 * t)
    s = apply_env(np.sin(2.0 * np.pi * np.cumsum(f) / SR), 0.002, 1.5)
    sfx("glove_boing", s)

    # 17. bellows_puff
    s = apply_env(bandpass(chip_noise(0.22, 2, 77), 350, 2200), 0.015, 1.4)
    sfx("bellows_puff", s)

    # 18. switch_click
    s = apply_env(bandpass(chip_noise(0.055, 2, 88), 1600, 5400) + sine_sweep(1200.0, 650.0, 0.055) * 0.5, 0.001, 3.0)
    sfx("switch_click", s)

    # 19. lamp_buzz_on
    t = t_axis(0.18)
    s = apply_env(np.sin(2.0 * np.pi * 120.0 * t) * 0.4 + pulse_wave(240.0, 0.18, 0.2) * 0.2 + sine_sweep(540.0, 880.0, 0.18) * 0.5, 0.01, 1.5)
    sfx("lamp_buzz_on", lowpass(s, 3200))

    # 20. fuse_spark
    s = apply_env(highpass(chip_noise(0.18, 1, 99), 2200), 0.004, 1.4)
    sfx("fuse_spark", s)

    # 21. rocket_whoosh
    s = apply_env(bandpass(chip_noise(0.38, 2, 101), 400, 3200) * 0.8 + sine_sweep(190.0, 620.0, 0.38) * 0.45, 0.025, 1.2)
    sfx("rocket_whoosh", s)

    # 22. goal_swish
    s = apply_env(bandpass(chip_noise(0.24, 2, 112), 1400, 5200) * 0.65 + sequence_notes([(0.0, 0.12, 587.33), (0.08, 0.16, 880.0)], "sine") * 0.55, 0.01, 1.3)
    sfx("goal_swish", s)

    # 23. puzzle_solved (bright 4-note workshop fanfare)
    s = sequence_notes(
        [(0.0, 0.12, 523.25), (0.10, 0.12, 659.25), (0.20, 0.12, 783.99), (0.30, 0.36, 1046.50)],
        "pulse",
        0.30,
    ) + sequence_notes(
        [(0.0, 0.12, 261.63), (0.20, 0.12, 392.00), (0.30, 0.36, 523.25)],
        "tri",
    ) * 0.6
    sfx("puzzle_solved", lowpass(s, 5200))

    # 24. ui_click
    s = apply_env(sine_sweep(780.0, 520.0, 0.045), 0.002, 2.2)
    sfx("ui_click", s)

    # Loop 1: motor_hum_loop.wav (exact integer cycles for click-free loop, -4.0 dB peak)
    # 1.000 s at 110 Hz / 220 Hz -> integer cycles in 22050 samples (exact 22050 = 1s)
    t_loop = np.arange(SR, dtype=np.float64) / SR
    motor = (
        np.sin(2.0 * np.pi * 110.0 * t_loop) * 0.65
        + np.sin(2.0 * np.pi * 220.0 * t_loop) * 0.28
        + np.sin(2.0 * np.pi * 330.0 * t_loop) * 0.12
    )
    write_wav(os.path.join(SFX_DIR, "motor_hum_loop.wav"), motor, LOOP_PEAK)

    # Loop 2: fan_whir_loop.wav (smooth cross-faded 1.0s breeze loop, -4.0 dB peak)
    raw_wind = bandpass(chip_noise(1.0, 2, 202), 280.0, 1450.0)
    # Crossfade edges for seamless looping
    xf = int(0.1 * SR)
    alpha = np.linspace(0.0, 1.0, xf)
    wind = raw_wind.copy()
    wind[:xf] = raw_wind[:xf] * alpha + raw_wind[-xf:] * (1.0 - alpha)
    wind += np.sin(2.0 * np.pi * 64.0 * t_loop) * 0.12
    write_wav(os.path.join(SFX_DIR, "fan_whir_loop.wav"), wind, LOOP_PEAK)


# ---------------------------------------------------------------------------
# 3 Original 16-Bit Workshop Music Tracks (-6.0 dB peak)
# ---------------------------------------------------------------------------

def mix_tracks(a: np.ndarray, b: np.ndarray) -> np.ndarray:
    n = max(len(a), len(b))
    out = np.zeros(n, dtype=np.float64)
    out[:len(a)] += a
    out[:len(b)] += b
    return out


def generate_music() -> None:
    def midi(m: int) -> float:
        return 440.0 * (2.0 ** ((m - 69) / 12.0))

    # 1. title_theme.wav - playful clockwork workshop harpsichord theme (8 bars, 120 BPM)
    beat = 0.50
    lead_seq = [
        72, 76, 79, 76, 77, 81, 79, 74,
        72, 76, 79, 84, 83, 81, 79, 74,
        76, 79, 84, 81, 79, 77, 76, 74,
        72, 74, 76, 79, 76, 74, 72, 0,
    ]
    bass_seq = [
        48, 55, 52, 55, 53, 57, 55, 50,
        48, 55, 52, 55, 55, 53, 50, 55,
        48, 55, 52, 57, 55, 53, 52, 50,
        48, 50, 52, 55, 55, 50, 48, 48,
    ]
    ev_lead = [(i * beat * 0.5, beat * 0.45, midi(m) if m > 0 else 0.0) for i, m in enumerate(lead_seq)]
    ev_bass = [(i * beat * 0.5, beat * 0.48, midi(m)) for i, m in enumerate(bass_seq)]
    title_mix = lowpass(mix_tracks(sequence_notes(ev_lead, "pulse", 0.25) * 0.65, sequence_notes(ev_bass, "tri") * 0.55), 4800)
    write_wav(os.path.join(MUSIC_DIR, "title_theme.wav"), title_mix, BGM_PEAK)

    # 2. workshop_theme.wav - calm inquisitive blueprint tinkering groove (104 BPM)
    step = 60.0 / 104.0 / 2.0
    mel_w = [
        69, 0, 72, 76, 74, 0, 72, 69,
        67, 0, 71, 74, 72, 0, 71, 67,
        69, 72, 76, 79, 76, 74, 72, 0,
        67, 71, 74, 76, 74, 71, 69, 0,
    ]
    bas_w = [
        45, 52, 45, 52, 48, 55, 48, 55,
        43, 50, 43, 50, 48, 55, 47, 55,
        45, 52, 45, 52, 48, 55, 48, 55,
        43, 50, 43, 50, 45, 52, 45, 45,
    ]
    ev_mw = [(i * step, step * 0.85, midi(m) if m > 0 else 0.0) for i, m in enumerate(mel_w)]
    ev_bw = [(i * step, step * 0.90, midi(m)) for i, m in enumerate(bas_w)]
    ws_mix = lowpass(mix_tracks(sequence_notes(ev_mw, "pulse", 0.20) * 0.52, sequence_notes(ev_bw, "tri") * 0.60), 3800)
    write_wav(os.path.join(MUSIC_DIR, "workshop_theme.wav"), ws_mix, BGM_PEAK)

    # 3. sim_run_theme.wav - upbeat kinetic contraption-in-motion march (136 BPM)
    step_s = 60.0 / 136.0 / 2.0
    mel_s = [
        74, 78, 81, 78, 83, 81, 79, 78,
        74, 76, 78, 81, 79, 78, 76, 74,
        79, 83, 86, 83, 81, 79, 78, 76,
        74, 78, 81, 86, 83, 81, 78, 74,
    ]
    bas_s = [
        50, 57, 50, 57, 55, 62, 55, 62,
        50, 57, 50, 57, 52, 59, 57, 50,
        55, 62, 55, 62, 50, 57, 52, 59,
        50, 57, 50, 57, 55, 57, 50, 50,
    ]
    ev_ms = [(i * step_s, step_s * 0.82, midi(m)) for i, m in enumerate(mel_s)]
    ev_bs = [(i * step_s, step_s * 0.88, midi(m)) for i, m in enumerate(bas_s)]
    sim_mix = lowpass(mix_tracks(sequence_notes(ev_ms, "pulse", 0.30) * 0.65, sequence_notes(ev_bs, "tri") * 0.55), 5200)
    write_wav(os.path.join(MUSIC_DIR, "sim_run_theme.wav"), sim_mix, BGM_PEAK)


def main() -> None:
    generate_sfx_and_loops()
    generate_music()
    print("Generated 24 SFX, 2 loops, and 3 music tracks.")


if __name__ == "__main__":
    main()
