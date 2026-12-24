// The levels of the focus, each kind with its view in the porthole.

const KIND_LABELS = { parlay: "Parlay", bounty: "Bounty", item: "Sweep item", choice: "Question", wording: "Wording", review: "Review" };

const VIEWS = {
    parlay: (level, isLive) => [
        ...markdown(level.body ?? ""),
        bountiesOf(level, isLive && isServed),
        linksOf(level),
        isLive ? itemActions(level, "Greenlight") : null,
    ],

    bounty: (level, isLive) => {
        const sweep = level.sweep ?? [];
        const swept = sweep.filter(isSettled).length;
        return [
            level.gist ? el("p", { class: "gist lead" }, ...inline(level.gist)) : null,
            ...markdown(level.body ?? ""),
            sweep.length ? part("The sweep", "sweep", `${swept}/${sweep.length}`,
                el("ol", {}, ...sweep.map((it, i) => el("li", { class: it.status }, el("span", { class: "tag" }, String(i + 1)), el("div", {}, ...inline(it.name)))))) : null,
            linksOf(level),
            level.doc ? docOf(level.doc, !level.body && !sweep.length) : null,
            isLive ? itemActions(level, sweep.length && swept === sweep.length ? "Settle the bounty" : "Set sail on the sweep") : null,
        ];
    },

    item: (level, isLive, stack) => {
        const bounty = stack.find(it => it.kind === "bounty");
        return [
            wakeOf(bounty, isLive),
            level.gist ? el("p", { class: "gist lead" }, ...inline(level.gist)) : null,
            ...markdown(level.body ?? ""),
            impactOf(level.impact),
            cargoOf(level.cargo),
            sheetPart("See it", level.demos),
            sheetPart("Proof", level.proof),
            callsOf(level, level.calls, isLive && isServed),
            questionsOf(level, isLive && isServed),
            sheetPart("Closes", level.closes),
            linksOf(level),
            level.steps?.length ? el("ol", { class: "steps" }, ...level.steps.map(it => el("li", {}, ...inline(it)))) : null,
            isLive ? itemActions(level, level.stashes ? "Committed" : "Greenlight", level.stashes ? tossButton(level) : null) : null,
        ];
    },

    choice: (level, isLive) => {
        const chosen = eventsAbout(level, "answer").at(-1)?.text;
        return [
            ...markdown(level.body ?? ""),
            el("div", { class: "options" }, ...level.options.map((option, i) => {
                const label = [el("strong", {}, ...inline(option.label)), option.detail ? el("span", {}, ...inline(option.detail)) : null,
                    i === level.recommended ? el("em", { class: "pick" }, "Leadline's pick") : null];
                return isLive && isServed
                    ? button(label, () => sendEvent({ kind: "answer", about: level.id, text: option.label }), { class: "option", "aria-pressed": String(chosen === option.label) })
                    : el("div", { class: "option" }, ...label);
            })),
            chosen && !level.options.some(it => it.label === chosen) ? el("p", { class: "answer" }, chosen) : null,
            isLive && isServed ? replyForm(`answer-${level.id}`, "Or answer in yer own words", "Answer",
                text => sendEvent({ kind: "answer", about: level.id, text })) : null,
        ];
    },

    wording: (level, isLive) => rollView(level, isLive),

    review: (level, isLive) => {
        const wake = level.wake;
        return [
            ...markdown(level.body ?? ""),
            el("section", { class: "part seen" },
                el("header", {}, el("h3", {}, "What ye'll see")),
                el("div", { class: "seen-body" }, ...markdown(wake.summary ?? ""), demosOf(wake.demos))),
            callsOf(level, wake.calls, isLive && isServed),
            wake.follows?.length ? part("Follow-ups", "follows", wake.follows.length, el("ul", {}, ...wake.follows.map(it => el("li", {}, ...inline(it))))) : null,
            questsOf(wake.quests),
            isLive ? itemActions(level, "All good") : null,
        ];
    },
};

// --- the parts of a level

/** The bounties still open on the voyage underway, for the navigator to choose the next from at a parlay. */
function bountiesOf(level, canChoose) {
    const voyage = charts.voyages.find(it => it.id === charts.focus?.voyage);
    const all = (voyage?.legs ?? []).flatMap(leg => leg.items.filter(it => !isSettled(it)).map(it => ({ ...it, leg: leg.name })));
    // in the agent's order when it gives one, the first being what a greenlight sails, and the rest after
    const order = (level.bounties ?? []).map(name => name.toLowerCase());
    const rank = it => { const at = order.indexOf(it.name.toLowerCase()); return at < 0 ? order.length : at; };
    const open = all.map((it, i) => ({ it, i })).sort((a, b) => rank(a.it) - rank(b.it) || a.i - b.i).map(({ it }) => it);
    if (!open.length) return null;
    const chosen = eventsAbout(level, "answer").map(it => it.text);
    return part("The bounties", "bounties", open.length, el("ol", {}, ...open.map((it, i) => el("li", { class: it.status },
        el("span", { class: "tag" }, String(i + 1)),
        el("div", {},
            el("strong", {}, ...inline(it.name)), el("span", { class: "leg-name" }, ` · ${it.leg}`),
            el("p", { class: "gist" }, ...inline(it.gist)),
            canChoose ? (chosen.includes(`Sail: ${it.name}`) ? el("span", { class: "lit" }, "Chosen.")
                : button("Set sail", () => sendEvent({ kind: "answer", about: level.id, text: `Sail: ${it.name}` }), { class: "quiet" })) : null)))));
}

const LETTERS = "abcdefghijklmnopqrstuvwxyz";

/** The types, functions and strings an item brings in, lettered so they can be named in the terminal. */
function cargoOf(cargo) {
    if (!cargo?.length) return null;
    return part("Cargo", "cargo", cargo.length, el("ol", {}, ...cargo.map((it, i) =>
        el("li", {}, el("span", { class: "tag" }, LETTERS[i] ?? i + 1), el("div", {}, ...inline(it))))));
}

// the kinds of impact, written as a prefix such as "guard: ", each shown by its icon from the site
const IMPACT_ICONS = { ui: "eye", ux: "bolt", guard: "shield", communication: "mail", database: "database" };

function impactOf(impact) {
    if (!impact?.length) return null;
    return part("Impact", "impact", impact.length, el("ul", {}, ...impact.map(it => {
        const [, kind, text] = it.match(/^(\w+):\s*(.*)$/s) ?? [];
        const icon = IMPACT_ICONS[kind?.toLowerCase()];
        if (!icon) return el("li", {}, el("div", {}, ...inline(it)));
        return el("li", { "data-kind": kind.toLowerCase(), title: kind, style: `--icon: url(/www/icon/${icon}-small.svg)` }, el("div", {}, ...inline(text)));
    })));
}

/** The questions to settle, numbered, each with Leadline's recommendation and, while live, a switch to agree with it. */
function questionsOf(level, canAnswer) {
    const questions = level.questions;
    if (!questions?.length) return null;
    return part("Questions", "questions", questions.length, el("ol", {}, ...questions.map((it, i) => {
        const [question, recommendation] = it.split(/\s*\*\*Recommendation:\*\*\s*/i);
        const stance = canAnswer && recommendation ? stanceSwitch(`${level.id}/${i}`, `Aye on question ${i + 1}`, "Where ye stand instead") : null;
        let feedback = stance?.feedback ?? null;
        // a question with no recommendation is answered in words
        if (canAnswer && !recommendation) feedback = stanceField(`${level.id}/${i}`, `Answer to question ${i + 1}`, "Yer answer");
        return el("li", { class: stance && !stance.isAye ? "differs" : "" },
            el("span", { class: "tag" }, String(i + 1)),
            el("div", {},
                el("p", {}, ...inline(question)),
                recommendation ? el("div", { class: "recommends" },
                    el("p", {}, el("span", { class: "rec-label" }, "Leadline recommends"), ...inline(recommendation.charAt(0).toUpperCase() + recommendation.slice(1))),
                    stance?.agree) : null,
                feedback));
    })));
}

/** The calls Leadline made where the shape was uncertain, each with a switch to wave it through. */
function callsOf(level, calls, canAnswer) {
    if (!calls?.length) return null;
    return part("Calls I made", "calls", calls.length, el("ol", {}, ...calls.map((it, i) => {
        const stance = canAnswer ? stanceSwitch(`${level.id}/c${i}`, `Aye on call ${i + 1}`, "What ye'd rather") : null;
        return el("li", { class: stance && !stance.isAye ? "differs" : "" },
            el("span", { class: "tag" }, String(i + 1)),
            el("div", {}, el("div", { class: "call" }, el("p", {}, ...inline(it)), stance?.agree), stance?.feedback));
    })));
}

/** A part of a moon stash's review sheet, written in markdown. */
function sheetPart(title, text) {
    if (!text) return null;
    return el("section", { class: "part seen" }, el("header", {}, el("h3", {}, title)), el("div", { class: "seen-body" }, ...markdown(text)));
}

function linksOf(level) {
    const links = (level.links ?? []).map(it => el("a", { href: charts.fleet.site + it.path, target: "_blank" }, it.name));
    return links.length ? el("p", { class: "links" }, "See it on the site: ", ...links) : null;
}

/** The [demo] links of [demos], each to its page of the site. */
function demosOf(demos) {
    if (!demos?.length) return null;
    return el("p", { class: "links" }, ...demos.map(it => el("a", { href: charts.fleet.site + it.path, target: "_blank" }, it.name, " ", el("span", { class: "demo" }, "[demo]"))));
}

/** The wake: the item swept last on [bounty], with what it did, its demos, its commit, and a way to revisit it. */
function wakeOf(bounty, isLive) {
    const wake = bounty?.wake;
    if (!wake) return null;
    const asked = eventsAbout(bounty, "revisit").length > 0;
    const revisit = isLive && isServed && !charts.focus.stack.some(it => it.kind === "review")
        ? (asked ? el("span", { class: "lit" }, "Revisit asked.") : button("Revisit", () => sendEvent({ kind: "revisit", about: bounty.id }), { class: "quiet" }))
        : null;
    return el("section", { class: "wake", "aria-label": "In our wake" },
        el("header", {}, el("span", { class: "kicker" }, "In our wake"), el("strong", {}, ...inline(wake.name)), revisit),
        wake.summary ? el("div", {}, ...markdown(wake.summary)) : null,
        demosOf(wake.demos),
        wake.commit || wake.delta ? el("p", { class: "wake-meta" },
            wake.commit ? ["Commit: ", el("em", {}, wake.commit)] : null,
            wake.commit && wake.delta ? " · " : null,
            wake.delta ? ["Delta: ", wake.delta] : null) : null,
        questsOf(wake.quests));
}

/** The moon quests an item queued, for a voyage to take up. */
function questsOf(quests) {
    if (!quests?.length) return null;
    return part("Moon quests", "quests", quests.length, el("ul", {}, ...quests.map(it => el("li", {}, el("div", {}, ...inline(it))))));
}
