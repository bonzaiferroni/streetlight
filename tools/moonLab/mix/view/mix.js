// Draws the state the studio sends, and sends back what is pressed. It decides nothing: the models are in Python.
const main = document.getElementById("mix");
const iconText = {};
const iconNames = ["microphone-large", "player-stop-filled", "player-play-filled", "gear-large", "player-play-small", "trash-small"];
// the seconds a live wave spans at least, and the chunks a live level reads
const MIN_LIVE_SECONDS = 30, LEVEL_CHUNKS = 16;

function el(tag, props = {}, ...children) {
    const element = document.createElement(tag);
    for (const [name, value] of Object.entries(props)) name.startsWith("on") ? element.addEventListener(name.slice(2), value) : element.setAttribute(name, value);
    element.append(...children.filter(it => it != null));
    return element;
}

const act = (name, args = {}) => fetch("/act", { method: "POST", body: JSON.stringify({ name, args }) });
const duration = seconds => {
    const tenths = Math.round(seconds * 10);
    return `${Math.floor(tenths / 600)}:${String(Math.floor(tenths / 10) % 60).padStart(2, "0")}.${tenths % 10}`;
};

function iconButton(icon, label, onclick, props = {}) {
    const element = el("button", { class: "icon-button", "aria-label": label, onclick, ...props });
    element.innerHTML = iconText[icon];
    return element;
}

function drawPeaks(canvas, columns) {
    const scale = devicePixelRatio;
    canvas.width = canvas.clientWidth * scale;
    canvas.height = canvas.clientHeight * scale;
    const context = canvas.getContext("2d"), middle = canvas.height / 2;
    context.fillStyle = getComputedStyle(canvas).color;
    for (let x = 0; x < canvas.width; x++) {
        const [low, high] = columns(x, canvas.width) ?? [];
        if (low === undefined) break;
        context.fillRect(x, middle - high * middle, 1, Math.max((high - low) * middle, 1));
    }
}

/** The low and high of the chunks or columns of [peaks] in [start, end). */
function rangeOf(peaks, start, end) {
    let low = 0, high = 0;
    for (let i = start; i < Math.max(end, start + 1) && i * 2 < peaks.length; i++) {
        low = Math.min(low, peaks[i * 2]);
        high = Math.max(high, peaks[i * 2 + 1]);
    }
    return [low, high];
}

/** The mirror of `audioMic`: built again when its phase or wave changes, and fed in between. */
function audioMic(name, { hint, settings, status }) {
    const card = el("div", { class: "audio-mic" });
    let drawn = "", live = [], feed = () => {};
    const screenOf = view => {
        const isLive = view.phase === "Recording" || view.phase === "Busy";
        const screen = el("div", { class: `audio-mic-screen${isLive ? " live" : ""}` });
        const time = el("div", { class: "time" });
        const statusLine = el("div", { class: "status" });
        feed = () => {};
        if (view.phase === "Recording") {
            const canvas = el("canvas");
            screen.append(el("div", { class: "wave" }, canvas), time);
            feed = (it, orb) => {
                const chunks = live.length / 2, span = Math.max(MIN_LIVE_SECONDS / it.chunkSeconds, chunks);
                drawPeaks(canvas, (x, width) => {
                    const first = Math.floor(x * span / width);
                    return first < chunks ? rangeOf(live, first, Math.min(Math.floor((x + 1) * span / width), chunks)) : null;
                });
                const [low, high] = rangeOf(live, Math.max(0, chunks - LEVEL_CHUNKS), chunks);
                orb.style.setProperty("--orb-level", Math.min(Math.max(-low, high), 1));
                time.textContent = duration(it.seconds);
            };
        } else if (view.phase !== "Busy" && view.waveId) {
            const canvas = el("canvas"), playhead = el("div", { class: "playhead", hidden: "" });
            const wave = el("div", { class: "wave", onclick: event => {
                const box = wave.getBoundingClientRect();
                act("play", { mic: name, seconds: (event.clientX - box.left) / box.width * view.seconds });
            } }, canvas, playhead);
            screen.append(wave, time);
            time.textContent = duration(view.seconds);
            fetch(`/peaks/${name}`).then(it => it.json()).then(peaks => {
                const count = peaks.length / 2;
                drawPeaks(canvas, (x, width) => rangeOf(peaks, Math.floor(x * count / width), Math.floor((x + 1) * count / width)));
            });
            feed = it => {
                playhead.hidden = it.playhead == null;
                playhead.style.left = `${(it.playhead ?? 0) / it.seconds * 100}%`;
            };
        } else if (view.phase !== "Busy") screen.append(el("div", { class: "hint" }, hint));
        if (status) screen.append(statusLine);
        const feedWave = feed;
        feed = (it, orb, state) => { feedWave(it, orb); if (status) statusLine.textContent = status(state); };
        return screen;
    };
    let orb;
    const draw = state => {
        const view = state.mics[name];
        if (view.phase !== "Recording") live = [];
        else if (view.peaksFrom === live.length) live = live.concat(view.peaks);
        // playback moves over the recording already drawn
        const key = `${view.phase} ${view.waveId}`;
        if (key !== drawn) {
            const isRecording = view.phase === "Recording";
            card.classList.toggle("hot", isRecording);
            orb = el("button", { class: `orb${isRecording ? " live" : ""}`, "aria-label": isRecording ? "Stop" : "Record", onclick: () => act(isRecording ? "stop" : "record", { mic: name }) });
            orb.innerHTML = iconText[isRecording ? "player-stop-filled" : "microphone-large"];
            orb.disabled = view.phase === "Busy";
            const play = !view.waveId ? null
                : view.phase === "Idle" ? iconButton("player-play-filled", "Play", () => act("play", { mic: name }))
                : view.phase === "Playing" ? iconButton("player-stop-filled", "Stop", () => act("stop", { mic: name })) : null;
            const gear = settings ? iconButton("gear-large", "Settings", () => settings.togglePopover()) : null;
            card.replaceChildren(...[orb, play, screenOf(view), gear].filter(Boolean));
            drawn = key;
        }
        feed(view, orb, state);
    };
    return { card, draw };
}

async function start() {
    await Promise.all(iconNames.map(async name => { iconText[name] = await (await fetch(`/icon/${name}.svg`)).text(); }));
    const timeline = await (await fetch("/timeline")).json();

    const click = el("button", { class: "text-button", onclick: () => act("click") }, "Click");
    const calibrate = el("button", { class: "text-button", onclick: () => act("calibrate") });
    const settings = el("div", { popover: "auto", "aria-label": "Settings" }, el("div", { class: "settings" }, click, calibrate));
    const mixMic = audioMic("mix", { hint: "Record yourself playing this mix.", settings, status: it => it.isClickOn ? "Click: On" : "Click: Off" });
    const freeMic = audioMic("free", { hint: "Record anything, and stop when ye like." });
    const save = el("button", { class: "text-button", onclick: () => act("save") }, "Save");
    const stage = el("p", { class: "stage" });
    const marker = el("div", { class: "marker" });
    const part = (name, ticks) => el("div", { class: name, style: `flex: ${ticks}` });
    const ends = [...timeline.captures.slice(1).map(it => it.windowTick), timeline.performanceTick];
    const strip = el("div", { class: "strip" }, part("lead", timeline.captures[0].windowTick),
        ...timeline.captures.map((it, i) => part(it.trackType, ends[i] - it.windowTick)),
        part("performance", timeline.endTick - timeline.performanceTick), marker);
    const clips = el("div"), listen = el("p", { class: "note" }), toast = el("div", { class: "toast", role: "status" });
    main.append(el("h1", {}, "Lab mix"), settings, mixMic.card, save, stage, strip, el("h2", {}, "Clips"), clips,
        el("h2", {}, "Free recording"), el("p", { class: "note" }, "Ahead of the ship: a mic with no session records until ye stop it."), freeMic.card, listen, toast);

    let clipsDrawn = null, messageCount = null, hideToast;
    new EventSource("/events").onmessage = event => {
        const state = JSON.parse(event.data);
        mixMic.draw(state);
        freeMic.draw(state);
        click.setAttribute("aria-pressed", state.isClickOn);
        calibrate.hidden = state.isCalibrated;
        calibrate.textContent = state.isCalibrating ? "Calibrating" : "Calibrate";
        save.hidden = !state.clipId;
        stage.textContent = state.stage;
        marker.style.left = `${(state.playhead ?? 0) / timeline.endTick * 100}%`;
        const key = JSON.stringify(state.clips);
        if (key !== clipsDrawn) {
            clipsDrawn = key;
            clips.replaceChildren(...state.clips.length ? state.clips.map(it => el("div", { class: "clip" },
                el("div", {}, it.label, el("p", { class: "detail" }, it.detail)),
                iconButton("player-play-small", "Play", () => act("playClip", { clipId: it.clipId })),
                iconButton("trash-small", "Remove", () => act("removeClip", { clipId: it.clipId })))) : [el("p", { class: "empty" }, "No saved clips yet.")]);
        }
        const waves = Object.entries(state.mics).filter(([, it]) => it.waveId).map(([name]) => name);
        if (listen.dataset.waves !== waves.join()) {
            listen.dataset.waves = waves.join();
            listen.replaceChildren("Hear it through this browser: ", ...waves.flatMap(it => [el("a", { href: `/wave/${it}.wav`, target: "_blank", style: "color: inherit" }, `${it}.wav`), " "]));
        }
        listen.hidden = !waves.length;
        if (messageCount !== null && state.messageCount > messageCount) {
            toast.textContent = state.messages.at(-1).text;
            clearTimeout(hideToast);
            hideToast = setTimeout(() => { toast.textContent = ""; }, 3000);
        }
        messageCount = state.messageCount;
    };
}

start();
