"""The whole chain on assembled songs: GuitarSet comp takes of two pieces at one tempo laid end to end as A B A B A,
each repeat by another player. Beats over the song, sections by self-similarity, repeats aligned and pooled, chords
charted per section, scored against the lead sheets."""

import multiprocessing as mp
import sys

import numpy as np
from scipy.cluster.vq import kmeans2
from scipy.fft import dct

import baseline as b
import beats as bt
import chordlab as cl
import features
import guitarset
import jointmeter as jm
import keylab
import laplacian as lp
import nnls as nn
import sections
import segment as sg

PAIRS = [("Funk3-98-A", "SS3-98-C"), ("Jazz1-130-D", "Rock1-130-A"), ("BN3-119-G", "Funk2-119-G"),
         ("SS3-98-C", "Funk3-98-A"), ("Rock1-130-A", "Jazz1-130-D")]
FORM = "ABABA"
Q = ("maj", "min", "7", "maj7", "min7", "hdim7")
TM, MP, ROOTS = cl.extended_templates(Q)
NOTES = np.arange(nn.NOTE_LOW, nn.NOTE_HIGH + 1)
DIATONIC = {0: [(0, 0), (2, 1), (4, 1), (5, 0), (7, 0), (9, 1)],
            1: [(0, 1), (3, 0), (5, 1), (7, 1), (7, 0), (8, 0), (10, 0)]}


def key_prior(k, w=0.2):
    tonic, mode = divmod(k, 2)
    pr = np.zeros(len(MP))
    for deg, m in DIATONIC[mode]:
        pr[MP == ((tonic + deg) % 12) * 2 + m] = w
    return pr


def assemble(pair, rotation):
    """(samples, sections as (letter, start seconds, end seconds, sheet chords shifted into song time))."""
    labels = dict(guitarset.tracks())
    out, parts, t0 = [], [], 0.0
    for i, letter in enumerate(FORM):
        piece = pair[0] if letter == "A" else pair[1]
        player = (rotation + i) % 6
        track = f"{player:02d}_{piece}_comp"
        label = labels[track]
        samples = guitarset.audio(track)
        downs = [x["time"] for x in label["beats"] if x["position"] == 1]
        start, end = downs[0], downs[-1]
        seg = samples[int(start * 44100): int(end * 44100)]
        chords = [dict(c, time=c["time"] - start + t0) for c in label["sheet_chords"]
                  if c["time"] + c["duration"] > start and c["time"] < end]
        beats = [x["time"] - start + t0 for x in label["beats"] if start <= x["time"] < end]
        parts.append((letter, t0, t0 + len(seg) / 44100, chords, beats))
        out.append(seg)
        t0 += len(seg) / 44100
    return np.concatenate(out), parts


def analyze(samples, rate=44100, true_beats=None):
    hann = features.Spectra(samples, rate, 2048, 480, 4096, "hann")
    log_mag = np.log1p(100 * hann.mag)
    flux = np.concatenate([[0.0], np.maximum(np.diff(log_mag, axis=0), 0).sum(axis=1)])
    mel = sections.mel_matrix(4096, rate)
    mfcc = dct(np.log(hann.mag ** 2 @ mel + 1e-6), axis=1, norm="ortho")[:, 1:14]
    hop = hann.hop_seconds
    del hann, log_mag
    (bpm, meter), _ = jm.guesses(flux, hop)[0]
    beat_times = bt.track(bt.onset_envelope(flux, hop), hop, bpm, 300) if true_beats is None else true_beats
    s = features.Spectra(samples, rate, 8192, 2048, 16384, "hann", min_hz=20, max_hz=20000)
    _, act = nn.nnls_notes(nn.whiten(nn.log_spectrum(s.mag, rate, 16384)), 0.8)
    shift = 4096 / rate
    treble = bt.beat_sync(cl.frame_chroma(act, 52, None), s.hop_seconds, beat_times - shift)
    bass = bt.beat_sync(cl.frame_chroma(act, None, 52), s.hop_seconds, beat_times - shift)
    return dict(beats=beat_times, bpm=bpm, treble=treble, bass=bass, chroma=treble + bass,
                mfcc=bt.beat_sync(mfcc, hop, beat_times - 1024 / rate), duration=len(samples) / rate,
                clip_chroma=keylab.ck.recognized_chroma(cl.frame_chroma(act), s.hop_seconds, 1.0,
                                                        qualities=("maj", "min")))


def find_sections(f, k=2):
    """(boundary beat indices, a letter per segment)."""
    z = lambda x: (x - x.mean()) / (x.std() + 1e-9)
    nov = z(sg.novelty(sg.ssm(f, 8, 0.5), 32)) + z(sg.structural_novelty(lp.recurrence(f["chroma"]), 8))
    peaks = sg.peaks(nov, 16)
    vecs = lp.embed(f)[:, :k]
    vecs = vecs / (np.linalg.norm(vecs, axis=1, keepdims=True) + 1e-9)
    edges = [0] + peaks + [len(f["beats"])]
    means = np.array([vecs[a:max(a + 1, e)].mean(0) for a, e in zip(edges[:-1], edges[1:])])
    _, groups = kmeans2(means, min(k, len(means)), minit="++", seed=0)
    order = {}
    return peaks, [order.setdefault(g, chr(65 + len(order))) for g in groups]


def merge_runs(peaks, letters):
    """Adjacent segments with the same letter joined: a section cut in two is one section."""
    kept, out = [], [letters[0]]
    for p, letter in zip(peaks, letters[1:]):
        if letter != out[-1]:
            kept.append(p)
            out.append(letter)
    return kept, out


def align(reference, other, reach=4):
    """The beat offset of other against reference, within reach (None: any offset leaving 8 beats of overlap), where
    their chroma agrees best."""
    best, best_offset = -np.inf, 0
    offsets = range(-reach, reach + 1) if reach is not None else range(-(len(reference) - 8), len(other) - 8)
    for o in offsets:
        a = reference[max(0, -o):]
        c = other[max(0, o):]
        n = min(len(a), len(c))
        if n < 8:
            continue
        score = (cl.unit(a[:n]) * cl.unit(c[:n])).sum(axis=1).mean()
        if score > best:
            best, best_offset = score, o
    return best_offset


def letter_key(f, segments, letter):
    """The key of all of one letter's beats together, Albrecht profiles on their summed chroma."""
    c = sum(f["chroma"][a:e].sum(axis=0) for a, e, l in segments if l == letter)
    return int(np.argmax(keylab.log_probs(c / (np.linalg.norm(c) or 1))))


def chart(f, peaks, letters, pool=True, align_repeats=True, reach=4, key_by_letter=False, bass_weight=0.25,
          temperature=0.05, stay=0.5):
    """A major/minor chord per beat: each section's chroma pooled with its repeats (aligned) when pool."""
    edges = [0] + list(peaks) + [len(f["beats"])]
    segments = list(zip(edges[:-1], edges[1:], letters))
    song_prior = key_prior(int(np.argmax(keylab.log_probs(f["clip_chroma"]))))
    priors = {l: key_prior(letter_key(f, segments, l)) for l in set(letters)} if key_by_letter else {}
    out = np.zeros(len(f["beats"]), int)
    for i, (a, e, letter) in enumerate(segments):
        tre, bas = f["treble"][a:e].copy(), f["bass"][a:e].copy()
        if pool:
            for j, (a2, e2, l2) in enumerate(segments):
                if j == i or l2 != letter:
                    continue
                o = align(f["treble"][a:e], f["treble"][a2:e2], reach) if align_repeats else 0
                # beat a + x of this segment meets beat a2 + x + o of the other
                for x in range(e - a):
                    y = a2 + x + o
                    if a2 <= y < e2:
                        tre[x] += f["treble"][y]
                        bas[x] += f["bass"][y]
        s = cl.unit(tre) @ TM.T + bass_weight * cl.unit(bas)[:, ROOTS] + priors.get(letter, song_prior)
        out[a:e] = MP[cl.viterbi(s / temperature, stay)]
    return out


def score_chart(f, chords_per_beat, parts):
    times = np.arange(0.5, f["duration"] - 0.5, 0.1)
    idx = np.clip(np.searchsorted(f["beats"], times, side="right") - 1, 0, len(f["beats"]) - 1)
    est = chords_per_beat[idx]
    truth = []
    for t in times:
        part = next((p for p in parts if p[1] <= t < p[2]), parts[-1])
        truth.append(cl.truth_at(part[3], np.array([t]))[0] if part[3] else None)
    return cl.accuracy(est, truth)[0]


def section_scores(f, peaks, letters, parts):
    ref = np.array([p[1] for p in parts[1:]])
    est = f["beats"][peaks] if len(peaks) else np.array([])
    boundary = sg.hit_f(est, ref, 3.0)[0]
    times = np.arange(0.5, f["duration"] - 0.5, 0.5)
    edges = [0] + list(peaks) + [len(f["beats"])]
    est_l = []
    for t in times:
        beat = np.searchsorted(f["beats"], t) - 1
        seg = np.searchsorted(edges, max(0, beat), side="right") - 1
        est_l.append(letters[min(seg, len(letters) - 1)])
    ref_l = [next((p[0] for p in parts if p[1] <= t < p[2]), parts[-1][0]) for t in times]
    return boundary, sg.pairwise_f(est_l, ref_l)


def one(args):
    pair, rotation = args[:2]
    grid = len(args) > 2 and args[2]
    samples, parts = assemble(pair, rotation)
    f = analyze(samples, true_beats=np.array([t for p in parts for t in p[4]]) if grid else None)
    peaks, letters = find_sections(f)
    true_peaks = [int(np.argmin(np.abs(f["beats"] - p[1]))) for p in parts[1:]]
    out = dict(sections=section_scores(f, peaks, letters, parts))
    mpeaks, mletters = merge_runs(peaks, letters)
    out["merged sections"] = section_scores(f, mpeaks, mletters, parts)
    out["alone"] = score_chart(f, chart(f, peaks, letters, pool=False), parts)
    out["alone, key by letter"] = score_chart(f, chart(f, mpeaks, mletters, pool=False, key_by_letter=True), parts)
    out["pooled"] = score_chart(f, chart(f, peaks, letters), parts)
    out["merged, pooled, key by letter"] = score_chart(f, chart(f, mpeaks, mletters, key_by_letter=True), parts)
    out["merged, pooled any offset, key by letter"] = score_chart(
        f, chart(f, mpeaks, mletters, reach=None, key_by_letter=True), parts)
    out["true sections, alone, key by letter"] = score_chart(f, chart(f, true_peaks, list(FORM), pool=False, key_by_letter=True), parts)
    out["true sections, pooled, key by letter"] = score_chart(f, chart(f, true_peaks, list(FORM), key_by_letter=True), parts)
    out["true sections, pooled unaligned, key by letter"] = score_chart(
        f, chart(f, true_peaks, list(FORM), align_repeats=False, key_by_letter=True), parts)
    # on the grid every fourth beat from the first is a bar line: boundaries snapped to it, repeats pooled bar for bar
    if grid:
        snapped = sorted({int(round(p / 4)) * 4 for p in mpeaks} - {0})
        sp, sl = merge_runs(snapped, [mletters[0]] + [mletters[i + 1] for i, p in enumerate(mpeaks)
                                                     if int(round(p / 4)) * 4 != 0][:len(snapped)])
        out["merged, snapped to bars, pooled unaligned"] = score_chart(
            f, chart(f, sp, sl, align_repeats=False, key_by_letter=True), parts)
        out["merged, snapped to bars, alone"] = score_chart(
            f, chart(f, sp, sl, pool=False, key_by_letter=True), parts)
    out["merged, pooled within 1 bar, key by letter"] = score_chart(
        f, chart(f, mpeaks, mletters, reach=1, key_by_letter=True), parts)
    out["letters"] = "".join(mletters)
    out["pair"] = pair[0][:3] + "/" + pair[1][:3]
    return out


if __name__ == "__main__":
    grid = len(sys.argv) > 1 and sys.argv[1] == "grid"
    jobs = [(p, r, grid) for p in PAIRS for r in range(6)]
    with mp.Pool(10) as pool:
        res = pool.map(one, jobs)
    print("boundary F@3s", round(np.mean([r["sections"][0] for r in res]), 3),
          "pairwise label F", round(np.mean([r["sections"][1] for r in res]), 3))
    print("merged: boundary F@3s", round(np.mean([r["merged sections"][0] for r in res]), 3),
          "pairwise label F", round(np.mean([r["merged sections"][1] for r in res]), 3))
    for k in ("alone", "alone, key by letter", "pooled", "merged, pooled, key by letter",
              "merged, pooled any offset, key by letter", "true sections, alone, key by letter",
              "true sections, pooled, key by letter", "true sections, pooled unaligned, key by letter",
              "merged, pooled within 1 bar, key by letter", "merged, snapped to bars, alone",
              "merged, snapped to bars, pooled unaligned"):
        if k not in res[0]:
            continue
        print(f"{k:48s} chords {np.mean([r[k] for r in res]):.3f}",
              {p: round(np.mean([r[k] for r in res if r['pair'] == p]), 2) for p in sorted({r['pair'] for r in res})})
    print("letters found:", [r["letters"] for r in res][:12])
