import { el } from "../../webLab/lab.js";

const ROOT = "../../../data/band/takes";
const LANES = { ruler: 0, beats: 22, chords: 62, key: 134, roll: 156, drums: 476, end: 520 };
const ROLL_LOW = 28, ROLL_HIGH = 84;
const COLORS = {
    truth: "rgba(238, 230, 230, 0.55)",
    band: "rgb(26, 188, 200)",
    miss: "rgb(255, 99, 132)",
    gold: "rgb(200, 178, 87)",
    keys: "rgba(158, 87, 200, 0.55)",
    harmony: "rgb(236, 46, 106)",
    sung: "rgb(99, 255, 132)",
    drums: "rgba(238, 230, 230, 0.7)",
    rest: "rgba(255, 240, 32, 0.07)",
};
const STEM_LABELS = { performer: "Performer", drums: "Drums", click: "Click", bass: "Bass", keys: "Keys", harmony: "Harmony" };

const state = { index: {}, current: null, data: null, zoom: 90, buffers: {}, gains: {}, muted: {}, ctx: null, sources: [], startedAt: 0, offset: 0, playing: false };

async function main() {
    state.index = await (await fetch(`${ROOT}/index.json`)).json();
    drawTakes();
    const first = new URLSearchParams(location.search).get("take") ?? Object.keys(state.index)[0];
    await open(first);
}

function drawTakes() {
    const nav = document.getElementById("takes");
    nav.replaceChildren(...Object.entries(state.index).map(([name, take]) => el("button", {
        class: "take",
        "aria-current": String(name === state.current),
        onClick: () => open(name),
    }, el("b", {}, name), el("small", {}, take.note))));
}

async function open(name) {
    stop();
    state.current = name;
    drawTakes();
    history.replaceState(null, "", `?take=${name}`);
    const take = state.index[name];
    state.data = await (await fetch(`${ROOT}/${name}/timeline.json`)).json();
    state.ctx ??= new AudioContext();
    state.buffers = {};
    await Promise.all(["performer", ...take.stems].map(async stem => {
        const bytes = await (await fetch(`${ROOT}/${name}/${stem}.wav`)).arrayBuffer();
        state.buffers[stem] = await state.ctx.decodeAudioData(bytes);
    }));
    state.offset = 0;
    drawStage(take);
}

function drawStage(take) {
    const stage = document.getElementById("stage");
    const canvas = el("canvas");
    const scroller = el("div", { class: "timeline" }, canvas);
    const time = el("span", { class: "time" });
    const transport = el("div", { class: "transport" },
        el("button", { onClick: () => state.playing ? pause() : play() }, "Play / Pause"),
        el("button", { onClick: () => { stop(); state.offset = 0; } }, "Rewind"),
        ...Object.keys(state.buffers).map(stem => el("button", {
            "aria-pressed": String(!state.muted[stem]),
            onClick: event => {
                state.muted[stem] = !state.muted[stem];
                event.currentTarget.setAttribute("aria-pressed", String(!state.muted[stem]));
                if (state.gains[stem]) state.gains[stem].gain.value = state.muted[stem] ? 0 : 1;
            },
        }, STEM_LABELS[stem] ?? stem)),
        el("button", { onClick: () => { state.zoom *= 1.4; paint(); } }, "Zoom +"),
        el("button", { onClick: () => { state.zoom /= 1.4; paint(); } }, "Zoom −"),
        time,
    );
    const scores = take.scores;
    const chip = (label, value) => value == null ? null : el("span", { class: "chip" }, el("span", {}, `${label} `), value);
    const pct = v => v == null ? null : `${Math.round(v * 100)}%`;
    const chips = el("div", { class: "chips" },
        chip("beat error", scores.beatMaeMs == null ? null : `${scores.beatMaeMs} ms`),
        chip("bass on chord tones", pct(scores.bass)),
        chip("keys on chord tones", pct(scores.keys)),
        chip("harmony consonant", pct(scores.harmony)),
        chip("melody notes harmonized", pct(scores.harmonyCover)),
        chip("harmony lag", scores.harmonyLagMs == null ? null : `${scores.harmonyLagMs} ms`),
        chip("band stops after the end", `${scores.endBeat} s`),
        chip("false rests", scores.falseRests),
        chip("styles", `keys ${take.settings.keys_style}, harmony ${take.settings.harmony_style}, bass ${take.settings.bass_style}`),
    );
    const legend = el("div", { class: "legend" },
        ...[["truth", "performer's truth"], ["band", "band beats"], ["gold", "bass / band chord"], ["keys", "keys"],
            ["harmony", "harmony"], ["sung", "sung note confirmed"], ["miss", "miss"], ["rest", "band lays out"]]
            .map(([color, label]) => el("span", {}, el("i", { style: `background: ${COLORS[color]}` }), label)));
    stage.replaceChildren(transport, chips, scroller, legend);
    const paint = () => drawTimeline(canvas, scroller);
    paint();
    canvas.onclick = event => {
        const rect = canvas.getBoundingClientRect();
        seek((event.clientX - rect.left) / state.zoom);
    };
    state.view = { canvas, scroller, time };
}

function tick() {
    const view = state.view;
    if (view) {
        const now = position();
        view.time.textContent = `${now.toFixed(1)} s`;
        drawPlayhead(view.canvas, now);
        if (state.playing) {
            const x = now * state.zoom;
            if (x > view.scroller.scrollLeft + view.scroller.clientWidth * 0.8 || x < view.scroller.scrollLeft) {
                view.scroller.scrollLeft = x - view.scroller.clientWidth * 0.2;
            }
        }
    }
    requestAnimationFrame(tick);
}

let base = null;

function drawTimeline(canvas, scroller) {
    const d = state.data;
    const seconds = state.buffers.performer.duration;
    const width = Math.ceil(seconds * state.zoom);
    const height = LANES.end;
    const ratio = devicePixelRatio;
    canvas.width = width * ratio;
    canvas.height = height * ratio;
    canvas.style.width = `${width}px`;
    canvas.style.height = `${height}px`;
    const g = canvas.getContext("2d");
    g.scale(ratio, ratio);
    const x = t => t * state.zoom;
    const y = midi => LANES.roll + (ROLL_HIGH - midi) / (ROLL_HIGH - ROLL_LOW) * (LANES.drums - LANES.roll - 8);
    g.font = "12px Fira Sans, sans-serif";
    g.textBaseline = "middle";

    // rests
    g.fillStyle = COLORS.rest;
    for (const k of d.resting) g.fillRect(x(d.beats[k]), 0, x(d.beats[k + 1] ?? d.beats[k]) - x(d.beats[k]), height);

    // ruler: band bars
    const bpb = d.truth.beatsPerBar;
    g.fillStyle = COLORS.truth;
    d.beats.forEach((b, k) => {
        if ((k - d.downbeat) % bpb !== 0) return;
        g.fillRect(x(b), 0, 1, height);
        g.fillText(String((k - d.downbeat) / bpb + 1), x(b) + 3, 10);
    });
    g.fillStyle = COLORS.band;
    g.fillText("band joins", x(d.beats[d.join]) + 16, 10);
    g.fillRect(x(d.beats[d.join]), 0, 2, LANES.beats);

    // beats: truth above, band below, error joined
    const truthBeats = d.truth.beats;
    for (const t of truthBeats) {
        g.fillStyle = COLORS.truth;
        g.fillRect(x(t), LANES.beats, 1, 16);
        const nearest = d.beats.reduce((a, b) => Math.abs(b - t) < Math.abs(a - t) ? b : a);
        const miss = Math.abs(nearest - t) > 0.06;
        g.strokeStyle = miss ? COLORS.miss : COLORS.band;
        g.beginPath();
        g.moveTo(x(t), LANES.beats + 16);
        g.lineTo(x(nearest), LANES.beats + 24);
        g.stroke();
    }
    g.fillStyle = COLORS.band;
    for (const b of d.beats) g.fillRect(x(b), LANES.beats + 24, 1, 14);

    // chords: truth, heard, played
    for (const c of d.truth.chords) {
        g.strokeStyle = COLORS.truth;
        g.strokeRect(x(c.start) + 1, LANES.chords, x(c.end) - x(c.start) - 2, 20);
        g.fillStyle = COLORS.truth;
        g.fillText(name(c.root, c.quality), x(c.start) + 4, LANES.chords + 10);
    }
    const truthAt = t => d.truth.chords.find(c => c.start <= t && t < c.end);
    let previous = null;
    d.beats.forEach((b, k) => {
        const played = d.chords[k];
        const next = d.beats[k + 1] ?? b;
        if (played && k >= d.join && !d.resting.includes(k)) {
            const truth = truthAt(b + 0.1);
            const right = !d.truth.chords.length || (truth && name(truth.root, truth.quality) === played);
            g.fillStyle = right ? "rgba(200, 178, 87, 0.35)" : "rgba(255, 99, 132, 0.45)";
            g.fillRect(x(b) + 1, LANES.chords + 46, x(next) - x(b) - 2, 22);
            if (played !== previous) {
                g.fillStyle = "white";
                g.fillText(played, x(b) + 4, LANES.chords + 57);
            }
        }
        previous = played;
        const heard = d.heardChords[k];
        if (heard && heard !== d.heardChords[k - 1]) {
            g.fillStyle = COLORS.truth;
            g.fillText(heard, x(b) + 4, LANES.chords + 34);
        }
    });
    // key
    d.keys.forEach((key, k) => {
        if (key && key !== d.keys[k - 1]) {
            g.fillStyle = COLORS.gold;
            g.fillText(`key ${key}`, x(d.beats[k]) + 4, LANES.key + 10);
        }
    });

    // roll
    g.fillStyle = "rgba(238, 230, 230, 0.04)";
    for (let m = ROLL_LOW; m <= ROLL_HIGH; m++) if ([1, 3, 6, 8, 10].includes(m % 12)) g.fillRect(0, y(m) - 2.5, width, 5);
    g.strokeStyle = COLORS.truth;
    for (const n of d.truth.melody) g.strokeRect(x(n.start), y(n.midi) - 3, x(n.end) - x(n.start), 6);
    const box = (notes, color, h = 5) => {
        g.fillStyle = color;
        for (const n of notes ?? []) g.fillRect(x(n.start), y(n.midi) - h / 2, Math.max(2, x(n.end) - x(n.start)), h);
    };
    box(d.parts.keys, COLORS.keys);
    box(d.parts.bass, COLORS.gold);
    box(d.parts.harmony, COLORS.harmony);
    g.fillStyle = COLORS.sung;
    for (const n of d.sung) g.fillRect(x(n.start), y(n.midi) - 4, 2, 8);

    // drums
    const pieces = { crash: 0, hat: 1, open: 1, snare: 2, rim: 2, tom: 3, kick: 4, click: 2 };
    g.fillStyle = COLORS.drums;
    for (const n of d.parts.drums ?? d.parts.click ?? []) {
        const r = 1.5 + 2 * n.velocity;
        g.beginPath();
        g.arc(x(n.start), LANES.drums + 6 + pieces[n.kind] * 9, r, 0, Math.PI * 2);
        g.fill();
    }
    base = g.getImageData(0, 0, canvas.width, canvas.height);
}

function drawPlayhead(canvas, t) {
    if (!base) return;
    const g = canvas.getContext("2d");
    g.save();
    g.setTransform(1, 0, 0, 1, 0, 0);
    g.putImageData(base, 0, 0);
    g.restore();
    g.fillStyle = "white";
    g.fillRect(t * state.zoom, 0, 2, LANES.end);
}

function name(root, quality) {
    return ["C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B"][root] + (quality === "min" ? "m" : "");
}

function position() {
    return state.playing ? state.offset + state.ctx.currentTime - state.startedAt : state.offset;
}

function play() {
    const ctx = state.ctx;
    ctx.resume();
    state.sources = [];
    state.gains = {};
    state.startedAt = ctx.currentTime + 0.05;
    for (const [stem, buffer] of Object.entries(state.buffers)) {
        const source = ctx.createBufferSource();
        source.buffer = buffer;
        const gain = ctx.createGain();
        gain.gain.value = state.muted[stem] ? 0 : 1;
        source.connect(gain).connect(ctx.destination);
        source.start(state.startedAt, state.offset);
        state.sources.push(source);
        state.gains[stem] = gain;
    }
    state.playing = true;
}

function pause() {
    state.offset = position();
    stop();
}

function stop() {
    for (const source of state.sources) source.stop();
    state.sources = [];
    state.playing = false;
}

function seek(t) {
    const playing = state.playing;
    stop();
    state.offset = Math.max(0, t);
    if (playing) play();
}

main();
requestAnimationFrame(tick);
