// Voice mode: the microphone goes to the ear through bonvoya, and Leadline's replies play here, so their echo is cancelled.

const VOICE_SEND_MS = 500;

const MIC_TITLES = {
    off: "Voice off",
    wake: "Listening for \u201cLeadline\u201d",
    turn: "Listening, until \u201cover\u201d",
    follow: "Listening for a follow-up",
    offline: "The ear is not running",
};

const voice = { mode: "off", stream: null, context: null, timer: null, buffer: [], isSending: false, isPlaying: false, playedSeq: null, queue: [] };
// kept across redraws, so the helm moves it rather than making a new one
const micButton = el("button", { type: "button", class: "icon mic", "data-mode": "off", "aria-pressed": "false" });
micButton.addEventListener("click", () => voice.stream ? stopVoice() : startVoice());
showMic();

function showMic() {
    micButton.dataset.mode = voice.mode;
    micButton.setAttribute("aria-pressed", String(voice.mode !== "off"));
    micButton.setAttribute("aria-label", MIC_TITLES[voice.mode]);
    micButton.title = MIC_TITLES[voice.mode];
}

/** Hands the ear a [word], with [audio] when it is to hear. Returns its state, or `null` when it is not running. */
async function askEar(word, audio) {
    const response = await fetch(`/voice/${word}`, { method: "POST", body: audio }).catch(() => null);
    return response?.ok ? response.json() : null;
}

async function startVoice() {
    voice.stream = await navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: true, noiseSuppression: true, autoGainControl: true, channelCount: 1 } }).catch(() => null);
    if (!voice.stream) return;
    voice.context = new AudioContext({ sampleRate: 16000 });
    const source = voice.context.createMediaStreamSource(voice.stream);
    const tap = voice.context.createScriptProcessor(4096, 1, 1);
    // while a reply plays, the microphone is not heard at all
    tap.onaudioprocess = event => { if (!voice.isPlaying) voice.buffer.push(new Float32Array(event.inputBuffer.getChannelData(0))); };
    source.connect(tap);
    tap.connect(voice.context.destination);
    voice.timer = setInterval(sendVoice, VOICE_SEND_MS);
    // the click itself is the wake word: a turn opens at once
    voice.mode = (await askEar("open"))?.mode ?? "offline";
    showMic();
}

async function stopVoice() {
    clearInterval(voice.timer);
    voice.stream.getTracks().forEach(it => it.stop());
    await voice.context.close();
    Object.assign(voice, { stream: null, context: null, timer: null, buffer: [], mode: "off" });
    showMic();
    await askEar("stop");
}

async function sendVoice() {
    if (voice.isSending || !voice.buffer.length) return;
    const chunks = voice.buffer.splice(0);
    const audio = new Float32Array(chunks.reduce((sum, it) => sum + it.length, 0));
    chunks.reduce((at, it) => (audio.set(it, at), at + it.length), 0);
    voice.isSending = true;
    const about = encodeURIComponent(charts.focus?.stack.at(-1)?.id ?? "");
    const state = await askEar(`hear?about=${about}`, audio.buffer);
    voice.isSending = false;
    if (!voice.stream) return;
    voice.mode = state?.mode ?? "offline";
    showMic();
    if (state) showTurn(state);
}

/** Writes the turn being spoken into the helm's field as it is heard, and clears it once "over" sends it. */
function showTurn(state) {
    const field = document.querySelector(".helm textarea");
    if (!field || (!state.turn && !state.sent)) return;
    field.value = state.sent ? "" : state.turn;
    if (state.sent) drafts.delete(field.id); else drafts.set(field.id, field.value);
}

/** Plays the lines Leadline spoke since voice mode came on, one after another, then opens the follow-up window. */
function playSpoken(lines) {
    const lastSeq = lines.at(-1)?.seq ?? 0;
    if (!voice.stream) { voice.playedSeq = lastSeq; return; }
    voice.queue.push(...lines.filter(it => it.seq > (voice.playedSeq ?? lastSeq)));
    voice.playedSeq = lastSeq;
    if (!voice.isPlaying) playNext();
}

function playNext() {
    const line = voice.queue.shift();
    if (!line) return;
    voice.isPlaying = true;
    voice.buffer = [];
    const audio = new Audio(`${DATA}voice/${line.wav}`);
    audio.onended = audio.onerror = async () => {
        if (voice.queue.length) return playNext();
        voice.isPlaying = false;
        const state = await askEar("follow");
        if (voice.stream && state) { voice.mode = state.mode; showMic(); }
    };
    audio.play().catch(audio.onended);
}
