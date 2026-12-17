// Records takes for the cancel lab: a click, two layers over it, then the same output again in silence. With ?simulate
// in the address, the mic is the page's own output through a filter and a delay, and an oscillator performs.

const PRE_SECONDS = 0.5;
const TAIL_SECONDS = 1;
const HUSH_SECONDS = 2;
const MAX_REPLAYS = 3;
const DROPOUT_FRAMES = 64;
const MIN_PROMINENCE_DB = 20;
const FADE_SECONDS = 0.005;
const isSimulated = new URLSearchParams(location.search).has("simulate");

const $ = id => document.getElementById(id);
const form = $("settings");
let rig = null;
let sweep = null;
let latencyFrames = null;
let stopRun = null;

const rms = (samples, from = 0, to = samples.length) => {
    let sum = 0;
    for (let i = from; i < to; i++) sum += samples[i] ** 2;
    return Math.sqrt(sum / Math.max(1, to - from));
};
const toDb = level => 20 * Math.log10(Math.max(level, 1e-6));
const peakOf = samples => samples.reduce((peak, it) => Math.max(peak, Math.abs(it)), 0);
/** The stretches of exact silence in samples, which a live mic never gives, as [start, frames] pairs. */
function dropoutsOf(samples) {
    const found = [];
    let start = null;
    for (let i = 0; i <= samples.length; i++) {
        if (i < samples.length && samples[i] === 0) start ??= i;
        else {
            if (start !== null && i - start >= DROPOUT_FRAMES) found.push([start, i - start]);
            start = null;
        }
    }
    return found;
}
const say = (text, isWarning = false) => {
    $("status").textContent = text;
    $("status").classList.toggle("warning", isWarning);
};

function showStage(index) {
    [...$("stages").children].forEach((it, i) => it.classList.toggle("active", i === index));
}

/** Opens the mic and the worklet, once. */
async function openRig() {
    if (rig) {
        await rig.context.resume();
        return rig;
    }
    const context = new AudioContext();
    await context.audioWorklet.addModule("gather-worklet.js");
    const node = new AudioWorkletNode(context, "gather", { outputChannelCount: [1] });
    node.connect(context.destination);
    let performer = null;
    let mic = { label: "simulated", processing: {} };
    if (isSimulated) {
        const delay = new DelayNode(context, { delayTime: 0.04 });
        const tone = new BiquadFilterNode(context, { type: "lowpass", frequency: 6000 });
        const level = new GainNode(context, { gain: 0.5 });
        node.connect(delay).connect(tone).connect(level).connect(node);
        performer = new GainNode(context, { gain: 0 });
        const voice = new OscillatorNode(context, { type: "sawtooth", frequency: 220 });
        voice.connect(performer).connect(node);
        voice.start();
    } else {
        const stream = await navigator.mediaDevices.getUserMedia({
            audio: { echoCancellation: false, noiseSuppression: false, autoGainControl: false },
        });
        const track = stream.getAudioTracks()[0];
        const { echoCancellation, noiseSuppression, autoGainControl, sampleRate } = track.getSettings();
        mic = { label: track.label, sampleRate, processing: { echoCancellation, noiseSuppression, autoGainControl } };
        context.createMediaStreamSource(stream).connect(node);
    }
    await context.resume();
    // the first moments of an opened mic can be silence or settling
    await new Promise(done => setTimeout(done, 500));
    rig = { context, node, mic, performer, rate: context.sampleRate };
    return rig;
}

/** Plays program through the worklet, telling onFrame how far it is, and gives { mic, output, gaps }. */
function play(program, options = {}, onFrame = () => {}, onProbe = () => {}) {
    const { node } = rig;
    return new Promise((resolve, reject) => {
        stopRun = () => {
            node.port.postMessage(null);
            reject(new DOMException("Stopped", "AbortError"));
        };
        node.port.onmessage = ({ data }) => {
            if (data.at !== undefined) onFrame(data.at);
            else if (data.probe) onProbe(data.probe);
            else resolve(data);
        };
        node.port.postMessage({ program, latency: 0, layer: null, ...options });
    });
}

/** The clicks of a stage's beats from each of starts, drawn with the app's own drum shapes. */
async function renderClicks({ rate, length, starts, beatFrames, beatsPerStage, beats, sound }) {
    const context = new OfflineAudioContext(1, length, rate);
    const noise = context.createBuffer(1, rate, rate);
    const samples = noise.getChannelData(0);
    for (let i = 0; i < samples.length; i++) samples[i] = Math.random() * 2 - 1;

    const fade = (start, decay, level) => {
        const gain = context.createGain();
        gain.gain.setValueAtTime(level, start);
        gain.gain.exponentialRampToValueAtTime(0.001, start + decay);
        gain.connect(context.destination);
        return gain;
    };
    const hiss = (start, type, frequency, decay, level) => {
        const source = new AudioBufferSourceNode(context, { buffer: noise });
        source.connect(new BiquadFilterNode(context, { type, frequency })).connect(fade(start, decay, level));
        source.start(start);
        source.stop(start + decay + 0.05);
    };
    const tone = (start, type, from, to, drop, decay, level) => {
        const source = new OscillatorNode(context, { type, frequency: from });
        source.frequency.setValueAtTime(from, start);
        source.frequency.exponentialRampToValueAtTime(to, start + drop);
        source.connect(fade(start, decay, level));
        source.start(start);
        source.stop(start + decay + 0.05);
    };

    for (const stageStart of starts) {
        for (let beat = 0; beat < beatsPerStage; beat++) {
            const start = (stageStart + Math.round(beat * beatFrames)) / rate;
            const inMeasure = beat % beats;
            const scale = 1.3 * (inMeasure === 0 ? 1 : 0.7);
            if (sound === "sticks") {
                hiss(start, "bandpass", 3000, 0.04, 0.3 * scale);
                tone(start, "triangle", 2200, 2200, 0.01, 0.025, 0.12 * scale);
            } else {
                hiss(start, "highpass", 7000, 0.05, 0.12 * scale);
                if (inMeasure % 2 === 0) tone(start, "sine", 150, 50, 0.1, 0.4, 0.5 * scale);
                else {
                    hiss(start, "highpass", 1000, 0.18, 0.25 * scale);
                    tone(start, "triangle", 180, 180, 0.01, 0.1, 0.15 * scale);
                }
            }
        }
    }
    return (await context.startRendering()).getChannelData(0).slice();
}

/** The app's calibration sweep, with a second of silence after it. */
function sweepOf(rate) {
    const seconds = 3;
    const count = seconds * rate;
    const growth = Math.log(20000 / 20);
    const out = new Float32Array(count + rate);
    for (let i = 0; i < count; i++) {
        const phase = 2 * Math.PI * 20 * seconds / growth * (Math.exp(i / count * growth) - 1);
        out[i] = 0.25 * Math.sin(phase) * Math.min(1, Math.min(i, count - 1 - i) / (0.05 * rate));
    }
    return out;
}

async function post(path, body, headers = {}) {
    const response = await fetch(path, { method: "POST", body, headers });
    if (!response.ok) throw new Error(`${path}: ${await response.text()}`);
    return response.json();
}

/** The frames from output to mic, or null when the mic does not hear it. */
async function latencyOf({ output, mic }) {
    const both = new Float32Array(mic.length * 2);
    both.set(output);
    both.set(mic, mic.length);
    const { frames, prominenceDb } = await post("/latency", both.buffer, { "X-Rate": rig.rate });
    return prominenceDb < MIN_PROMINENCE_DB ? null : frames;
}

async function measure() {
    say("Measuring. Stay quiet.");
    const { rate } = await openRig();
    sweep = await play(sweepOf(rate));
    latencyFrames = await latencyOf(sweep);
    if (latencyFrames === null) {
        say("The mic did not hear the sweep. Check the speakers and the mic, then measure again.", true);
        return;
    }
    say(`Latency ${(1000 * latencyFrames / rate).toFixed(1)} ms. Ready to record. Keep the mic where it is from here on.`);
}

async function record() {
    if (!form.reportValidity()) return;
    const settings = Object.fromEntries(new FormData(form));
    const bpm = Number(settings.bpm);
    const beats = Number(settings.beats);
    const measures = Number(settings.measures);
    const { context, rate, mic, performer } = await openRig();

    const beatFrames = rate * 60 / bpm;
    const beatsPerStage = beats * measures;
    const pre = Math.round(PRE_SECONDS * rate);
    const stage = Math.round(beatFrames * beatsPerStage);
    const stageStarts = [pre, pre + stage, pre + 2 * stage];
    const length = pre + 3 * stage + Math.round(TAIL_SECONDS * rate);
    const isClickThrough = settings.clickThrough === "on";
    const clicks = await renderClicks({
        rate, length, beatFrames, beatsPerStage, beats, sound: settings.sound,
        starts: isClickThrough ? stageStarts : stageStarts.slice(0, 2),
    });
    const layer = {
        start: stageStarts[1], end: stageStarts[2], to: stageStarts[2],
        gain: Number(settings.gain), fade: FADE_SECONDS * rate,
    };

    const lines = ["Listen to the click. Stay quiet.", "Play layer 1.", "Play layer 2 over it."];
    const follow = at => {
        const index = Math.floor((at - pre) / stage);
        if (at < pre || index > 2) {
            $("beat").textContent = "";
            return;
        }
        showStage(index);
        say(lines[index]);
        const beat = Math.floor((at - pre - index * stage) / beatFrames);
        $("beat").textContent = `${Math.floor(beat / beats) + 1} . ${beat % beats + 1}`;
    };
    if (performer) {
        performer.gain.setValueAtTime(0.1, context.currentTime + (pre + stage) / rate);
        performer.gain.setValueAtTime(0, context.currentTime + (pre + 3 * stage) / rate);
    }
    // a browser may change its latency between recordings, so the take's is read from its own count-in
    let takeLatency = null;
    const take = await play(clicks, { layer, latency: latencyFrames, probe: pre + Math.round(0.8 * stage) }, follow, async probe => {
        takeLatency = await latencyOf(probe).catch(() => null);
        if (takeLatency !== null) rig.node.port.postMessage({ latency: takeLatency });
    });

    showStage(3);
    $("beat").textContent = "";
    say("Hush. The same output plays again: stay silent and still.");
    await new Promise(done => setTimeout(done, HUSH_SECONDS * 1000));
    let replay = null;
    let replays = 0;
    while (replays < MAX_REPLAYS && (replay === null || (!isSimulated && dropoutsOf(replay.mic).length > 0))) {
        if (replays > 0) say("The mic dropped out, so it plays once more. Stay silent and still.");
        replay = await play(take.output.slice());
        replays++;
    }
    showStage(-1);
    say("Saving.");

    const noiseDb = toDb(rms(replay.mic, 0, pre));
    const bleedDb = toDb(rms(replay.mic, pre, pre + 3 * stage));
    const takeDb = toDb(rms(take.mic, pre + stage, pre + 3 * stage));
    const stamp = new Date().toISOString().slice(0, 19).replaceAll(":", "-");
    const slug = settings.name.toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "") || "take";
    const id = `${stamp}-${slug}`;
    const about = {
        name: settings.name, notes: settings.notes, isSimulated, sampleRate: rate, bpm, beats, measuresPerStage: measures,
        sound: settings.sound, isClickThrough, layerGain: layer.gain,
        latencyFrames: takeLatency ?? latencyFrames, isLatencyFromTake: takeLatency !== null, sweepLatencyFrames: latencyFrames, replays,
        // a simulated mic is silent wherever the page is
        dropouts: isSimulated ? {} : { sweep: dropoutsOf(sweep.mic), take: dropoutsOf(take.mic), replay: dropoutsOf(replay.mic) },
        preFrames: pre, stageFrames: stage, stageStarts, leadSeconds: (pre + stage) / rate,
        mic, baseLatency: context.baseLatency, outputLatency: context.outputLatency, userAgent: navigator.userAgent,
        gaps: { sweep: sweep.gaps, take: take.gaps, replay: replay.gaps },
        peaks: { mic: peakOf(take.mic), output: peakOf(take.output), replay: peakOf(replay.mic) },
        noiseDb, bleedDb, takeDb,
    };
    const files = {
        "mic.wav": take.mic, "output.wav": take.output, "replay.wav": replay.mic,
        "sweep-mic.wav": sweep.mic, "sweep-output.wav": sweep.output,
    };
    for (const [file, samples] of Object.entries(files)) await post(`/takes/${id}/${file}`, samples, { "X-Rate": rate });
    const { folder } = await post(`/takes/${id}/take.json`, JSON.stringify(about));
    showResult(id, about);
    say(`Saved to ${folder}`);
}

function showResult(id, about) {
    const facts = [`Bleed ${about.bleedDb.toFixed(0)} dB, room noise ${about.noiseDb.toFixed(0)} dB, playing with bleed ${about.takeDb.toFixed(0)} dB`];
    const warnings = [];
    if (about.peaks.mic > 0.98) warnings.push("The mic clipped. Lower its gain and record again.");
    if (about.peaks.output > 0.98) warnings.push("The output clipped. Lower the layer 1 playback level.");
    for (const [name, found] of Object.entries(about.dropouts)) {
        if (found.length > 0) warnings.push(`The browser dropped the mic ${found.length} times in the ${name}.`);
    }
    if (!about.isLatencyFromTake) warnings.push("The count-in was too faint to read the latency from, so the sweep's was used.");
    if (about.gaps.take + about.gaps.replay > 0) warnings.push(`The audio skipped ${about.gaps.take + about.gaps.replay} times. Close other work and record again.`);
    if (Object.values(about.mic.processing).some(it => it === true)) warnings.push("The browser is still processing the mic, despite being asked not to.");
    $("result").hidden = false;
    $("result-name").textContent = about.name;
    $("facts").replaceChildren(...[...facts, ...warnings].map((text, i) => {
        const item = document.createElement("li");
        item.textContent = text;
        item.classList.toggle("warning", i >= facts.length);
        return item;
    }));
    const players = { "Mic": "mic.wav", "Output": "output.wav", "Silent replay": "replay.wav" };
    $("players").replaceChildren(...Object.entries(players).flatMap(([name, file]) => {
        const label = document.createElement("span");
        label.textContent = name;
        const audio = document.createElement("audio");
        audio.controls = true;
        audio.src = `/takes/${id}/${file}`;
        audio.setAttribute("aria-label", name);
        return [label, audio];
    }));
}

/** Runs work with the buttons held, telling of any failure. */
async function run(work) {
    $("measure").disabled = $("record").disabled = true;
    $("stop").disabled = false;
    document.querySelectorAll("audio").forEach(it => it.pause());
    try {
        await work();
    } catch (error) {
        if (rig?.performer) {
            rig.performer.gain.cancelScheduledValues(0);
            rig.performer.gain.value = 0;
        }
        say(error.name === "AbortError" ? "Stopped. Nothing was saved." : `Failed: ${error.message}`, error.name !== "AbortError");
    } finally {
        stopRun = null;
        showStage(-1);
        $("beat").textContent = "";
        $("measure").disabled = false;
        $("record").disabled = latencyFrames === null;
        $("stop").disabled = true;
    }
}

$("measure").addEventListener("click", () => run(measure));
$("record").addEventListener("click", () => run(record));
$("stop").addEventListener("click", () => stopRun?.());
form.addEventListener("submit", event => event.preventDefault());
