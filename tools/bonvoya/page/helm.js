// The helm: what the navigator sends from a level of the focus, and the exchange above it.

const eventsAbout = (level, kind) => charts.events.filter(it => it.about === level.id && (!kind || it.kind === kind));

async function sendEvent(body) {
    if (!await post("/events", body)) return false;
    charts.events = [...charts.events, { ...body, at: new Date().toISOString(), seq: charts.events.length + 1 }];
    draw();
    return true;
}

/** The helm: room to answer, ask or steer, with the greenlight beside the send, and [other] before it when given. */
function itemActions(level, action, other = null) {
    if (!isServed) return null;
    const lit = eventsAbout(level, "greenlight").length > 0;
    const go = lit ? el("p", { class: "lit" }, "Greenlit.") : button(action, async () => {
        // the greenlight carries where the navigator stands on each question, and anything typed at the helm
        const typed = drafts.get(`answer-${level.id}`)?.trim();
        const text = [stancesText(level), typed].filter(Boolean).join("\n");
        if (!await sendEvent({ kind: "greenlight", about: level.id, text })) return;
        drafts.delete(`answer-${level.id}`);
        for (const key of [...stances.keys()].filter(it => it.startsWith(`${level.id}/`))) stances.delete(key);
        keepStances();
        draw();
    }, { class: "go" });
    return el("section", { class: "helm", "aria-label": "The helm" },
        replyForm(`answer-${level.id}`, null, "Send", async text => {
            const isSent = await sendEvent({ kind: "answer", about: level.id, text });
            // a turn sent by hand is not sent again by "over"
            if (isSent && voice.stream) await askEar("drop");
            return isSent;
        },
            el("div", { class: "helm-tools" }, micButton, other, go)));
}

/** Asks for the moon stash on deck to be tossed. */
function tossButton(level) {
    return eventsAbout(level, "answer").some(it => it.text === "Toss it.") ? el("span", { class: "lit" }, "Toss asked.")
        : button("Toss", () => sendEvent({ kind: "answer", about: level.id, text: "Toss it." }), { class: "quiet" });
}

/** The exchange over [level]: what the navigator sent about it and Leadline's replies, oldest first. */
function exchangeOf(level) {
    const sent = charts.events.filter(it => it.about === level.id && ["answer", "voice", "greenlight"].includes(it.kind) && (it.text || it.kind === "greenlight"))
        .map(it => ({ at: it.at, from: "navigator", text: it.kind === "greenlight" ? ["Greenlit", it.text].filter(Boolean).join(": ") : it.text }));
    const replies = charts.spoken.filter(it => it.about === level.id).map(it => ({ at: it.at, from: "leadline", text: it.text }));
    return sent.length || replies.length ? chatOf([...sent, ...replies]) : null;
}

// --- where the navigator stands on each question and call, kept until the greenlight carries it

const STANCE_STORE = "bonvoya-stances";
// where the navigator stands on each question, by level id and number, kept until the greenlight carries it
const stances = new Map(Object.entries(JSON.parse(localStorage.getItem(STANCE_STORE) ?? "{}")));
const keepStances = () => localStorage.setItem(STANCE_STORE, JSON.stringify(Object.fromEntries(stances)));
const stanceOf = key => stances.get(key) ?? { isAye: true, text: "" };

/** A switch to agree, on by default, keyed by [key] in the stances. Turned off, a field for where the navigator stands. */
function stanceSwitch(key, label, prompt) {
    const stance = stanceOf(key);
    const agree = button(el("span", { class: "knob" }), () => {
        stances.set(key, { ...stance, isAye: !stance.isAye });
        keepStances();
        draw();
        if (stance.isAye) document.getElementById(`stance-${key}`)?.focus({ preventScroll: true });
    }, { class: "switch", role: "switch", "aria-checked": String(stance.isAye), "aria-label": label, title: stance.isAye ? "On the same page" : "Not quite" });
    let feedback = null;
    if (!stance.isAye) {
        feedback = el("textarea", { id: `stance-${key}`, rows: 2, maxlength: 4000, placeholder: prompt, "aria-label": label });
        feedback.value = stance.text;
        feedback.addEventListener("input", () => {
            stances.set(key, { ...(stances.get(key) ?? stance), text: feedback.value });
            keepStances();
        });
    }
    return { agree, feedback, isAye: stance.isAye };
}

/** A field for the navigator's own words on [key], kept in the stances. */
function stanceField(key, label, prompt) {
    const field = el("textarea", { id: `stance-${key}`, rows: 2, maxlength: 4000, placeholder: prompt, "aria-label": label });
    field.value = stances.get(key)?.text ?? "";
    field.addEventListener("input", () => {
        stances.set(key, { isAye: false, text: field.value });
        keepStances();
    });
    return field;
}

/** Where the navigator stands on the questions and calls of [level], one line to each, for the greenlight to carry. */
function stancesText(level) {
    const questions = (level.questions ?? []).map((it, i) => {
        const stance = stanceOf(`${level.id}/${i}`);
        const hasRecommendation = /\*\*Recommendation:\*\*/i.test(it);
        if (hasRecommendation && stance.isAye) return `${i + 1}. Aye, as recommended.`;
        return `${i + 1}. ${stance.text.trim() || (hasRecommendation ? "Not as recommended." : "No answer.")}`;
    });
    const calls = (level.wake?.calls ?? level.calls ?? []).map((_, i) => {
        const stance = stanceOf(`${level.id}/c${i}`);
        return `Call ${i + 1}. ${stance.isAye ? "Aye." : stance.text.trim() || "Not as made."}`;
    });
    return [...questions, ...calls].join("\n");
}
