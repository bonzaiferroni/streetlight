"""The conductor: follows the performer causally, beat by beat. Before each beat it commits the beat's time, and after
it reads how the performer's onsets fell around it and corrects the next. The drummer's lead-in at the UI tempo gives
the first period and the bar."""
from dataclasses import dataclass, field

import numpy as np

import ear

LATENCY = 0.04          # mic in + speaker out: a beat is committed this long before it sounds


@dataclass
class Clock:
    """The band's beats as committed, with what the conductor believed when it committed each one."""
    beats: list = field(default_factory=list)          # seconds
    periods: list = field(default_factory=list)        # period believed at commit
    errors: list = field(default_factory=list)         # measured performer offset after each beat (NaN if none)
    confidence: list = field(default_factory=list)


def envelope_of(heard):
    """Onset strength above its causal half-second mean, in units of its running spread."""
    flux = heard.flux
    width = int(0.5 * ear.SR / ear.HOP)
    kernel = np.ones(width) / width
    mean = np.convolve(flux, kernel)[:len(flux)]
    raised = np.maximum(0, flux - mean)
    spread = np.sqrt(np.convolve(raised ** 2, np.ones(width * 8) / (width * 8))[:len(flux)]) + 1e-9
    return raised / spread


def offset_at(env, heard, at, period, width=0.28, sigma=0.09, peak=False):
    """(offset, weight): where the performer's onsets fell around the beat at [at], weighted toward it; with [peak]
    the strongest onset, otherwise their weighted center."""
    lo, hi = at - width * period, at + width * period
    sel = (heard.times >= lo) & (heard.times <= hi)
    if not sel.any():
        return np.nan, 0.0
    d = heard.times[sel] - at
    if peak:
        w = env[sel] * np.exp(-0.5 * (d / (sigma * period)) ** 2)
        i = int(np.argmax(w))
        return (float(d[i]), float(env[sel][i])) if w[i] > 1.0 else (np.nan, 0.0)
    w = env[sel] * np.exp(-0.5 * (d / (sigma * period)) ** 2)
    w = np.where(w > 0.5, w, 0)
    total = w.sum()
    if total <= 0:
        return np.nan, 0.0
    return float((d * w).sum() / total), float(total)


@dataclass
class PllFollower:
    """Phase and period corrected each beat from the measured offset: the [phase_gain] share of the offset moves the
    next beat, the [period_gain] share moves the period."""
    phase_gain: float = 0.5
    period_gain: float = 0.15
    max_step: float = 0.08     # largest share of a period one correction may move
    sigma: float = 0.09
    peak: bool = False
    width: float = 0.28
    adaptive: bool = False     # gains rise toward 1.0 / 0.6 while the performer keeps leaning one way off the plan
    lean_memory: float = 0.6
    lean: float = 0.08         # a lean of this share of a period raises the gains all the way
    name: str = "pll"

    def run(self, heard, start_period, first_beat, until, listen_from):
        env = envelope_of(heard)
        clock = Clock()
        period, beat = start_period, first_beat
        typical = None
        drift = 0.0     # recent offsets, signed: a steady lean means the tempo has moved
        pending = []   # beats committed, waiting for their window to close
        while beat < until:
            clock.beats.append(beat)
            clock.periods.append(period)
            pending.append(len(clock.beats) - 1)
            nxt = beat + period
            # every beat whose window has closed before the next commit is read now
            for i in list(pending):
                b = clock.beats[i]
                if b + self.width * clock.periods[i] <= nxt - LATENCY:
                    pending.remove(i)
                    if b < listen_from:
                        clock.errors.append(np.nan)
                        clock.confidence.append(0)
                        continue
                    off, weight = offset_at(env, heard, b, period, self.width, self.sigma, self.peak)
                    typical = weight if typical is None else 0.9 * typical + 0.1 * weight
                    confidence = min(1.0, weight / (typical + 1e-9)) if weight > 0 else 0.0
                    clock.errors.append(off)
                    clock.confidence.append(confidence)
                    if not np.isnan(off):
                        step = np.clip(off * confidence, -self.max_step * period, self.max_step * period)
                        phase_gain, period_gain = self.phase_gain, self.period_gain
                        if self.adaptive:
                            drift = self.lean_memory * drift + (1 - self.lean_memory) * off
                            wander = min(1.0, abs(drift) / (self.lean * period))
                            phase_gain += (1.0 - phase_gain) * wander
                            period_gain += (0.6 - period_gain) * wander
                        nxt += phase_gain * step
                        period += period_gain * step
            beat = nxt
        return clock


def score_clock(clock, truth, from_seconds):
    """Mean absolute error and share within 30 and 60 ms of the band's beats to the performer's, from [from_seconds]."""
    beats = np.array(clock.beats)
    true = np.array(truth["beats"])
    true = true[(true >= from_seconds) & (true <= truth["end"])]
    if len(true) == 0:
        return {}
    errors = np.array([beats[np.argmin(np.abs(beats - t))] - t for t in true])
    return {"mae": float(np.mean(np.abs(errors))) * 1000, "w30": float(np.mean(np.abs(errors) < 0.03)),
            "w60": float(np.mean(np.abs(errors) < 0.06)), "bias": float(np.mean(errors)) * 1000,
            "worst": float(np.max(np.abs(errors))) * 1000}


@dataclass
class GridFollower:
    """Before each beat, fits a beat grid (period and phase) to the onsets of the last [window] seconds, recent onsets
    weighing most, the grid kept near the current plan, and moves the next beat and the period toward the fit by
    [phase_gain] and [period_gain]."""
    window: float = 6.0
    decay: float = 3.0
    phase_gain: float = 0.6
    period_gain: float = 0.5
    stretch: float = 0.12       # periods considered, as a share either side of the current
    stay: float = 4.0           # weight of the prior toward the plan's phase
    name: str = "grid"

    def run(self, heard, start_period, first_beat, until, listen_from):
        env = envelope_of(heard)
        hop = ear.HOP / ear.SR
        sigma = int(round(0.025 / hop))
        kernel = np.exp(-0.5 * (np.arange(-3 * sigma, 3 * sigma + 1) / sigma) ** 2)
        smooth = np.convolve(env, kernel, mode="same")
        times = heard.times
        clock = Clock()
        period, beat = start_period, first_beat
        while beat < until:
            clock.beats.append(beat)
            clock.periods.append(period)
            planned = beat + period
            now = planned - LATENCY
            start = max(listen_from, now - self.window)
            sel = (heard.ready <= now) & (times >= start)
            fitted = None
            if sel.sum() > 20 and now - listen_from > 1.5 * period:
                t = times[sel]
                e = smooth[sel] * np.exp(-(t[-1] - t) / self.decay)
                if e.sum() > 0:
                    fitted = self.fit(t, e, period, planned)
            if fitted is not None:
                fit_period, fit_next, quality = fitted
                clock.errors.append(fit_next - planned)
                clock.confidence.append(quality)
                planned += self.phase_gain * np.clip(fit_next - planned, -0.15 * period, 0.15 * period)
                period += self.period_gain * (fit_period - period)
            else:
                clock.errors.append(np.nan)
                clock.confidence.append(0.0)
            beat = planned
        return clock

    def fit(self, t, e, period, planned):
        best = None
        total = e.sum()
        for p in period * np.linspace(1 - self.stretch, 1 + self.stretch, 25):
            # phase as the offset of the grid line nearest the plan's next beat
            for shift in np.linspace(-0.3, 0.3, 25) * p:
                anchor = planned + shift
                lines = anchor - p * np.arange(1, int((anchor - t[0]) / p) + 1)
                if len(lines) < 2:
                    continue
                idx = np.searchsorted(t, lines)
                idx = idx[(idx > 0) & (idx < len(t))]
                score = e[idx].sum() / total - self.stay * (shift / p) ** 2 - 2 * np.log(p / period) ** 2
                if best is None or score > best[0]:
                    best = (score, p, anchor)
        if best is None:
            return None
        return best[1], best[2], best[0]


@dataclass
class DpFollower:
    """The shipped beat grid's dynamic program (Ellis) run forward as the audio arrives: each frame's score is its
    onset strength plus the best score a beat period back. Before each beat it traces the best path back from the
    last period, fits a line to its last [fit_beats] beats, and moves the next beat and the period toward that line
    by [phase_gain] and [period_gain]. The period the program favors is the band's own, kept within [reach] of the
    UI tempo."""
    tightness: float = 300.0
    fit_beats: int = 6
    phase_gain: float = 0.6
    period_gain: float = 0.3
    reach: float = 0.2
    name: str = "dp"

    def run(self, heard, start_period, first_beat, until, listen_from):
        env = envelope_of(heard)
        hop = ear.HOP / ear.SR
        times = heard.times
        n = len(env)
        scores = np.zeros(n)
        back = np.full(n, -1)
        done = 0
        clock = Clock()
        period, beat = start_period, first_beat
        while beat < until:
            clock.beats.append(beat)
            clock.periods.append(period)
            planned = beat + period
            now = planned - LATENCY
            ready = int(np.searchsorted(heard.ready, now, side="right"))
            lag_period = period / hop
            lags = np.arange(int(lag_period / 2), int(lag_period * 2) + 1)
            penalty = -self.tightness * np.log(lags / lag_period) ** 2
            start = max(done, int(np.searchsorted(times, listen_from)))
            for f in range(start, ready):
                before = f - lags
                ok = before >= 0
                if not ok.any():
                    scores[f] = env[f]
                    continue
                cand = scores[before[ok]] + penalty[ok]
                j = int(np.argmax(cand))
                if cand[j] > 0:
                    scores[f] = env[f] + cand[j]
                    back[f] = before[ok][j]
                else:
                    scores[f] = env[f]
            done = max(done, ready)
            fitted = None
            if ready > 0 and times[ready - 1] - listen_from > 3 * period:
                lo = max(0, ready - int(lag_period))
                f = lo + int(np.argmax(scores[lo:ready]))
                path = [f]
                while back[path[-1]] >= 0 and len(path) < self.fit_beats:
                    path.append(back[path[-1]])
                if len(path) >= 4:
                    beat_times = times[np.array(path[::-1])]
                    slope, intercept = np.polyfit(np.arange(len(beat_times)), beat_times, 1)
                    # the fitted grid line nearest the plan
                    steps = np.round((planned - intercept) / slope)
                    fitted = (slope, intercept + steps * slope)
            if fitted is not None:
                fit_period, fit_next = fitted
                clock.errors.append(fit_next - planned)
                clock.confidence.append(1.0)
                planned += self.phase_gain * np.clip(fit_next - planned, -0.2 * period, 0.2 * period)
                period += self.period_gain * (fit_period - period)
                period = float(np.clip(period, start_period * (1 - self.reach), start_period * (1 + self.reach)))
            else:
                clock.errors.append(np.nan)
                clock.confidence.append(0.0)
            beat = planned
        return clock
