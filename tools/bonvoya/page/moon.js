// A moon voyage: one feed of its quests, bounties and questions, beside our exchange.

const moonDay = new Intl.DateTimeFormat("en-US", { month: "long", day: "numeric" });

const moonName = moon => {
    const number = moon.id.match(/-\d{2}-\d{2}-(\d+)$/)?.[1];
    return `Moon voyage, ${moonDay.format(new Date(moon.started))}${number ? `, the ${["", "", "second", "third", "fourth"][number] ?? `${number}th`}` : ""}`;
};

/** Whether the navigator has a bounty to sort or a question to answer. */
const hasUnsorted = moon => moon.bounties.some(it => !charts.replies[moon.id].verdicts[it.name]) || moon.questions.some(it => !charts.replies[moon.id].answers[it.id]);

/** The moon as it looks on the day of [date], its lit side a half circle and an ellipse. */
function moonFace(date) {
    const synodicDays = 29.530588853;
    const newMoon = Date.UTC(2000, 0, 6, 18, 14);
    const days = (date - newMoon) / 86400000;
    const phase = (days / synodicDays % 1 + 1) % 1;
    const bulge = Math.cos(phase * Math.PI * 2) * 30;
    const isWaxing = phase < 0.5;
    const lit = `M32 2A30 30 0 0 ${isWaxing ? 1 : 0} 32 62A${Math.abs(bulge)} 30 0 0 ${(bulge > 0) === isWaxing ? 0 : 1} 32 2Z`;
    return svg("svg", { class: "moon", viewBox: "0 0 64 64", "aria-hidden": "true" }, svg("circle", { cx: 32, cy: 32, r: 30 }), svg("path", { d: lit }));
}

const millions = count => (count / 1e6).toFixed(1);

/** A moon voyage in the voyage's layout: the porthole and log on the bench, the work and the catch beside them. */
function moonDeck(moon) {
    const { used, limit } = moon.tokens;
    const paper = moonPaper(moon);
    const bench = paper ?? [
        el("header", { class: "bench-head" },
            el("a", { class: "back", href: "#" }, "Overview"),
            el("div", { class: "moon-head" }, moonFace(new Date(moon.started)), el("h1", {}, moonName(moon))),
            el("p", { class: "gist" }, moon.focus),
            el("p", { class: "tokens" },
                el("meter", { value: used, max: limit, "aria-label": "Tokens used" }),
                `${millions(used)}M of ${millions(limit)}M tokens`)),
        waitingOf(moon),
        ...feedWithFilters(moonFeed(moon)),
    ];
    return el("div", { class: "deck" },
        el("main", { class: "bench" }, ...[bench].flat().filter(Boolean)),
        el("aside", { class: "sidebar", "aria-label": "Our exchange" }, el("div", { class: "sidebar-scroll" },
            el("div", { class: "plan" }, el("h2", {}, "Our exchange"), moonExchangeOf(moon),
                isServed ? moonReplyForm(moon, "message", "", "A word for Leadline", "Send")
                    : el("p", { class: "gist" }, "Run bonvoya.py serve to answer from this page.")))));
}

/** What waits on the navigator: the questions unanswered and the bounties unsorted, with a link to the oldest. */
function waitingOf(moon) {
    const given = charts.replies[moon.id];
    const questions = moon.questions.filter(it => !given.answers[it.id]);
    const bounties = moon.bounties.filter(it => !given.verdicts[it.name]);
    if (!questions.length && !bounties.length) return null;
    const waiting = [questions.length ? plural(questions.length, "question") : null, bounties.length ? `${bounties.length} ${bounties.length > 1 ? "bounties" : "bounty"} to sort` : null];
    const oldest = questions[0] ? `question-${questions[0].id}` : `bounty-${bounties[0].name}`;
    const link = el("a", { href: `#${oldest}` }, "The oldest");
    // the address stays that of the voyage
    link.addEventListener("click", event => {
        event.preventDefault();
        document.getElementById(oldest)?.scrollIntoView({ behavior: "smooth", block: "center" });
    });
    return el("p", { class: "waiting" }, `Waiting on ye: ${waiting.filter(Boolean).join(", ")}. `, link);
}

/** The navigator's words and Leadline's replies, oldest first. */
function moonExchangeOf(moon) {
    const lines = [...charts.replies[moon.id].messages.map(it => ({ ...it, from: "navigator" })), ...(moon.exchange ?? []).map(it => ({ ...it, from: "leadline" }))];
    return lines.length ? chatOf(lines) : el("p", { class: "gist" }, "No words yet.");
}

// --- the navigator's replies

async function sendReply(moon, kind, about, text) {
    if (!await post("/replies", { moon: moon.id, kind, about, text })) return false;
    const given = charts.replies[moon.id];
    if (kind === "verdict") given.verdicts[about] = text;
    if (kind === "answer") given.answers[about] = text;
    if (kind === "message") given.messages.push({ at: new Date().toISOString(), text });
    if (kind === "steer") given.steers[about] = text;
    draw();
    return true;
}

const moonReplyForm = (moon, kind, about, label, action) =>
    replyForm(`reply-${moon.id}-${kind}-${about}`, label, action, text => sendReply(moon, kind, about, text));

/** The buttons that keep or toss [bounty], none when the page cannot send a reply. */
function choicesOf(moon, bounty) {
    if (!isServed) return null;
    const verdict = charts.replies[moon.id].verdicts[bounty.name];
    const choice = (value, label) => button(label, () => sendReply(moon, "verdict", bounty.name, verdict === value ? "" : value),
        { id: `${value}-${bounty.name}`, "aria-pressed": String(verdict === value), "aria-label": `${label} ${bounty.name}` });
    return el("div", { class: "choices" }, choice("keep", "Keep"), choice("toss", "Toss"));
}

/** The buttons that steer [item], the one underway: skip it, or go deeper. Leadline heeds a steer at its next look. */
function steeringOf(moon, item) {
    if (!isServed || moon.ended) return null;
    const steer = charts.replies[moon.id].steers[item.name];
    return el("div", { class: "choices" }, ...[["skip", "Skip"], ["deeper", "Go deeper"]].map(([value, label]) =>
        button(label, () => sendReply(moon, "steer", item.name, steer === value ? "" : value), { class: "quiet", "aria-pressed": String(steer === value) })));
}

// --- the feed

const FEED_LABELS = { walk: "Walks", fix: "Fixes", tests: "Tests", lab: "Labs", survey: "Surveys", bonvoya: "Bonvoya", review: "Reviews", quest: "Other quests",
    bounty: "Bounties", question: "Questions", note: "Notes", summary: "Summary" };

// the kinds of card shown in a moon voyage's feed, none meaning every kind, kept across visits
const feedShown = new Set(JSON.parse(localStorage.getItem("bonvoya.feedShown") ?? "[]"));

/** The feed's cards of the kinds toggled on, or every card when none is, over a bar of toggles stuck to the foot of the feed. */
function feedWithFilters(cards) {
    const present = new Set(cards.map(it => it.dataset.kind));
    const kinds = Object.keys(FEED_LABELS).filter(it => present.has(it));
    const shown = cards.filter(it => !feedShown.size || feedShown.has(it.dataset.kind));
    // a click shows that kind alone, or every kind when it was alone already; a shift-click adds or takes away one
    const toggles = kinds.map(kind => button(FEED_LABELS[kind] ?? kind, event => {
        if (event.shiftKey) {
            if (feedShown.has(kind)) feedShown.delete(kind); else feedShown.add(kind);
        } else {
            const isAlone = feedShown.size === 1 && feedShown.has(kind);
            feedShown.clear();
            if (!isAlone) feedShown.add(kind);
        }
        localStorage.setItem("bonvoya.feedShown", JSON.stringify([...feedShown]));
        draw();
    }, { class: "quiet", "aria-pressed": String(feedShown.has(kind)) }));
    return [
        el("ol", { class: "feed", "aria-label": "The voyage" }, ...shown),
        el("nav", { class: "feed-filters", "aria-label": "Show only" }, ...toggles),
    ];
}

/** The voyage as one feed, oldest first: each quest as it went, each bounty and question as it was raised, and the summary. */
function moonFeed(moon) {
    const at = time => el("time", {}, new Date(time).toLocaleTimeString([], { hour: "numeric", minute: "2-digit" }));
    const shown = new Set();
    const cards = moon.entries.flatMap(entry => {
        if (entry.kind === "started") {
            const item = moon.items.find(it => it.name === entry.text);
            if (!item || shown.has(item.name)) return [];
            shown.add(item.name);
            const card = questCard(moon, item, at(entry.at));
            // a quest that writes a bounty is not a bounty to sort, so it files with the other quests
            card.dataset.kind = !item.kind || item.kind === "bounty" ? "quest" : item.kind;
            return [card];
        }
        if (entry.kind === "bounty") {
            const bounty = moon.bounties.find(it => it.name === entry.text);
            return bounty ? [el("li", { class: "card bounty", id: `bounty-${bounty.name}`, "data-kind": "bounty" }, el("header", {}, el("span", { class: "kicker" }, "Bounty"), at(entry.at)),
                el("ul", { class: "rows" }, bountyRow(moon, bounty)))] : [];
        }
        if (entry.kind === "question") {
            const question = moon.questions.find(it => it.text === entry.text);
            return question ? [el("li", { class: "card question", id: `question-${question.id}`, "data-kind": "question" }, el("header", {}, el("span", { class: "kicker" }, "Question"), at(entry.at)),
                el("ul", { class: "rows" }, questionRow(moon, question)))] : [];
        }
        if (entry.kind === "note") return [el("li", { class: "card note", "data-kind": "note" }, el("p", {}, ...inline(entry.text)), at(entry.at))];
        return [];
    });
    if (moon.summary) cards.push(el("li", { class: "card summary", "data-kind": "summary" }, el("header", {}, el("span", { class: "kicker" }, "Back in port"), moon.ended ? at(moon.ended) : null),
        el("p", {}, ...inline(moon.summary)), moon.first ? el("p", { class: "first" }, el("strong", {}, "Look first at "), ...inline(moon.first)) : null));
    return cards;
}

/** A quest's card: its kind, its steps laid out in a row, each turn with its screenshot, its report and its stashes. */
function questCard(moon, item, started) {
    const steps = item.steps ?? [];
    const turns = steps.filter(it => it.turn);
    const work = workOf(item).map(({ label, hash, repo }) => el("span", { class: "work" }, `${label} `,
        isServed ? el("a", { href: `#${moon.id}/work/${hash}` }, el("code", {}, hash)) : el("code", {}, hash), repo !== "." ? ` in ${repo}` : ""));
    return el("li", { class: `card quest ${item.status} ${item.outcome ?? ""}` },
        el("header", {}, markOf(item.status), item.kind ? el("span", { class: "kicker" }, item.kind) : null, el("strong", {}, item.name),
            item.doc ? el("a", { href: isServed ? `#${moon.id}/report/${encodeURIComponent(item.name)}` : `../../${item.doc}` }, "The report") : null, started),
        item.gist ? el("p", { class: "gist" }, ...inline(item.gist)) : null,
        steps.length ? el("ol", { class: "steps" }, ...steps.map(it => el("li", { class: it.turn ? "turn" : "" }, ...inline(it.text)))) : null,
        ...turns.map(it => el("div", { class: "turn-note" }, el("p", {}, el("strong", {}, ...inline(it.text)), ": ", ...inline(it.turn)),
            it.shot ? inline(`![${it.text}](${it.shot})`) : null)),
        // the report, beside the vista where the quest came out
        item.note ? el("div", { class: item.shot ? "turn-note" : "" }, el("p", {}, ...inline(item.note)),
            item.shot && !turns.some(it => it.shot === item.shot) ? inline(`![Where ${item.name} came out](${item.shot})`) : null) : null,
        work.length ? el("p", { class: "note" }, ...work) : null,
        item.status === "underway" ? steeringOf(moon, item) : null);
}

function bountyRow(moon, bounty) {
    const verdict = charts.replies[moon.id].verdicts[bounty.name];
    return el("li", { class: `catch ${verdict ?? ""}` },
        el("div", {}, el("a", { href: isServed ? `#${moon.id}/doc/${bounty.name}` : `../../${bounty.doc}` }, bounty.name), el("p", { class: "gist" }, bounty.gist)),
        choicesOf(moon, bounty));
}

function questionRow(moon, question) {
    const answer = charts.replies[moon.id].answers[question.id];
    const head = [el("strong", {}, ...inline(question.text)), el("p", { class: "gist" }, ...inline(`Leadline recommends: ${question.recommendation}`))];
    if (answer) return el("li", {}, ...head, el("p", { class: "answer" }, answer),
        isServed ? button("Change answer", () => {
            drafts.set(`reply-${moon.id}-answer-${question.id}`, answer);
            sendReply(moon, "answer", question.id, "");
        }, { class: "quiet" }) : null);
    return el("li", {}, ...head, ...(isServed ? [
        button("Aye, as recommended", () => sendReply(moon, "answer", question.id, "Aye, as recommended.")),
        moonReplyForm(moon, "answer", question.id, "Or answer in yer own words", "Answer"),
    ] : []));
}

// --- the review desk: a bounty or an item's work, read in the page

/** The stashes that hold an item's work, or the commit that does on the first voyages. */
function workOf(item) {
    if (item.commit) return [{ label: "Commit", hash: item.commit, repo: item.repo }];
    return (item.stashes ?? []).map(it => ({ label: "Stash", ...it }));
}

/** The paper the address names, or `null` when it names none. */
function moonPaper(moon) {
    const [, kind, name] = address();
    // a quest's report reads as a bounty does, with no verdict to give
    const report = kind === "report" && moon.items.find(it => it.name === decodeURIComponent(name) && it.doc);
    const bounty = (kind === "doc" && moon.bounties.find(it => it.name === name)) || (report && { name: report.name, doc: report.doc, isReport: true });
    const item = kind === "work" && moon.items.find(it => workOf(it).some(work => work.hash === name));
    if (!bounty && !item) return null;
    const url = bounty ? `/${bounty.doc}` : `/work/${name}`;
    const list = bounty ? moon.bounties.map(it => it.name) : moon.items.flatMap(workOf).map(it => it.hash);
    const next = bounty?.isReport ? null : list[list.indexOf(name) + 1];
    const text = papers.get(url);
    if (text === undefined && !reading.has(url)) readPaper(url);
    const body = text === undefined ? [el("p", {}, "Reading…")] : text === null ? [el("p", {}, "It could not be read. It may have been moved or renamed.")]
        : bounty ? markdown(text) : diff(text);
    return [
        el("a", { class: "back", href: `#${moon.id}` }, moonName(moon)),
        bounty ? null : el("h1", {}, item.name),
        bounty ? null : el("p", { class: "gist" }, item.note ?? ""),
        el("article", { class: "paper" }, ...body),
        bounty && !bounty.isReport ? choicesOf(moon, bounty) : null,
        next ? el("p", { class: "next" }, el("a", { href: `#${moon.id}/${kind}/${next}` }, bounty ? "Next bounty" : "Next item")) : null,
    ].filter(Boolean);
}
