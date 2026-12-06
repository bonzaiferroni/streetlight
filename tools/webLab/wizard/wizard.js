// The music wizard prototype: a song's name, a take of it heard through the mic, and what was heard, built into music.
import { el, icons, labPanel, setSpeed, speed, viewTransition, wait } from "../lab.js";
import { mock } from "./mock.js";

const AUDIO_URL = "/data/listen/captured/At%20The%20Bottom%20Of%20Everything%20listen%204.ogx";

const Stage = { Name: 0, Listen: 1, Review: 2 };
const STAGES = [
    { label: "Name" },
    { label: "Listen" },
    { label: "Review" },
];

const TRACKS = [
    { id: "chords", label: "Chords" },
    { id: "melody", label: "Melody" },
    { id: "bass", label: "Bass" },
    { id: "drums", label: "Drums" },
];

const SECTION_HUES = { A: "--gold", B: "--cyan", C: "--magenta", D: "--sea-green", E: "--purple", F: "--red" };

const lab = {
    micSpeed: 8,
    isMicBlocked: false,
    isHearingFailed: false,
    hasAudio: false,
};

const initialState = () => ({
    screen: "studio",
    isPopoverOpen: false,
    popoverTitle: "",
    stage: Stage.Name,
    name: "",
    phase: "idle",
    expects: { chords: true, melody: true, bass: true, drums: true },
    take: null,
    heard: [],
    heardExpects: null,
    problem: null,
    keyIndex: 0,
    tempoIndex: 0,
    sectionIndex: 0,
    includes: {},
});

let state = initialState();

/** Changes the state with [change] and draws it, inside a view transition of [types] when given. */
function commit(types, change) {
    const update = () => {
        change?.(state);
        render();
    };
    if (types) viewTransition(types, update);
    else update();
}

// ---------------------------------------------------------------- the take

const beatsPerBar = mock.beatsPerBar;

/** The sections heard in the take, cut at its end. */
function sectionsOf(take) {
    const lastBeat = mock.beatSeconds.findLastIndex(it => it <= take) + 1;
    return mock.sections
        .filter(it => it.startBeat < lastBeat - 2)
        .map(it => ({ ...it, endBeat: Math.min(it.endBeat, lastBeat) }));
}

const secondsAt = beat => mock.beatSeconds[Math.min(beat, mock.beatSeconds.length - 1)];
const barsOf = section => Math.ceil((section.endBeat - section.startBeat) / beatsPerBar);
const timeText = seconds => `${Math.floor(seconds / 60)}:${String(Math.floor(seconds % 60)).padStart(2, "0")}`;
const preciseTimeText = seconds => `${Math.floor(seconds / 60)}:${(seconds % 60).toFixed(1).padStart(4, "0")}`;
const hueOf = letter => `rgb(var(${SECTION_HUES[letter] ?? "--ink"}))`;

/** The bars of [section], each the distinct chords of its beats. */
function chartOf(section) {
    const bars = [];
    for (let beat = section.startBeat; beat < section.endBeat; beat += beatsPerBar) {
        const chords = mock.chords.slice(beat, Math.min(beat + beatsPerBar, section.endBeat));
        bars.push([...new Set(chords)].join(" "));
    }
    return bars;
}

/** What the hearing finds, in the order it finds it, keeping only the tracks the user expects. */
function findingsOf(take, expects) {
    const sections = sectionsOf(take);
    const key = mock.keyGuesses[0];
    const tempo = mock.tempoGuesses[0];
    const scale = take / mock.duration;
    const findings = [
        { id: "tempo", label: "Beat", found: `${Math.round(tempo.bpm)} bpm in ${tempo.time}` },
        { id: "key", label: "Key", found: key.label },
        { id: "sections", label: "Sections", found: `${sections.length} sections, ${sections.map(it => it.letter).join(" ")}` },
        { id: "chords", label: "Chords", found: `${new Set(mock.chords).size} chords`, isTrack: true },
        { id: "melody", label: "Melody", found: `${Math.round(mock.melody.count * scale)} notes, ${mock.melody.range}`, isTrack: true },
        { id: "bass", label: "Bass", found: `${Math.round(mock.bass.count * scale)} notes, ${mock.bass.range}`, isTrack: true },
        { id: "drums", label: "Drums", found: `in ${mock.drums.heard} of ${mock.drums.of} sections`, isTrack: true },
    ];
    return findings.filter(it => !it.isTrack || expects[it.id]);
}

// ---------------------------------------------------------------- live: recording and playback

const live = {
    recordStart: 0,
    level: 0,
    playFrom: 0,
    playTo: null,
    playStart: 0,
    isPlaying: false,
    isClicking: false,
    lastBeat: -1,
    audio: null,
    clicks: null,
};

/** The beat at [seconds] of the tempo picked: its index from the take's first beat, as kept by the grid it implies. */
function beatAt(seconds) {
    const tempo = mock.tempoGuesses[state.tempoIndex];
    return Math.floor((seconds - mock.beatSeconds[0]) / (60 / tempo.bpm));
}

/** Clicks once, higher on the first beat of a bar. */
function click(isDownbeat) {
    live.clicks ??= new AudioContext();
    const context = live.clicks;
    const oscillator = context.createOscillator();
    const gain = context.createGain();
    oscillator.frequency.value = isDownbeat ? 1760 : 1320;
    gain.gain.setValueAtTime(0.3, context.currentTime);
    gain.gain.exponentialRampToValueAtTime(0.001, context.currentTime + 0.05);
    oscillator.connect(gain).connect(context.destination);
    oscillator.start();
    oscillator.stop(context.currentTime + 0.05);
}

/** Plays the take from its start with a click on each beat of the tempo picked, or stops it. */
function toggleClicks() {
    if (live.isPlaying && live.isClicking) return pause();
    live.isClicking = true;
    live.lastBeat = -1;
    play(0);
}

const recordedSeconds = () => Math.min(mock.duration, (performance.now() - live.recordStart) / 1000 * lab.micSpeed);

/** The loudness of the song at [seconds], from 0 to 1. */
const loudnessAt = seconds => mock.peaks[Math.min(mock.peaks.length - 1, Math.floor(seconds / mock.duration * mock.peaks.length))] ?? 0;

function playPosition() {
    if (!live.isPlaying) return live.playFrom;
    if (live.audio) return live.audio.currentTime;
    return live.playFrom + (performance.now() - live.playStart) / 1000;
}

function play(from = 0, to = null) {
    live.playFrom = from;
    live.playTo = to;
    live.playStart = performance.now();
    live.isPlaying = true;
    if (live.audio) {
        live.audio.currentTime = from;
        live.audio.play();
    }
    drawPlayState();
}

function pause() {
    live.playFrom = playPosition();
    live.isPlaying = false;
    live.isClicking = false;
    live.audio?.pause();
    drawPlayState();
}

const togglePlay = (from, to) => live.isPlaying ? pause() : play(from, to);

function drawPlayState() {
    document.querySelectorAll("[data-clicks-toggle]").forEach(button => {
        button.setAttribute("aria-pressed", String(live.isPlaying && live.isClicking));
    });
    document.querySelectorAll("[data-play-toggle]").forEach(button => {
        button.replaceChildren(live.isPlaying ? icons.pause() : icons.play());
        button.setAttribute("aria-label", live.isPlaying ? "Pause" : "Play");
    });
}

function tick() {
    if (state.phase === "recording") {
        const seconds = recordedSeconds();
        live.level = live.level * 0.6 + loudnessAt(seconds) * (0.75 + Math.random() * 0.5) * 0.4;
        document.querySelectorAll("[data-level]").forEach(it => it.style.setProperty("--level", live.level.toFixed(3)));
        document.querySelectorAll("[data-record-time]").forEach(it => { it.textContent = timeText(seconds); });
        document.querySelectorAll("canvas[data-wave]").forEach(it => drawWave(it, seconds, Math.max(30, seconds)));
        document.querySelectorAll("[data-record-hint]").forEach(it => { it.textContent = recordHintOf(seconds); });
        if (seconds >= mock.duration) stopRecording();
    }
    if (live.isPlaying) {
        const position = playPosition();
        const end = live.playTo ?? state.take ?? mock.duration;
        if (position >= end) {
            live.isPlaying = false;
            live.playFrom = 0;
            live.audio?.pause();
            drawPlayState();
        }
    }
    if (live.isPlaying && live.isClicking) {
        const beat = beatAt(playPosition());
        if (beat !== live.lastBeat && beat >= 0) {
            live.lastBeat = beat;
            const beatsPerBarPicked = Number(mock.tempoGuesses[state.tempoIndex].time.split("/")[0]);
            const isDownbeat = beat % beatsPerBarPicked === 0;
            click(isDownbeat);
            document.querySelectorAll("[data-beat]").forEach(dot => {
                dot.toggleAttribute("data-downbeat", isDownbeat);
                dot.getAnimations().forEach(it => it.cancel());
                dot.animate([{ opacity: 1, transform: "scale(1.4)" }, { opacity: 0.25, transform: "scale(1)" }], { duration: 220, easing: "ease-out" });
            });
        }
    }
    const position = live.isPlaying ? playPosition() : null;
    document.querySelectorAll("[data-playhead]").forEach(it => {
        const take = state.take ?? mock.duration;
        it.style.setProperty("--at", position == null ? "0" : String(position / take));
        it.toggleAttribute("data-is-playing", position != null);
    });
    requestAnimationFrame(tick);
}

// ---------------------------------------------------------------- actions

function openWizard() {
    const title = state.popoverTitle.trim();
    commit(["wizard-open"], it => {
        it.screen = "wizard";
        it.isPopoverOpen = false;
        it.name = title;
        it.stage = title ? Stage.Listen : Stage.Name;
    });
}

function closeWizard() {
    pause();
    commit(["wizard-close"], it => Object.assign(it, initialState()));
}

function goToStage(stage) {
    if (stage === state.stage) return;
    pause();
    const type = stage > state.stage ? "wizard-forward" : "wizard-back";
    commit([type], it => { it.stage = stage; });
}

function submitName() {
    const field = document.querySelector("#song-name");
    const name = field.value.trim();
    if (!name) return field.focus();
    commit(["wizard-forward"], it => {
        it.name = name;
        it.stage = Stage.Listen;
    });
}

function startRecording() {
    if (lab.isMicBlocked) return commit(["wizard-phase"], it => { it.phase = "blocked"; });
    pause();
    live.recordStart = performance.now();
    commit(["wizard-phase"], it => {
        it.phase = "recording";
        it.take = null;
        it.heard = [];
        it.problem = null;
    });
}

function stopRecording() {
    const take = recordedSeconds();
    commit(["wizard-phase"], it => {
        it.phase = "captured";
        it.take = take;
    });
}

function recordAgain() {
    pause();
    commit(["wizard-phase"], it => {
        it.phase = "idle";
        it.take = null;
        it.heard = [];
    });
}

async function hear() {
    pause();
    const findings = findingsOf(state.take, state.expects);
    commit(["wizard-phase"], it => {
        it.phase = "hearing";
        it.heard = [];
        it.problem = null;
    });
    await wait(500);
    for (const finding of findings) {
        if (state.phase !== "hearing") return;
        if (lab.isHearingFailed && finding.id === "sections") {
            return commit(["wizard-phase"], it => {
                it.phase = "captured";
                it.problem = "The take is too quiet to find its sections. Move the mic closer and record again.";
            });
        }
        await wait(finding.isTrack ? 520 : 380);
        commit(null, it => { it.heard = [...it.heard, finding.id]; });
    }
    await wait(450);
    if (state.phase !== "hearing") return;
    commit(["wizard-forward"], it => {
        it.phase = "heard";
        it.heardExpects = { ...it.expects };
        it.stage = Stage.Review;
        it.sectionIndex = 0;
        it.includes = Object.fromEntries(findings.filter(f => f.isTrack).map(f => [f.id, true]));
    });
}

/** Whether the take was heard for the tracks the user expects now. */
const isHeardAsExpected = () => TRACKS.every(track => state.heardExpects?.[track.id] === state.expects[track.id]);

function build() {
    pause();
    commit(["wizard-build"], it => {
        it.screen = "music";
        // the music opens at its top, as a route of its own does
        scrollTo(0, 0);
    });
}

function toggleExpect(id) {
    commit(null, it => { it.expects = { ...it.expects, [id]: !it.expects[id] }; });
}

// ---------------------------------------------------------------- views

function render() {
    const app = document.querySelector("#app");
    const screen = { studio: studioView, wizard: wizardView, music: musicView }[state.screen]();
    app.replaceChildren(siteHead(), screen);
    afterRender.splice(0).forEach(it => it());
    drawPlayState();
}

/** Work that wants the new view laid out, run as each render ends. */
const afterRender = [];

function siteHead() {
    return el("header", { class: "site-head" },
        el("span", { class: "site-line magenta" }),
        el("h1", {}, el("span", { class: "magenta" }, "Music"), el("span", { class: "cyan" }, "Studio")),
        el("span", { class: "site-line cyan" }),
    );
}

const SONGS = ["Wildwood Flower", "Ripple", "Shady Grove"];

function studioView() {
    return el("main", { class: "page" },
        el("section", { class: "studio-section" },
            el("div", { class: "section-head" },
                el("h2", {}, "Songs"),
                el("button", {
                    class: "icon-button",
                    "aria-label": "New",
                    vt: state.isPopoverOpen ? null : "wizard-frame",
                    vtClass: "launcher",
                    onClick: () => commit(["popover"], it => { it.isPopoverOpen = !it.isPopoverOpen; }),
                }, icons.plus()),
                state.isPopoverOpen && newSongPopover(),
            ),
            SONGS.map(song => el("div", { class: "song-row" }, song)),
        ),
    );
}

function newSongPopover() {
    let field;
    return el("div", { class: "popover", vt: "wizard-frame", vtClass: "launcher" },
        el("input", {
            class: "text-field",
            placeholder: "title",
            value: state.popoverTitle,
            vt: "wizard-title",
            ref: it => { field = it; afterRender.push(() => it.focus()); },
            onInput: event => { state.popoverTitle = event.target.value; },
            onKeydown: event => { if (event.key === "Enter") openWizard(); },
        }),
        el("button", { class: "button" }, "New"),
        el("button", { class: "button" }, "Import"),
        el("button", { class: "button wizard-button", onClick: openWizard }, icons.wand(), "Wizard"),
    );
}

function wizardView() {
    return el("main", { class: "page" },
        el("section", { class: "wizard", vt: "wizard-frame", vtClass: "presto-card", "aria-labelledby": "wizard-title" },
            el("header", { class: "wizard-head" },
                el("div", { class: "wizard-title-row" },
                    state.stage === Stage.Name
                        ? el("span", { class: "wizard-title is-unnamed", id: "wizard-title" }, "New song")
                        : el("span", { class: "wizard-title", id: "wizard-title", vt: "wizard-title" }, state.name),
                    el("button", { class: "icon-button", "aria-label": "Close", onClick: closeWizard }, icons.close()),
                ),
                rail(),
            ),
            el("div", { class: "wizard-stage", vt: "wizard-stage" }, stageView()),
            wizardFoot(),
        ),
    );
}

/** The stages of the wizard in a row, the current marked, those passed open to return to. */
function rail() {
    const isWorking = state.phase === "recording" || state.phase === "hearing";
    return el("ol", { class: "rail", style: `--current: ${state.stage}` },
        STAGES.map((stage, index) => {
            const status = index < state.stage ? "done" : index === state.stage ? "current" : "todo";
            const isOpen = index < state.stage && !isWorking;
            return el("li", { class: "rail-step", "data-status": status },
                el("button", {
                    class: "rail-dot",
                    disabled: !isOpen,
                    "aria-current": status === "current" ? "step" : null,
                    onClick: () => goToStage(index),
                }, status === "done" ? icons.check() : String(index + 1)),
                status === "current" && el("span", { class: "rail-marker", vt: "wizard-marker" }),
                el("span", { class: "rail-label" }, stage.label),
            );
        }),
    );
}

function stageView() {
    switch (state.stage) {
        case Stage.Name: return nameStage();
        case Stage.Listen: return listenStage();
        case Stage.Review: return reviewStage();
    }
}

function wizardFoot() {
    const back = state.stage > Stage.Name && state.phase !== "recording" && state.phase !== "hearing"
        && el("button", { class: "button ghost", onClick: () => goToStage(state.stage - 1) }, icons.back(), "Back");
    return el("footer", { class: "wizard-foot", vt: "wizard-foot" },
        back || el("span"),
        primaryAction(),
    );
}

function primaryAction() {
    const button = (label, onClick, { disabled = false, isBusy = false } = {}) => el("button", {
        class: "button primary",
        vt: "wizard-next",
        disabled,
        "aria-busy": isBusy ? "true" : null,
        onClick,
    }, isBusy && el("span", { class: "spinner" }), label);
    switch (state.stage) {
        case Stage.Name: return button("Next", submitName);
        case Stage.Listen: switch (state.phase) {
            case "idle": return button("Start listening", startRecording);
            case "blocked": return button("Try again", () => { lab.isMicBlocked = false; startRecording(); });
            case "recording": return button("Stop", stopRecording);
            case "captured": return button("Hear it", hear);
            case "hearing": return button("Hearing it", null, { disabled: true, isBusy: true });
            case "heard": return isHeardAsExpected()
                ? button("Review", () => goToStage(Stage.Review))
                : button("Hear it again", hear);
        }
        case Stage.Review: return button("Build the song", build);
    }
}

function ask(text, hint, hintProps = {}) {
    return el("div", { class: "ask" },
        el("h2", { class: "ask-text" }, text),
        hint && el("p", { class: "ask-hint", ...hintProps }, hint),
    );
}

function nameStage() {
    return el("div", { class: "stage-body" },
        ask("What's the song called?", "You can change it later."),
        el("input", {
            id: "song-name",
            class: "name-field",
            placeholder: "Song title",
            value: state.name,
            autocomplete: "off",
            vt: "wizard-title",
            ref: it => afterRender.push(() => it.focus()),
            onKeydown: event => { if (event.key === "Enter") submitName(); },
        }),
    );
}

const recordHintOf = seconds => seconds < 30
    ? "Keep going. A verse and a chorus at least."
    : "Stop when the song ends.";

function listenStage() {
    const { phase } = state;
    const asks = {
        idle: ["Play it for me", "Play a recording near your mic, or perform it live. The whole song gives me the most to go on."],
        blocked: ["I can't hear you", "Your browser blocked the mic. Allow it for this site, then try again."],
        recording: ["Listening", recordHintOf(0), { "data-record-hint": true }],
        captured: state.problem
            ? ["I couldn't make it out", state.problem]
            : ["Got it", "Play it back to check it, or record it again."],
        hearing: ["Hearing it out", "This takes a few seconds."],
        heard: isHeardAsExpected()
            ? ["Got it", "Change what I listen for and I'll hear it again."]
            : ["Got it", "I'll hear it again for the tracks you picked."],
    }[phase];
    return el("div", { class: "stage-body" },
        ask(...asks),
        listenFor(),
        phase === "idle" || phase === "blocked" ? recorder() : null,
        phase === "recording" ? recording() : null,
        phase === "captured" || phase === "heard" ? captured() : null,
        phase === "hearing" ? hearing() : null,
    );
}

/** The tracks the hearing listens for, each a chip the user turns on or off before it hears the take. */
function listenFor() {
    const isLocked = state.phase === "hearing";
    return el("div", { class: "listen-for", vt: "listen-for", vtClass: "in-stage" },
        el("span", { class: "listen-for-label" }, "Listen for"),
        TRACKS.map(track => el("button", {
            class: "chip",
            "aria-pressed": String(state.expects[track.id]),
            disabled: isLocked,
            onClick: () => toggleExpect(track.id),
        }, state.expects[track.id] ? icons.check() : icons.close(), track.label)),
    );
}

function recorder() {
    const isBlocked = state.phase === "blocked";
    return el("div", { class: "deck is-idle" },
        el("button", {
            class: "orb",
            vt: "listen-orb",
            vtClass: "in-stage",
            "data-blocked": isBlocked ? "" : null,
            "aria-label": isBlocked ? "Try again" : "Start listening",
            onClick: () => {
                if (isBlocked) lab.isMicBlocked = false;
                startRecording();
            },
        }, icons.mic()),
        !isBlocked && el("span", { class: "orb-caption" }, "or press space"),
    );
}

function recording() {
    return el("div", { class: "deck is-recording" },
        el("div", { class: "deck-row" },
            el("button", {
                class: "orb is-live",
                vt: "listen-orb",
                vtClass: "in-stage",
                "data-level": true,
                "aria-label": "Stop",
                onClick: stopRecording,
            }, icons.stop()),
            waveView({ seconds: 0, scale: 30, isLive: true }),
            el("span", { class: "take-time", vt: "listen-time", vtClass: "in-stage", "data-record-time": true }, "0:00"),
        ),
    );
}

function captured() {
    return el("div", { class: "deck is-captured" },
        el("div", { class: "deck-row" },
            el("button", {
                class: "orb is-small",
                vt: "listen-orb",
                vtClass: "in-stage",
                "data-play-toggle": true,
                onClick: () => togglePlay(live.playFrom),
            }, icons.play()),
            waveView({ seconds: state.take, scale: state.take, onSeek: at => play(at) }),
            el("span", { class: "take-time", vt: "listen-time", vtClass: "in-stage" }, timeText(state.take)),
        ),
        el("button", { class: "button ghost small", onClick: recordAgain }, icons.redo(), "Record again"),
    );
}

function hearing() {
    const findings = findingsOf(state.take, state.expects);
    return el("div", { class: "deck is-hearing" },
        el("div", { class: "deck-row" },
            el("span", { class: "orb is-small is-hearing", vt: "listen-orb", vtClass: "in-stage" }, icons.play()),
            waveView({ seconds: state.take, scale: state.take, isScanning: true }),
            el("span", { class: "take-time", vt: "listen-time", vtClass: "in-stage" }, timeText(state.take)),
        ),
        el("ul", { class: "findings" },
            findings.map(finding => {
                const isFound = state.heard.includes(finding.id);
                const isNext = !isFound && findings.find(f => !state.heard.includes(f.id)) === finding;
                return el("li", {
                    class: "finding",
                    vt: `heard-${finding.id}`,
                    vtClass: "unfold in-stage",
                    "data-status": isFound ? "found" : isNext ? "listening" : "waiting",
                },
                    el("span", { class: "finding-mark" }, isFound ? icons.check() : isNext ? el("span", { class: "spinner" }) : null),
                    el("span", { class: "finding-label" }, finding.label),
                    el("span", { class: "finding-found" }, isFound ? finding.found : ""),
                );
            }),
        ),
    );
}

/**
 * The take's loudness as bars over [scale] seconds, drawn to [seconds], in its sections' colors once [sections] are
 * known, scanned while [isScanning], and played from a click when [onSeek] is given.
 */
function waveView({ seconds, scale, sections = null, isLive = false, isScanning = false, onSeek = null }) {
    const canvas = el("canvas", { class: "wave-canvas", "data-wave": isLive ? "" : null });
    afterRender.push(() => drawWave(canvas, seconds, scale, sections));
    return el("div", {
        class: "wave",
        vt: "take-wave",
        vtClass: "in-stage",
        "data-playhead": "",
        "data-scanning": isScanning ? "" : null,
        onClick: onSeek && (event => {
            const box = event.currentTarget.getBoundingClientRect();
            onSeek((event.clientX - box.left) / box.width * scale);
        }),
    }, canvas, el("span", { class: "playhead" }));
}

function drawWave(canvas, seconds, scale, sections = null) {
    const ratio = devicePixelRatio || 1;
    const width = canvas.clientWidth;
    const height = canvas.clientHeight;
    if (!width) return;
    canvas.width = width * ratio;
    canvas.height = height * ratio;
    const context = canvas.getContext("2d");
    context.scale(ratio, ratio);
    const styles = getComputedStyle(canvas);
    const ink = styles.getPropertyValue("--wave-ink").trim() || "rgba(238,230,230,.7)";
    const step = 4;
    const bars = Math.floor(width / step);
    for (let bar = 0; bar < bars; bar++) {
        const from = bar / bars * scale;
        const to = (bar + 1) / bars * scale;
        if (from >= seconds) break;
        let loudness = 0;
        for (let at = from; at < to; at += 0.1) loudness = Math.max(loudness, loudnessAt(at));
        const barHeight = Math.max(2, loudness * height * 0.92);
        const section = sections?.find(it => from >= secondsAt(it.startBeat) && from < secondsAt(it.endBeat));
        context.fillStyle = section ? `rgb(${styles.getPropertyValue(SECTION_HUES[section.letter])})` : ink;
        context.fillRect(bar * step, (height - barHeight) / 2, step - 1.5, barHeight);
    }
}

function reviewStage() {
    const sections = sectionsOf(state.take);
    const findings = findingsOf(state.take, state.expects);
    return el("div", { class: "stage-body" },
        ask("Here's what I heard", "Pick another guess where mine is off. Anything can change later in the editor."),
        el("div", { class: "review-grid" },
            guessCard({
                id: "key",
                label: "Key",
                guesses: mock.keyGuesses.map(it => ({ text: it.label, certainty: it.certainty })),
                index: state.keyIndex,
                onPick: index => commit(null, it => { it.keyIndex = index; }),
            }),
            guessCard({
                id: "tempo",
                label: "Tempo",
                guesses: mock.tempoGuesses.map(it => ({ text: `${Math.round(it.bpm)} bpm in ${it.time}`, certainty: it.certainty })),
                index: state.tempoIndex,
                onPick: index => commit(null, it => { it.tempoIndex = index; }),
                check: el("button", {
                    class: "chip small clicks",
                    "data-clicks-toggle": true,
                    "aria-pressed": "false",
                    onClick: toggleClicks,
                }, el("span", { class: "beat-dot", "data-beat": true }), "Play with clicks"),
            }),
            sectionsCard(sections),
            tracksCard(findings.filter(it => it.isTrack)),
        ),
    );
}

/** A card of the likeliest of [guesses], its certainty, and the others to pick from instead. */
function guessCard({ id, label, guesses, index, onPick, check = null }) {
    const guess = guesses[index];
    return el("article", { class: "card guess-card", vt: `heard-${id}`, vtClass: "unfold in-stage" },
        el("div", { class: "card-head" }, el("h3", { class: "card-label" }, label), check),
        el("p", { class: "guess-value", vt: `${id}-value`, vtClass: "in-stage" }, guess.text),
        el("div", { class: "certainty", style: `--certainty: ${guess.certainty}`, title: `${Math.round(guess.certainty * 100)}% sure` },
            el("span", { class: "certainty-bar" }),
            el("span", { class: "certainty-text" }, certaintyText(guess.certainty)),
        ),
        el("div", { class: "guess-others" },
            guesses.map((other, otherIndex) => otherIndex !== index && el("button", {
                class: "chip small",
                onClick: () => onPick(otherIndex),
            }, other.text)),
        ),
    );
}

const certaintyText = certainty => certainty > 0.6 ? "Sure of it"
    : certainty > 0.3 ? "Fairly sure"
    : "A guess";

function sectionsCard(sections) {
    const selected = sections[state.sectionIndex] ?? sections[0];
    const take = state.take;
    const from = secondsAt(selected.startBeat);
    const to = secondsAt(selected.endBeat);
    return el("article", { class: "card sections-card", vt: "heard-sections", vtClass: "unfold in-stage" },
        el("div", { class: "card-head" },
            el("h3", { class: "card-label" }, "Sections"),
            el("span", { class: "card-note" }, `${sections.length} in ${timeText(take)}`),
        ),
        waveView({ seconds: take, scale: take, sections, onSeek: at => play(at) }),
        el("div", { class: "section-strip" },
            sections.map((section, index) => el("button", {
                class: "section-block",
                vt: `section-${index}`,
                vtClass: "presto-card section in-stage",
                style: `--hue: ${hueOf(section.letter)}; flex-grow: ${section.endBeat - section.startBeat}`,
                "aria-pressed": String(section === selected),
                "aria-label": `Section ${section.letter}, ${barsOf(section)} bars`,
                onClick: () => {
                    commit(null, it => { it.sectionIndex = index; });
                    play(secondsAt(section.startBeat), secondsAt(section.endBeat));
                },
            }, section.letter)),
        ),
        el("div", { class: "section-detail", style: `--hue: ${hueOf(selected.letter)}` },
            el("div", { class: "section-detail-head" },
                el("button", {
                    class: "orb is-tiny",
                    "data-play-toggle": true,
                    onClick: () => togglePlay(from, to),
                }, icons.play()),
                el("span", { class: "section-name" }, `Section ${selected.letter}`),
                el("span", { class: "card-note" }, `${preciseTimeText(from)} · ${barsOf(selected)} bars`),
            ),
            state.expects.chords && el("ol", { class: "chart" },
                chartOf(selected).map(bar => el("li", { class: "chart-bar" }, bar)),
            ),
        ),
    );
}

/** The tracks heard, each with what was heard of it and a switch that adds it to the song. */
function tracksCard(findings) {
    if (!findings.length) return null;
    return el("article", { class: "card tracks-card" },
        el("h3", { class: "card-label" }, "Tracks"),
        el("ul", { class: "track-list" },
            findings.map(finding => el("li", { class: "track-row", vt: `heard-${finding.id}`, vtClass: "unfold in-stage" },
                el("span", { class: "track-name" }, finding.label),
                el("span", { class: "track-found" }, finding.found),
                el("label", { class: "switch" },
                    el("input", {
                        type: "checkbox",
                        checked: state.includes[finding.id],
                        onChange: event => { state.includes[finding.id] = event.target.checked; },
                    }),
                    el("span", { class: "switch-text" }, "Add"),
                ),
            )),
        ),
    );
}

function musicView() {
    const sections = sectionsOf(state.take);
    const key = mock.keyGuesses[state.keyIndex];
    const tempo = mock.tempoGuesses[state.tempoIndex];
    const tracks = findingsOf(state.take, state.expects).filter(it => it.isTrack && state.includes[it.id]);
    return el("main", { class: "page" },
        el("section", { class: "music", vt: "wizard-frame", vtClass: "presto-card" },
            el("header", { class: "music-head" },
                el("h2", { class: "music-title", vt: "wizard-title", vtClass: "presto-travel" }, state.name),
                el("div", { class: "music-meta" },
                    el("span", { class: "meta-chip", vt: "key-value" }, key.label),
                    el("span", { class: "meta-chip", vt: "tempo-value" }, `${Math.round(tempo.bpm)} bpm in ${tempo.time}`),
                ),
            ),
            el("h3", { class: "card-label" }, "Arrangement"),
            el("div", { class: "arrangement" },
                sections.map((section, index) => el("div", {
                    class: "arrangement-block",
                    vt: `section-${index}`,
                    vtClass: "presto-card section in-stage",
                    style: `--hue: ${hueOf(section.letter)}`,
                }, el("span", { class: "arrangement-letter" }, section.letter), el("span", { class: "arrangement-bars" }, `${barsOf(section)} bars`))),
            ),
            el("h3", { class: "card-label" }, "Tracks"),
            el("ul", { class: "track-list" },
                tracks.map(track => el("li", { class: "track-row", vt: `heard-${track.id}`, vtClass: "unfold in-stage" },
                    el("span", { class: "track-name" }, track.label),
                    el("span", { class: "track-found" }, track.found),
                )),
            ),
            el("div", { class: "music-foot" },
                el("button", { class: "button ghost small", onClick: closeWizard }, icons.back(), "Songs"),
            ),
        ),
    );
}

// ---------------------------------------------------------------- lab

/** Puts the prototype at [point] of the flow, with a full take heard. */
function jumpTo(point) {
    pause();
    const heard = { take: mock.duration, heard: [], problem: null, includes: { chords: true, melody: true, bass: true, drums: true } };
    commit(null, it => {
        Object.assign(it, initialState());
        if (point === "studio") return;
        it.screen = point === "music" ? "music" : "wizard";
        it.name = point === "name" ? "" : mock.title;
        it.stage = { name: Stage.Name, listen: Stage.Listen, captured: Stage.Listen, review: Stage.Review, music: Stage.Review }[point];
        if (point === "captured") Object.assign(it, heard, { phase: "captured" });
        if (point === "review" || point === "music") Object.assign(it, heard, { phase: "heard", heardExpects: { ...it.expects } });
    });
}

const motionOf = () => document.documentElement.classList.contains("lab-no-transitions") ? "none"
    : document.documentElement.classList.contains("lab-reduced") ? "reduced" : "full";

function setMotion(motion) {
    document.documentElement.classList.toggle("lab-reduced", motion === "reduced");
    document.documentElement.classList.toggle("lab-no-transitions", motion === "none");
}

// space starts and stops the listening, wherever the focus is but a field
document.addEventListener("keydown", event => {
    if (event.key !== " " || state.screen !== "wizard" || state.stage !== Stage.Listen) return;
    if (event.target instanceof HTMLInputElement || event.target instanceof HTMLButtonElement) return;
    if (state.phase === "idle") startRecording();
    else if (state.phase === "recording") stopRecording();
    else return;
    event.preventDefault();
});

labPanel([
    { label: "speed", options: [1, 0.5, 0.25, 0.1].map(value => ({ label: `${value}×`, isOn: () => speed() === 1 / value, onClick: () => setSpeed(1 / value) })) },
    { label: "motion", options: ["full", "reduced", "none"].map(motion => ({ label: motion, isOn: () => motionOf() === motion, onClick: () => setMotion(motion) })) },
    { label: "mic", options: [
        { label: "ok", isOn: () => !lab.isMicBlocked, onClick: () => { lab.isMicBlocked = false; } },
        { label: "blocked", isOn: () => lab.isMicBlocked, onClick: () => { lab.isMicBlocked = true; } },
        { label: "8× take", isOn: () => lab.micSpeed === 8, onClick: () => { lab.micSpeed = lab.micSpeed === 8 ? 1 : 8; } },
    ] },
    { label: "hearing", options: [
        { label: "ok", isOn: () => !lab.isHearingFailed, onClick: () => { lab.isHearingFailed = false; } },
        { label: "fails", isOn: () => lab.isHearingFailed, onClick: () => { lab.isHearingFailed = true; } },
    ] },
    { label: "jump", options: ["studio", "name", "listen", "captured", "review", "music"].map(point => ({ label: point, onClick: () => jumpTo(point) })) },
]);

// the take's audio plays when the lab is served from the repo root and the capture is on disk
fetch(AUDIO_URL, { method: "HEAD" }).then(response => {
    if (!response.ok) return;
    lab.hasAudio = true;
    live.audio = new Audio(AUDIO_URL);
    live.audio.preload = "none";
}).catch(() => {});

// for scenario scripts
window.lab = { state: () => state, jumpTo, commit };

render();
requestAnimationFrame(tick);
