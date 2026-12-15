// The lab's page: instruments, their settings, the phrases that try them, and a keyboard.
import { el } from "../lab.js";
import { INSTRUMENTS, MODELS, renderNote } from "./synth.js";
import { PHRASES } from "./phrases.js";

const SAVED = "synth-lab";
const RING_SECONDS = 4;
const NOTE_GAIN = 0.4;
const AHEAD_SECONDS = 0.3;

const byId = id => document.getElementById(id);
const saved = JSON.parse(localStorage.getItem(SAVED) ?? "{}");
const settings = Object.fromEntries(Object.entries(INSTRUMENTS)
    .map(([id, it]) => [id, { ...it.settings, ...saved[id] }]));
let chosen = "guitar";

// ---------------------------------------------------------------- sounding notes

let context = null;
let output = null;
const rendered = new Map();

function startContext() {
    if (!context) {
        context = new AudioContext();
        output = context.createDynamicsCompressor();
        // only a guard against many loud notes at once
        output.threshold.value = -6;
        output.ratio.value = 12;
        output.connect(context.destination);
    }
    context.resume();
    return context;
}

/** The buffer of a note, rendered once for its settings. */
function bufferOf(instrument, midi, strike, noteSeconds) {
    const model = MODELS[INSTRUMENTS[instrument].model];
    const length = model.isLengthBound ? noteSeconds : 0;
    const key = [instrument, midi, strike, length, JSON.stringify(settings[instrument])].join("|");
    let buffer = rendered.get(key);
    if (!buffer) {
        const seconds = length ? length + 0.3 : RING_SECONDS;
        const samples = renderNote(instrument, settings[instrument], midi, strike, context.sampleRate, seconds, length);
        buffer = context.createBuffer(1, samples.length, context.sampleRate);
        buffer.copyToChannel(samples, 0);
        if (rendered.size > 400) rendered.clear();
        rendered.set(key, buffer);
    }
    return buffer;
}

/** Sounds [midi] at [start], let go after [noteSeconds], or held until the function returned is called. */
function sound(bus, instrument, midi, strike, start, noteSeconds) {
    const source = context.createBufferSource();
    source.buffer = bufferOf(instrument, midi, strike, noteSeconds ?? 2);
    const gain = context.createGain();
    gain.gain.value = NOTE_GAIN * (0.35 + 0.65 * strike);
    source.connect(gain).connect(bus);
    source.start(start);
    const release = time => {
        const fade = settings[instrument].release;
        gain.gain.setTargetAtTime(0, time, fade / 3);
        source.stop(time + fade * 2);
    };
    if (noteSeconds != null && !MODELS[INSTRUMENTS[instrument].model].isLengthBound) release(start + noteSeconds);
    return () => release(context.currentTime);
}

// ---------------------------------------------------------------- phrases

let playing = null;

function stop() {
    if (!playing) return;
    clearInterval(playing.timer);
    playing.bus.disconnect();
    playing = null;
    drawPhrases();
}

function play(phrase) {
    stop();
    startContext();
    const bus = context.createGain();
    bus.connect(output);
    const beat = 60 / phrase.bpm;
    const notes = [...phrase.notes].sort((a, b) => a.beat - b.beat);
    const eachNote = act => notes.forEach(note => note.midis.forEach(midi =>
        act(note.instrument ?? chosen, midi, note.strike, note.beats * beat)));
    eachNote(bufferOf);
    playing = { phrase, bus, warm: () => eachNote(bufferOf) };
    let round = context.currentTime + 0.1;
    let next = 0;
    const schedule = () => {
        while (true) {
            if (next === notes.length) {
                if (!byId("loop").checked) {
                    if (context.currentTime > round + phrase.beats * beat + 1) stop();
                    return;
                }
                next = 0;
                round += phrase.beats * beat;
            }
            const note = notes[next];
            const start = round + note.beat * beat;
            if (start > context.currentTime + AHEAD_SECONDS) return;
            const instrument = note.instrument ?? chosen;
            const spread = INSTRUMENTS[instrument].strum;
            note.midis.forEach((midi, i) => {
                const late = i * spread;
                sound(bus, instrument, midi, note.strike, Math.max(start, context.currentTime) + late,
                    Math.max(note.beats * beat - late, 0.05));
            });
            next++;
        }
    };
    schedule();
    playing.timer = setInterval(schedule, 50);
    drawPhrases();
}

function drawPhrases() {
    byId("phrases").replaceChildren(...PHRASES.map(phrase => {
        const isPlaying = playing?.phrase === phrase;
        return el("button", {
            class: "phrase",
            "aria-pressed": String(isPlaying),
            onClick: () => isPlaying ? stop() : play(phrase),
        }, phrase.name, el("small", {}, phrase.note));
    }));
}

// ---------------------------------------------------------------- instruments and settings

function drawInstruments() {
    byId("instruments").replaceChildren(...Object.entries(INSTRUMENTS).map(([id, instrument]) => el("button", {
        "aria-pressed": String(id === chosen),
        onClick: () => {
            chosen = id;
            drawInstruments();
            drawSettings();
            playing?.warm();
        },
    }, instrument.label)));
}

let warming = 0;

function drawSettings() {
    const controls = Object.entries(MODELS[INSTRUMENTS[chosen].model].controls);
    const mine = settings[chosen];
    byId("settings").replaceChildren(...controls.map(([name, control]) => {
        const value = el("output", {}, String(mine[name]));
        return el("label", { class: "setting" },
            el("span", {}, control.label, " ", el("small", {}, control.hint)),
            value,
            el("input", {
                type: "range", min: control.min, max: control.max, step: control.step, value: mine[name],
                onInput: event => {
                    mine[name] = Number(event.target.value);
                    value.textContent = String(mine[name]);
                    localStorage.setItem(SAVED, JSON.stringify(settings));
                    clearTimeout(warming);
                    warming = setTimeout(() => playing?.warm(), 80);
                },
            }));
    }), controls.length ? "" : el("small", {}, "The three harmonics the studio sounds now, for comparison."));
}

byId("reset").addEventListener("click", () => {
    Object.assign(settings[chosen], INSTRUMENTS[chosen].settings);
    localStorage.setItem(SAVED, JSON.stringify(settings));
    drawSettings();
    playing?.warm();
});

byId("copy").addEventListener("click", async event => {
    const { tone, ...mine } = settings;
    await navigator.clipboard.writeText(JSON.stringify(mine, null, 4));
    event.target.textContent = "Copied";
    setTimeout(() => { event.target.textContent = "Copy all"; }, 1200);
});

// ---------------------------------------------------------------- the keyboard

const LOWEST = 36;
const HIGHEST = 84;
const COMPUTER_KEYS = "awsedftgyhujk";
let octave = 60;
const held = new Map();

function press(midi, strike = 0.6) {
    if (held.has(midi)) return;
    startContext();
    held.set(midi, sound(output, chosen, midi, strike, context.currentTime));
    document.querySelector(`[data-midi="${midi}"]`)?.classList.add("down");
}

function letGo(midi) {
    held.get(midi)?.();
    held.delete(midi);
    document.querySelector(`[data-midi="${midi}"]`)?.classList.remove("down");
}

for (let midi = LOWEST; midi <= HIGHEST; midi++) {
    const isBlack = [1, 3, 6, 8, 10].includes(midi % 12);
    byId("keyboard").append(el("div", {
        class: isBlack ? "key black" : "key",
        "data-midi": midi,
        // lower on the key strikes harder
        onPointerdown: event => {
            event.target.releasePointerCapture(event.pointerId);
            press(midi, 0.2 + 0.8 * event.offsetY / event.target.offsetHeight);
        },
        onPointerenter: event => { if (event.buttons) press(midi); },
        onPointerleave: () => letGo(midi),
        onPointerup: () => letGo(midi),
    }));
}

const pressed = new Map();
const showOctave = () => { byId("octave").textContent = `A plays C${octave / 12 - 1}.`; };

addEventListener("keydown", event => {
    if (event.repeat || event.ctrlKey || event.metaKey || event.altKey) return;
    if (event.key === "z" || event.key === "x") {
        octave = Math.min(72, Math.max(24, octave + (event.key === "x" ? 12 : -12)));
        return showOctave();
    }
    const step = COMPUTER_KEYS.indexOf(event.key);
    if (step < 0) return;
    pressed.set(event.key, octave + step);
    press(octave + step);
});
addEventListener("keyup", event => {
    if (!pressed.has(event.key)) return;
    letGo(pressed.get(event.key));
    pressed.delete(event.key);
});
addEventListener("blur", () => [...held.keys()].forEach(letGo));

drawInstruments();
drawSettings();
drawPhrases();
showOctave();
