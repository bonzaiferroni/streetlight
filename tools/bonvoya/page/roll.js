// The roll: a section of documentation, flagged and rerolled until we are proud of it.

const ROLL_STORE = "bonvoya-flags";
// the flags not yet sent, by roll id
const unsent = new Map(Object.entries(JSON.parse(localStorage.getItem(ROLL_STORE) ?? "{}")));
// the version shown of each roll, when not the latest
const versionShown = new Map();
const flagsOf = id => unsent.get(id) ?? [];
// the rolls whose next flags are for training, off again once they are sent
const training = new Set();

function keepFlags(id, flags) {
    if (flags.length) unsent.set(id, flags);
    else unsent.delete(id);
    localStorage.setItem(ROLL_STORE, JSON.stringify(Object.fromEntries(unsent)));
}

/** The lines of a flag's text, each of which may sit in a block of its own. */
const piecesOf = text => text.split(/\n+/).map(it => it.trim()).filter(it => it.length > 2);

/** The version of a roll shown, and buttons for the others. */
function versionTabs(level) {
    const versions = level.versions;
    const at = Math.min(versionShown.get(level.id) ?? versions.length - 1, versions.length - 1);
    if (versions.length < 2) return el("span", { class: "kind" }, "v1");
    return el("div", { class: "versions", role: "group", "aria-label": "Versions" }, ...versions.map((_, i) =>
        button(`v${i + 1}`, () => { versionShown.set(level.id, i); draw(); }, { class: "quiet", "aria-pressed": String(i === at) })));
}

/** The paragraphs and list items of rendered markdown, the parts a flag or a change is marked on. */
const unitsOf = blocks => blocks.flatMap(it => /^(UL|OL)$/.test(it.tagName) ? [...it.children] : [it]);

function rollView(level, isLive) {
    const versions = level.versions;
    const latest = versions.length - 1;
    const at = Math.min(versionShown.get(level.id) ?? latest, latest);
    const isLatest = at === latest;
    const canFlag = isLive && isLatest && isServed;
    const settled = eventsAbout(level, "settle").length > 0;
    const flags = canFlag ? flagsOf(level.id) : [];
    const blocks = markdown(versions[at]);
    const units = unitsOf(blocks);
    const cut = level.cuts?.[at + 1];
    if (at > 0 && !cut) markChanges(units, unitsOf(markdown(versions[at - 1])), level.rounds?.[at - 1] ?? []);
    for (const unit of units) {
        if (flags.some(flag => piecesOf(flag.text).some(piece => unit.textContent.includes(piece)))) unit.classList.add("flagged");
    }
    const sentOn = eventsAbout(level, "flags").filter(it => it.version === versions.length).length > 0;
    return [
        level.source ? el("p", { class: "gist source" }, "For ", el("code", {}, level.source)) : null,
        cut ? el("p", { class: "legend" }, "Removed: ", el("del", {}, cut)) : at > 0 ? el("p", { class: "legend" }, el("mark", { class: "rerolled" }, "rerolled from a flag"), " ", el("mark", { class: "carried" }, "carried by a ruling")) : null,
        el("article", { class: "paper roll", "data-roll": canFlag && !settled ? level.id : null, "data-version": versions.length, "data-is-rerolling": sentOn ? "" : null }, ...blocks),
        settled ? el("p", { class: "lit" }, "Settled. Leadline carries it to its source.")
            : canFlag ? flagDesk(level, flags, sentOn) : null,
    ];
}

/** A switch to keep the round's flags as guidance for documents to come, off by default. */
function trainingSwitch(id) {
    const it = button(el("span", { class: "knob" }), () => {
        if (!training.delete(id)) training.add(id);
        it.setAttribute("aria-checked", String(training.has(id)));
    }, { class: "switch", role: "switch", "aria-checked": String(training.has(id)), "aria-labelledby": `training-${id}` });
    return el("div", { class: "training", title: "Keep these flags to guide documents to come" }, it, el("span", { id: `training-${id}` }, "Training"));
}

function flagDesk(level, flags, sentOn) {
    if (sentOn && !flags.length) return el("p", { class: "lit" }, "Flags sent. The reroll is coming.");
    const rows = flags.map((flag, i) => {
        const reason = el("input", { type: "text", id: `reason-${level.id}-${i}`, placeholder: "Why, if ye like", "aria-label": "Reason", maxlength: 4000 });
        reason.value = flag.reason;
        reason.addEventListener("input", () => {
            flags[i] = { ...flag, reason: reason.value };
            keepFlags(level.id, flags);
        });
        return el("li", {},
            el("blockquote", {}, flag.text),
            el("div", { class: "flag-row" }, reason,
                button("Remove", () => { keepFlags(level.id, flags.filter((_, j) => j !== i)); draw(); }, { class: "quiet" })));
    });
    return el("section", { class: "flags" },
        el("h3", {}, flags.length ? `Flags · ${flags.length}` : "Flags"),
        flags.length ? el("ol", {}, ...rows) : el("p", { class: "gist" }, "Select a passage to flag it for a reroll, or to remove it."),
        el("div", { class: "choices" },
            button("Send for a reroll", async () => {
                const sent = flagsOf(level.id);
                if (await sendEvent({ kind: "flags", about: level.id, flags: sent, version: level.versions.length, training: training.has(level.id) })) {
                    keepFlags(level.id, []);
                    training.delete(level.id);
                }
                draw();
            }, { class: "go", disabled: flags.length ? null : "" }),
            flags.length ? trainingSwitch(level.id) : null,
            flags.length ? null : button("Proud of it", () => sendEvent({ kind: "settle", about: level.id }))));
}

// --- what changed from one version to the next

/** Marks each part that changed from [before], as rerolled when a flag of [round] fell in it, or else as carried. */
function markChanges(units, before, round) {
    const beforeTexts = new Set(before.map(it => it.textContent));
    const wordsOf = node => textNodes(node).flatMap(it => it.data.split(/\s+/).filter(Boolean)).map(keyOf);
    for (const unit of units) {
        if (beforeTexts.has(unit.textContent)) continue;
        const words = new Set(wordsOf(unit));
        const overlap = it => wordsOf(it).filter(word => words.has(word)).length;
        const was = before.reduce((best, it) => !best || overlap(it) > overlap(best) ? it : best, null);
        const wasText = was && overlap(was) > 0 ? was.textContent : "";
        const isRerolled = round.some(flag => piecesOf(flag.text).some(piece => wasText.includes(piece) || unit.textContent.includes(piece)));
        unit.classList.add(isRerolled ? "rerolled" : "carried");
        markNewWords(unit, wasText ? wordsOf(was) : []);
    }
}

/** A word as it is compared, without its case or the marks around it. */
const keyOf = word => word.toLowerCase().replace(/^[^\p{L}\p{N}]+|[^\p{L}\p{N}]+$/gu, "") || word;

function textNodes(node) {
    const walker = document.createTreeWalker(node, NodeFilter.SHOW_TEXT);
    const nodes = [];
    while (walker.nextNode()) nodes.push(walker.currentNode);
    return nodes;
}

/** Wraps the words of [unit] that [wasWords] did not hold, by the longest run the two share. */
function markNewWords(unit, wasWords) {
    const nodes = textNodes(unit);
    const words = nodes.flatMap(it => it.data.split(/\s+/).filter(Boolean)).map(keyOf);
    const table = Array.from({ length: words.length + 1 }, () => new Uint16Array(wasWords.length + 1));
    for (let i = words.length - 1; i >= 0; i--) for (let j = wasWords.length - 1; j >= 0; j--) {
        table[i][j] = words[i] === wasWords[j] ? table[i + 1][j + 1] + 1 : Math.max(table[i + 1][j], table[i][j + 1]);
    }
    const isKept = [];
    for (let i = 0, j = 0; i < words.length;) {
        if (j < wasWords.length && words[i] === wasWords[j]) { isKept[i++] = true; j++; }
        else if (j < wasWords.length && table[i][j + 1] >= table[i + 1][j]) j++;
        else isKept[i++] = false;
    }
    let index = 0;
    for (const node of nodes) {
        let isChanged = false;
        const pieces = node.data.split(/(\s+)/).filter(it => it !== "").map(part => {
            if (!part.trim() || isKept[index++]) return document.createTextNode(part);
            isChanged = true;
            return el("mark", { class: "new" }, part);
        });
        if (isChanged) node.replaceWith(...pieces);
    }
}

// --- the tools over a selection: one flags it, and one removes it

const selectionTools = document.getElementById("selection-tools");
const flagButton = document.getElementById("flag-selection");
const cutButton = document.getElementById("cut-selection");

/** The roll that takes flags with a selection inside it, and the selection's range, or `null`. */
function selectionInRoll() {
    const selection = getSelection();
    const range = selection.rangeCount ? selection.getRangeAt(0) : null;
    const container = range && (range.commonAncestorContainer.nodeType === 1 ? range.commonAncestorContainer : range.commonAncestorContainer.parentElement);
    const roll = container?.closest(".roll[data-roll]");
    return roll && !selection.isCollapsed && selection.toString().trim() ? { roll, range, text: selection.toString().trim() } : null;
}

/** Shows the tools under a selection inside a roll that takes flags. */
function placeSelectionTools() {
    const selected = selectionInRoll();
    selectionTools.hidden = !selected;
    if (!selected) return;
    const rect = selected.range.getBoundingClientRect();
    selectionTools.style.top = `${Math.min(rect.bottom + 8, innerHeight - 52)}px`;
    selectionTools.style.left = `${Math.max(rect.left, 8)}px`;
    // a reroll on its way was written without the cut
    cutButton.hidden = "isRerolling" in selected.roll.dataset;
    cutButton.classList.remove("refused");
}

document.addEventListener("selectionchange", placeSelectionTools);
addEventListener("scroll", placeSelectionTools, { passive: true });
// pressing a tool keeps the selection it is for
selectionTools.addEventListener("pointerdown", event => event.preventDefault());

flagButton.addEventListener("click", () => {
    const { roll, text } = selectionInRoll() ?? {};
    if (!roll) return;
    const id = roll.dataset.roll;
    keepFlags(id, [...flagsOf(id), { text, reason: "" }]);
    getSelection().removeAllRanges();
    draw();
    document.getElementById(`reason-${id}-${flagsOf(id).length - 1}`)?.focus({ preventScroll: true });
});

cutButton.addEventListener("click", async () => {
    const { roll, range, text } = selectionInRoll() ?? {};
    if (!roll) return;
    // where the passage begins, counted without spaces, which markdown and the page do not share
    const before = document.createRange();
    before.setStart(roll, 0);
    before.setEnd(range.startContainer, range.startOffset);
    const start = before.toString().replace(/\s/g, "").length;
    const isCut = await sendEvent({ kind: "cut", about: roll.dataset.roll, text, start, version: Number(roll.dataset.version) });
    if (isCut) getSelection().removeAllRanges();
    else cutButton.classList.add("refused");
});
