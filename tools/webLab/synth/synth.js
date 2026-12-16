// The sounding models: each renders one note to samples, with nothing of the browser, so it can be carried to Kotlin.
// A model is something that strikes, something that rings, and what colors it.

/** The hertz of [midi]. */
export const hzOf = midi => 440 * 2 ** ((midi - 69) / 12);

/** A repeatable source of noise from -1 to 1, so a note sounds the same each time it is rendered. */
function noiseOf(seed) {
    let state = (seed * 2654435761) >>> 0 || 1;
    return () => {
        state ^= state << 13;
        state >>>= 0;
        state ^= state >>> 17;
        state ^= state << 5;
        state >>>= 0;
        return state / 2 ** 31 - 1;
    };
}

/** Passes [samples] through a one-pole low-pass at [hz], in place. */
function soften(samples, hz, rate) {
    const keep = Math.exp(-2 * Math.PI * hz / rate);
    let held = 0;
    for (let i = 0; i < samples.length; i++) samples[i] = held = (1 - keep) * samples[i] + keep * held;
}

/** Swells [samples] from silence over their first [milliseconds], in place. */
function bloomSamples(samples, milliseconds, rate) {
    const bloom = Math.min(Math.round(milliseconds / 1000 * rate), samples.length);
    for (let i = 0; i < bloom; i++) samples[i] *= 0.5 - 0.5 * Math.cos(Math.PI * i / bloom);
}

/** Scales [samples] so every note starts about as loud, whatever its pitch and settings. */
function level(samples, rate) {
    const count = Math.min(samples.length, Math.round(rate * 0.25));
    let sum = 0;
    let peak = 0;
    for (let i = 0; i < count; i++) {
        sum += samples[i] ** 2;
        peak = Math.max(peak, Math.abs(samples[i]));
    }
    const scale = Math.min(0.2 / Math.sqrt(sum / count), 1 / peak);
    for (let i = 0; i < samples.length; i++) samples[i] *= scale;
    return samples;
}

// ---------------------------------------------------------------- a plucked string

/**
 * A plucked string, as an extended Karplus-Strong loop: a burst one period long goes round a delay of one period, and
 * loses a little of its highs each time.
 */
function renderString(midi, seconds, strike, settings, rate) {
    const hz = hzOf(midi);
    const period = rate / hz;
    const noise = noiseOf(midi);
    const out = new Float32Array(Math.round(seconds * rate));

    // the pick: a sharp pulse with some noise, softened, then notched by where along the string it lands
    const burst = new Float32Array(Math.ceil(period * 2) + 64);
    for (let i = 0; i < period; i++) burst[i] = settings.pickNoise * noise();
    burst[0] += (1 - settings.pickNoise) * Math.sqrt(period / 3);
    const pickHz = settings.pickTone * (0.4 + strike);
    soften(burst, pickHz, rate);
    soften(burst, pickHz, rate);
    const notch = Math.max(1, Math.round(settings.pickPlace * period));
    for (let i = burst.length - 1; i >= notch; i--) burst[i] -= burst[i - notch];

    // the loop's filter, found from how long the fundamental and the highs should ring
    const w = 2 * Math.PI * hz / rate;
    const high = Math.max(3000, hz * 3);
    const wHigh = 2 * Math.PI * high / rate;
    const ring = settings.sustain * Math.sqrt(220 / hz);
    const highRing = Math.min(settings.highs * Math.sqrt(220 / hz), ring * 0.95);
    const gainAt = (angle, damp) => (1 - damp) / Math.sqrt(1 - 2 * damp * Math.cos(angle) + damp * damp);
    const wanted = 10 ** (-3 / hz * (1 / highRing - 1 / ring));
    let low = 0;
    let top = 0.98;
    for (let i = 0; i < 40; i++) {
        const middle = (low + top) / 2;
        if (gainAt(wHigh, middle) / gainAt(w, middle) > wanted) low = middle;
        else top = middle;
    }
    const damp = (low + top) / 2;
    const gain = Math.min(10 ** (-3 / (hz * ring)) / gainAt(w, damp), 0.99999);

    // the delay left once the filter has taken its share, its fraction made by an all-pass so the string is in tune
    const left = period - Math.atan2(damp * Math.sin(w), 1 - damp * Math.cos(w)) / w;
    const delay = Math.floor(left - 0.1);
    const fraction = left - delay;
    const tune = Math.sin((1 - fraction) * w / 2) / Math.sin((1 + fraction) * w / 2);
    let damped = 0;
    let dampedBefore = 0;
    let tuned = 0;
    for (let i = 0; i < out.length; i++) {
        const back = i >= delay ? out[i - delay] : 0;
        dampedBefore = damped;
        damped = (1 - damp) * gain * back + damp * damped;
        tuned = tune * damped + dampedBefore - tune * tuned;
        out[i] = tuned + (i < burst.length ? burst[i] : 0);
    }
    const bodied = settings.body > 0 ? addBody(out, settings.body, rate) : out;
    bloomSamples(bodied, settings.bloom, rate);
    return level(bodied, rate);
}

/** The resonances of a guitar's body: its air, its top and its back, in hertz with how sharply each rings. */
const BODY = [[102, 8], [205, 10], [390, 7]];

function addBody(samples, amount, rate) {
    const out = Float32Array.from(samples);
    for (const [hz, sharpness] of BODY) {
        const w = 2 * Math.PI * hz / rate;
        const alpha = Math.sin(w) / (2 * sharpness);
        const b = alpha / (1 + alpha);
        const a1 = -2 * Math.cos(w) / (1 + alpha);
        const a2 = (1 - alpha) / (1 + alpha);
        let x1 = 0, x2 = 0, y1 = 0, y2 = 0;
        for (let i = 0; i < samples.length; i++) {
            const y = b * (samples[i] - x2) - a1 * y1 - a2 * y2;
            x2 = x1;
            x1 = samples[i];
            y2 = y1;
            y1 = y;
            out[i] += amount * y;
        }
    }
    return out;
}

// ---------------------------------------------------------------- a struck string

/** Where along a piano's string its hammer lands. */
const HAMMER_PLACE = 1 / 8;

/** The strike of mezzo-forte, which a hammer's soft settings start below. */
const MODERATE_STRIKE = 0.6;

/**
 * A struck string, as a stack of partials: each a little sharp of its harmonic, fading sooner the higher it is, and
 * sounded by up to three strings barely out of tune with one another. Below a moderate [strike] the hammer, sustain and
 * detune move toward their soft shares, reached at a strike of 0.
 */
function renderHammer(midi, seconds, strike, settings, rate) {
    const hz = hzOf(midi);
    const out = new Float32Array(Math.round(seconds * rate));
    const stiffness = settings.stiffness * 0.0004 * 2 ** (Math.max(midi - 60, -12) / 9);
    const softness = Math.max(0, 1 - strike / MODERATE_STRIKE);
    const ring = settings.sustain * settings.softSustain ** softness * 2 ** (-(midi - 60) / 14);
    const detune = settings.detune * settings.softDetune ** softness;
    // hammers grow harder toward the top
    const hammerHz = settings.hammer * settings.softHammer ** softness * (0.4 + strike) * 2 ** ((midi - 60) / 36);
    const strings = midi < 36 ? [0] : midi < 48 ? [-0.5, 0.5] : [0, 1, -0.7];
    for (let n = 1; n <= 40; n++) {
        const partialHz = n * hz * Math.sqrt((1 + stiffness * n * n) / (1 + stiffness));
        if (partialHz > Math.min(rate * 0.45, 12000)) break;
        const place = Math.abs(Math.sin(n * Math.PI * HAMMER_PLACE)) / Math.sin(Math.PI * HAMMER_PLACE);
        const amplitude = place / n * Math.exp(-(partialHz - hz) / hammerHz) / strings.length;
        if (amplitude < 0.0003) continue;
        const partialRing = ring / (1 + settings.fade * (partialHz - hz) / 1000);
        // a piano's note falls quickly at first, then lingers
        const fastFall = Math.exp(-6.9 / (partialRing * 0.4 * rate));
        const slowFall = Math.exp(-6.9 / (partialRing * rate));
        for (const string of strings) {
            const w = 2 * Math.PI * partialHz * 2 ** (string * detune / 1200) / rate;
            const turn = 2 * Math.cos(w);
            let before = -Math.sin(w);
            let now = 0;
            let fast = amplitude * 0.65;
            let slow = amplitude * 0.35;
            for (let i = 0; i < out.length && slow > 1e-4; i++) {
                out[i] += now * (fast + slow);
                const next = turn * now - before;
                before = now;
                now = next;
                fast *= fastFall;
                slow *= slowFall;
            }
        }
    }

    // the felt gives, so the note blooms rather than snaps
    bloomSamples(out, settings.bloom, rate);

    // the knock of the key and hammer
    const noise = noiseOf(midi);
    const knock = new Float32Array(Math.round(0.12 * rate));
    for (let i = 0; i < knock.length; i++) knock[i] = noise() * Math.exp(-i / (0.02 * rate));
    soften(knock, 350, rate);
    soften(knock, 350, rate);
    for (let i = 0; i < Math.min(knock.length, out.length); i++) out[i] += knock[i] * settings.knock * (0.4 + strike);
    return level(out, rate);
}

// ---------------------------------------------------------------- the tone the studio sounds today

/** The voice of `ToneSynth.kt`, for comparison. Its envelope follows the note's length, which the player gives it. */
function renderTone(midi, seconds, strike, settings, rate, noteSeconds) {
    const hz = hzOf(midi);
    const out = new Float32Array(Math.round(seconds * rate));
    let envelope = 0;
    for (let i = 0; i < out.length; i++) {
        const t = i / rate;
        if (t < 0.03) envelope = t / 0.03;
        else if (t >= noteSeconds * 0.92) envelope += (0 - envelope) / (0.05 * rate);
        else if (t >= 0.05) envelope += (0.65 - envelope) / (0.2 * rate);
        const w = 2 * Math.PI * hz * t;
        out[i] = 0.35 * envelope * (Math.sin(w) + 0.3 * Math.sin(2 * w) + 0.12 * Math.sin(3 * w));
    }
    return out;
}

// ---------------------------------------------------------------- models and instruments

/** Each model: how it renders a note, and the settings an ear can turn. */
export const MODELS = {
    string: {
        render: renderString,
        controls: {
            sustain: { label: "Sustain", hint: "seconds the note rings", min: 0.5, max: 12, step: 0.1 },
            highs: { label: "Highs", hint: "seconds the brightness rings", min: 0.05, max: 4, step: 0.05 },
            pickTone: { label: "Pick tone", hint: "thumb to hard pick, in hertz", min: 300, max: 9000, step: 100 },
            pickPlace: { label: "Pick place", hint: "bridge to middle of the string", min: 0.04, max: 0.5, step: 0.01 },
            pickNoise: { label: "Pick noise", hint: "clean to scratchy", min: 0, max: 1, step: 0.05 },
            body: { label: "Body", hint: "solid to hollow", min: 0, max: 4, step: 0.1 },
            bloom: { label: "Bloom", hint: "milliseconds to speak", min: 0, max: 40, step: 1 },
            release: { label: "Release", hint: "seconds to fade when let go", min: 0.02, max: 0.6, step: 0.01 },
        },
    },
    hammer: {
        render: renderHammer,
        controls: {
            sustain: { label: "Sustain", hint: "seconds middle C rings", min: 1, max: 20, step: 0.5 },
            fade: { label: "Highs fade", hint: "how much sooner highs fade", min: 0, max: 4, step: 0.1 },
            hammer: { label: "Hammer", hint: "soft felt to hard, in hertz", min: 300, max: 6000, step: 100 },
            bloom: { label: "Bloom", hint: "milliseconds to speak", min: 1, max: 40, step: 1 },
            knock: { label: "Knock", hint: "the thump of the key", min: 0, max: 6, step: 0.1 },
            detune: { label: "Detune", hint: "cents between paired strings", min: 0, max: 8, step: 0.1 },
            stiffness: { label: "Stiffness", hint: "pure to bell-like", min: 0, max: 6, step: 0.1 },
            release: { label: "Release", hint: "seconds to fade when let go", min: 0.02, max: 0.8, step: 0.01 },
            softHammer: { label: "Soft hammer", hint: "share of the hammer left at the softest", min: 0.02, max: 1, step: 0.01 },
            softSustain: { label: "Soft sustain", hint: "times the sustain at the softest", min: 0.5, max: 8, step: 0.1 },
            softDetune: { label: "Soft detune", hint: "share of the detune left at the softest", min: 0.02, max: 1, step: 0.01 },
        },
    },
    tone: { render: renderTone, isLengthBound: true, controls: {} },
};

/** The soft settings of a hammer that keeps its sound at every strike. */
const EVEN_TOUCH = { softHammer: 1, softSustain: 1, softDetune: 1 };

/** Each instrument: its model, the settings it starts from, and the seconds between the notes of a chord. */
export const INSTRUMENTS = {
    guitar: {
        label: "Guitar",
        model: "string",
        strum: 0.008,
        settings: { sustain: 5, highs: 0.6, pickTone: 3000, pickPlace: 0.18, pickNoise: 0.25, body: 1.2, bloom: 0, release: 0.12 },
    },
    brushedGuitar: {
        label: "Brushed guitar",
        model: "string",
        strum: 0.008,
        settings: { sustain: 5, highs: 0.6, pickTone: 1600, pickPlace: 0.25, pickNoise: 0.05, body: 0.4, bloom: 12, release: 0.12 },
    },
    keyboard: {
        label: "Keyboard",
        model: "hammer",
        strum: 0,
        settings: { sustain: 9, fade: 0.4, hammer: 2000, bloom: 4, knock: 1.2, detune: 1.2, stiffness: 1, release: 0.15, ...EVEN_TOUCH },
    },
    piano: {
        label: "Piano",
        model: "hammer",
        strum: 0,
        settings: {
            sustain: 5, fade: 0.5, hammer: 2300, bloom: 5, knock: 4.7, detune: 3.3, stiffness: 1.9, release: 0.15,
            softHammer: 0.12, softSustain: 4, softDetune: 0.25,
        },
    },
    bass: {
        label: "Bass",
        model: "string",
        strum: 0,
        settings: { sustain: 5, highs: 0.25, pickTone: 900, pickPlace: 0.25, pickNoise: 0.15, body: 0, bloom: 0, release: 0.08 },
    },
    tone: { label: "Today's tone", model: "tone", strum: 0, settings: { release: 0.3 } },
};

/**
 * The samples of [midi] on [instrument] with [settings], struck at [strike] from 0 to 1, at [rate]. A model rings for
 * [seconds] whatever the note's length, and the player lets it go; the tone alone is shaped by [noteSeconds].
 */
export function renderNote(instrument, settings, midi, strike, rate, seconds, noteSeconds) {
    return MODELS[INSTRUMENTS[instrument].model].render(midi, seconds, strike, settings, rate, noteSeconds);
}
