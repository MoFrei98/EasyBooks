"""
Erzeugt die Geräusche der Kerze (Schalter für helles und dunkles Design, issue #52)
synthetisch, wie die Umblätter-Geräusche (keine fremden Aufnahmen, keine Lizenzfragen).

Aufruf:  python tools/make_candle_sounds.py
Ausgabe: app/src/main/res/raw/match_strike.wav, candle_out.wav

- match_strike.wav: Ein Streichholz wird angerissen. Erst kratzt der Kopf über die
  Reibfläche, dann flammt er mit einem weichen "Fff" auf und brennt knisternd weiter.
- candle_out.wav: Die Kerze geht aus: ein leises, kurzes Zischen.
"""
import os
import wave

import numpy as np

RATE = 22050
OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "raw")


def bandpass(signal, low, high):
    """Bandpass über die FFT mit weichen Flanken."""
    spectrum = np.fft.rfft(signal)
    freqs = np.fft.rfftfreq(len(signal), 1 / RATE)
    rise = np.clip((freqs - low * 0.7) / (low * 0.3), 0, 1)
    fall = np.clip((high * 1.3 - freqs) / (high * 0.3), 0, 1)
    return np.fft.irfft(spectrum * rise * fall, n=len(signal))


def normalized(signal):
    return signal / (np.abs(signal).max() + 1e-9)


def clicks(rng, n, rate_per_sample, density, low, high, length=(15, 60), decay=(4, 12)):
    """Kurze Klicks (Knistern), [density] steuert, wo sie gehäuft auftreten."""
    out = np.zeros(n)
    for i in np.nonzero(rng.random(n) < rate_per_sample * density)[0]:
        end = min(n, i + int(rng.integers(*length)))
        out[i:end] += rng.uniform(0.3, 1.0) * rng.choice([-1, 1]) * np.exp(-np.arange(end - i) / rng.uniform(*decay))
    return bandpass(out, low, high)


def match_strike(seed, length=1.0):
    rng = np.random.default_rng(seed)
    n = int(RATE * length)
    t = np.arange(n) / RATE

    # Kratzen: helles, rauhes Rauschen, ungleichmäßig wie Reibung auf Sandpapier.
    scrape_end = 0.17
    rough = np.interp(t, np.linspace(0, length, 260), rng.uniform(0.2, 1.0, 260))
    scrape_env = np.clip(t / 0.015, 0, 1) * np.clip((scrape_end - t) / 0.05, 0, 1)
    scrape = normalized(bandpass(rng.standard_normal(n), 1700, 8500)) * rough * scrape_env
    scrape += 0.8 * normalized(clicks(rng, n, 0.02, scrape_env, 2500, 9000))

    # Aufflammen: weiches "Fff", schnell da und rasch wieder leiser.
    flare_at = 0.13
    k = np.clip(t - flare_at, 0, None)
    flare_env = (t >= flare_at) * np.clip(k / 0.018, 0, 1) * np.exp(-k / 0.11)
    flare = normalized(bandpass(rng.standard_normal(n), 250, 3800)) * flare_env
    # Ein Hauch von Wumm, ganz tief und kurz.
    whump = (t >= flare_at) * np.sin(2 * np.pi * np.cumsum(70 * np.exp(-k * 4) + 40) / RATE) * np.exp(-k / 0.05)

    # Weiterbrennen: leises Zischen mit ein paar Funken, das ausklingt.
    burn_env = (t >= flare_at) * np.clip(k / 0.05, 0, 1) * np.exp(-k / 0.35)
    burn = normalized(bandpass(rng.standard_normal(n), 1800, 7000)) * burn_env
    sparks = normalized(clicks(rng, n, 0.004, burn_env, 2000, 8000, length=(10, 40), decay=(3, 8)))

    return 0.55 * scrape + 1.0 * flare + 0.35 * whump + 0.16 * burn + 0.35 * sparks


def candle_out(seed, length=0.7):
    rng = np.random.default_rng(seed)
    n = int(RATE * length)
    t = np.arange(n) / RATE

    # Zischen: hoch und fein, wird beim Ausklingen etwas dunkler.
    env = np.clip(t / 0.012, 0, 1) * np.exp(-t / 0.17)
    high = normalized(bandpass(rng.standard_normal(n), 3500, 9500))
    low = normalized(bandpass(rng.standard_normal(n), 1500, 5000))
    fade = np.clip(t / 0.35, 0, 1)
    hiss = (high * (1 - fade) + low * fade) * env
    # Ganz am Anfang ein weicher Hauch.
    puff = normalized(bandpass(rng.standard_normal(n), 300, 1500)) * np.clip(t / 0.01, 0, 1) * np.exp(-t / 0.04)
    return hiss + 0.3 * puff


def finish(signal, peak_db):
    fade_in = int(RATE * 0.004)
    fade_out = int(RATE * 0.08)
    signal[:fade_in] *= np.linspace(0, 1, fade_in)
    signal[-fade_out:] *= np.linspace(1, 0, fade_out) ** 2
    signal = signal / np.abs(signal).max() * 10 ** (peak_db / 20)
    return (signal * 32767).astype(np.int16)


def save(name, samples):
    path = os.path.normpath(os.path.join(OUT, name))
    with wave.open(path, "wb") as f:
        f.setnchannels(1)
        f.setsampwidth(2)
        f.setframerate(RATE)
        f.writeframes(samples.tobytes())
    print(f"{path}  {len(samples) / RATE:.2f} s")


os.makedirs(OUT, exist_ok=True)
save("match_strike.wav", finish(match_strike(seed=7), -8))
# Leise: nur ein Hauch.
save("candle_out.wav", finish(candle_out(seed=3), -16))
