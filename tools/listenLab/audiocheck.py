"""Whether a recording holds music, and where the music starts.

Music: some of its frames repeat at a pitch (YIN), or its level ranges widely. Noise, silence and a wrong mic do
neither. The start: when the opening is well below the recording's typical level, the music starts where the level
rises clear of the opening and stays there, backed off by a lead.

    python audiocheck.py            # the check and the start on every test clip
    python audiocheck.py starts     # starts against SALAMI's leading silence
"""

import os
import sys

import numpy as np

import field
import guitarset
import salami

ROOT = os.path.join(os.path.dirname(__file__), "../../data/listen")
RATE = 44100
HOP = 0.01
WINDOW = 0.05


def levels(samples, rate=RATE):
    """The level of each [HOP] in dB, over a window of [WINDOW]."""
    hop, size = int(HOP * rate), int(WINDOW * rate)
    count = max(1, (len(samples) - size) // hop + 1)
    power = np.array([np.mean(samples[i * hop:i * hop + size] ** 2) for i in range(count)])
    return 10 * np.log10(power + 1e-12)


def onset_strength(samples, rate=RATE):
    """The spectral flux of each [HOP], the rise of the log spectrum summed across it."""
    hop, size = int(HOP * rate), 2048
    count = max(2, (len(samples) - size) // hop + 1)
    frames = np.stack([samples[i * hop:i * hop + size] for i in range(count)]) * np.hanning(size)
    mag = np.log1p(100 * np.abs(np.fft.rfft(frames, axis=1)))
    return np.concatenate([[0.0], np.maximum(np.diff(mag, axis=0), 0).sum(axis=1)])


def pulse(flux):
    """How steady the pulse of [flux] is: the highest autocorrelation at a beat period from 40 to 200 bpm, from 0 to 1."""
    x = flux - flux.mean()
    if not x.any():
        return 0.0
    ac = np.correlate(x, x, mode="full")[len(x) - 1:]
    ac /= ac[0]
    low, high = int(60 / 200 / HOP), int(60 / 40 / HOP)
    return float(ac[low:high + 1].max()) if len(ac) > high else 0.0


def band_levels(samples, rate=RATE):
    """[levels] from 150 Hz to 4 kHz, where music sits and rumble and hiss do not."""
    from scipy.signal import butter, sosfilt
    return levels(sosfilt(butter(4, [150, 4000], btype="band", fs=rate, output="sos"), samples), rate)


PERIODIC_DIP = 0.3
MUSIC_PERIODIC_SHARE = 0.01
MUSIC_RANGE_DB = 6.0
LEAD_GAP_DB = 12.0
RISE_DB = 6.0
RISE_SHARE = 0.25
LEAD_SECONDS = 1.0
SETTLE_SECONDS = 0.5


def measures(samples, rate=RATE):
    db = band_levels(samples, rate)
    return dict(
        range=np.percentile(db, 95) - np.percentile(db, 10),
        periodic=float(np.mean(aperiodicity(samples, rate) < PERIODIC_DIP)),
        pulse=pulse(onset_strength(samples, rate)),
    )


def holds_music(m):
    """Whether a recording of measures [m] holds music."""
    return m["periodic"] >= MUSIC_PERIODIC_SHARE or m["range"] >= MUSIC_RANGE_DB


WALK_SECONDS = 4.0
WALK_PERIODIC_SHARE = 0.05
PERIODIC_HOP = 0.05


def music_start(samples, rate=RATE, walk=True):
    """
    The seconds the music starts, or 0: where the level first rises clear of a quiet opening and holds, walked back
    while the second before it holds notes, since noise never repeats at a pitch, then a lead before that.
    """
    db = band_levels(samples, rate)
    settle = int(SETTLE_SECONDS / HOP)
    window = int(1.0 / HOP)
    opening = np.median(db[settle:settle + window])
    if np.median(db) - opening < LEAD_GAP_DB:
        return 0.0
    above = db > opening + RISE_DB
    above[:settle] = False
    held = np.convolve(above, np.ones(window), "valid") / window
    if not (held >= RISE_SHARE).any():
        return 0.0
    i = int(np.argmax(held >= RISE_SHARE))
    i += int(np.argmax(above[i:]))
    seconds = i * HOP
    if walk:
        periodic = aperiodicity(samples[:int(seconds * rate)], rate, PERIODIC_HOP) < PERIODIC_DIP
        frame = len(periodic)
        reach = int(WALK_SECONDS / PERIODIC_HOP)
        while frame > 0 and periodic[max(0, frame - reach):frame].mean() >= WALK_PERIODIC_SHARE:
            frame -= 1
        seconds = min(seconds, frame * PERIODIC_HOP)
    return max(0.0, seconds - LEAD_SECONDS)


def noise(kind, seconds, db, seed=0):
    rng = np.random.default_rng(seed)
    n = int(seconds * RATE)
    white = rng.standard_normal(n)
    if kind == "white":
        x = white
    else:
        spectrum = np.fft.rfft(white)
        f = np.maximum(np.fft.rfftfreq(n, 1 / RATE), 1)
        x = np.fft.irfft(spectrum / (np.sqrt(f) if kind == "pink" else f), n)
    return (x / np.sqrt(np.mean(x ** 2)) * 10 ** (db / 20)).astype(np.float32)


def clicks(seconds, db, seed=0):
    """Clicks at random times, as a room's knocks and bumps."""
    rng = np.random.default_rng(seed)
    x = noise("pink", seconds, db - 30, seed)
    for t in rng.uniform(0, seconds, int(seconds / 1.5)):
        i = int(t * RATE)
        x[i:i + 400] += (rng.standard_normal(min(400, len(x) - i)) * 10 ** (db / 20) * np.exp(-np.arange(min(400, len(x) - i)) / 80))
    return x


def clips():
    """(name, samples, holds music) for every test clip."""
    cap = os.path.join(ROOT, "captured")
    slang = field.load(os.path.join(cap, "The Shins - New Slang.ogx"))
    bottom = field.load(os.path.join(cap, "At The Bottom Of Everything listen 4.ogx"))
    room = slang[:int(4.0 * RATE)]
    out = [
        ("wrong mic", field.load(os.path.join(cap, "Wrong Mic.ogx")), False),
        ("room tone, New Slang lead-in", np.tile(room, 3), False),
        ("digital silence", np.zeros(10 * RATE, dtype=np.float32), False),
        ("white noise -40", noise("white", 10, -40), False),
        ("white noise -15", noise("white", 10, -15), False),
        ("pink noise (fan) -25", noise("pink", 10, -25), False),
        ("brown noise -20", noise("brown", 10, -20), False),
        ("hum 60 Hz -30", (np.sin(2 * np.pi * 60 * np.arange(10 * RATE) / RATE) * 0.03).astype(np.float32), False),
        ("random knocks -20", clicks(10, -20), False),
        ("New Slang capture", slang, True),
        ("New Slang official", field.load(os.path.join(cap, "The Shins - New Slang.m4a")), True),
        ("At the Bottom capture", bottom, True),
        ("New Slang capture -25 dB, room tone", slang * 10 ** (-25 / 20) + np.resize(room, len(slang)), True),
        ("New Slang capture, first 10 s of music", slang[int(4.3 * RATE):int(14.3 * RATE)], True),
    ]
    for track, _ in list(guitarset.tracks())[:24:6]:
        out.append((f"GuitarSet {track}", guitarset.audio(track), True))
    for song in salami.available()[:6]:
        x = salami.audio(song)
        out.append((f"SALAMI {song}", np.interp(np.arange(0, len(x), salami.RATE / RATE), np.arange(len(x)), x)
                    .astype(np.float32), True))
    return out


def main():
    print(f"{'clip':42} {'music':>5} {'heard':>5} {'range':>6} {'period':>6} {'pulse':>6} {'start':>6}")
    for name, samples, music in clips():
        m = measures(samples)
        heard = holds_music(m)
        start = f"{music_start(samples):6.2f}" if heard else "     -"
        print(f"{name[:42]:42} {str(music):>5} {str(heard):>5} {m['range']:6.1f} {m['periodic']:6.3f} "
              f"{m['pulse']:6.2f} {start}")
    cap = os.path.join(ROOT, "captured")
    slang = field.load(os.path.join(cap, "The Shins - New Slang.ogx"))
    room = slang[int(0.5 * RATE):int(4 * RATE)]
    print("\nstarts, against the truth:")
    cases = [("New Slang capture", slang, 4.31),
             ("New Slang capture, 6 s more room first", np.concatenate([np.resize(room, 6 * RATE), slang]), 10.31)]
    for track, _ in list(guitarset.tracks())[:40:8]:
        g = guitarset.audio(track)
        cases.append((f"GuitarSet {track} after 5 s of room", np.concatenate([np.resize(room, 5 * RATE),
                                                                              g + np.resize(room, len(g))]), 5.0))
    for name, samples, truth in cases:
        print(f"  {name[:48]:48} {music_start(samples):6.2f}  truth {truth:6.2f}")


def salami_start(song, walk=True):
    rows = salami.sections(song)
    truth = next(t for t, label in rows if label.lower() not in
                 ("silence", "applause", "stage_sounds", "stage_speaking", "no_function"))
    return truth, music_start(salami.audio(song)[:int(90 * salami.RATE)], salami.RATE, walk)


def starts():
    from concurrent.futures import ProcessPoolExecutor
    songs = salami.available()
    for walk in (False, True):
        with ProcessPoolExecutor(8) as pool:
            res = list(pool.map(salami_start, songs, [walk] * len(songs)))
        late = np.array([d - t for t, d in res])
        print(f"SALAMI, n = {len(res)}, walk {walk}: start minus truth, 5/50/95% "
              f"{np.percentile(late, [5, 50, 95]).round(2)}, late by more than 0.5 s {int((late > 0.5).sum())}, "
              f"1 s {int((late > 1).sum())}, 3 s {int((late > 3).sum())}, worst {late.max():.1f}")



def aperiodicity(samples, rate=RATE, hop_seconds=0.05, size=1024, low_hz=70, high_hz=1000):
    """The least cumulative mean normalized difference (YIN) of each frame between periods of [high_hz] and [low_hz],
    at a quarter of [rate]: near 0 where the frame repeats at a pitch, near 1 for noise."""
    from scipy.signal import resample_poly
    x = resample_poly(samples, 1, 4)
    r = rate / 4
    hop, lo, hi = int(hop_seconds * r), int(r / high_hz), int(r / low_hz)
    starts = range(0, max(0, len(x) - size - hi), hop)
    out = np.ones(len(starts))
    n = 1 << int(np.ceil(np.log2(2 * (size + hi))))
    for k, i in enumerate(starts):
        f = x[i:i + size + hi].astype(np.float64)
        head = f[:size]
        e0 = head @ head
        if e0 < 1e-10:
            continue
        cross = np.fft.irfft(np.fft.rfft(f, n) * np.conj(np.fft.rfft(head, n)), n)[:hi + 1]
        sq = np.concatenate([[0.0], np.cumsum(f ** 2)])
        et = sq[size:size + hi + 1] - sq[:hi + 1]
        d = e0 + et - 2 * cross
        cm = d[1:] * np.arange(1, hi + 1) / np.maximum(np.cumsum(d[1:]), 1e-12)
        out[k] = cm[lo - 1:].min()
    return out


if __name__ == "__main__":
    starts() if sys.argv[1:] == ["starts"] else main()
