// Draws the voyages of logs/bonvoya, and draws them again when a file there changes. The data comes by script tag
// rather than fetch, so the page also works opened from disk.
const DATA = "../../logs/bonvoya/";
const REFRESH_MS = 3000;
const SVG = "http://www.w3.org/2000/svg";

const chart = document.getElementById("chart");
const logbook = document.getElementById("logbook");
const consoleLines = document.getElementById("console");
const islandLayer = svg("g");
const routeLayer = svg("g");
const labelLayer = svg("g");
const ship = svg("g", { class: "ship" }, svg("path", { d: "M-2-34V-8H-18ZM3-28L18-8H3ZM-22-4H22L14 8H-14Z" }));
chart.append(islandLayer, routeLayer, labelLayer, ship);

let received = {};
let fleetNow = null;
let voyages = [];
let entries = [];
let sideQuest = null;
let moons = [];
let repliesTo = {};
let drawn = "";

// the calls the data files make
window.fleet = value => { received.fleet = value; };
window.log = value => { received.log = value; };
window.porthole = value => { received.porthole = value; };
window.moon = value => { received[value.id] = value; };
window.replies = value => { received[`replies-${value.id}`] = value; };
window.voyage = value => { received[value.id] = value; };

function svg(tag, attributes = {}, ...children) {
    const element = document.createElementNS(SVG, tag);
    for (const [name, value] of Object.entries(attributes)) element.setAttribute(name, value);
    element.append(...children);
    return element;
}

function el(tag, attributes = {}, ...children) {
    const element = document.createElement(tag);
    for (const [name, value] of Object.entries(attributes)) element.setAttribute(name, value);
    element.append(...children.filter(it => it != null));
    return element;
}

const load = name => new Promise(resolve => {
    const script = el("script", { src: `${DATA}${name}.js?${Date.now()}` });
    script.onload = script.onerror = () => { script.remove(); resolve(); };
    document.head.append(script);
});

async function refresh() {
    received = {};
    await Promise.all(["fleet", "log", "porthole"].map(load));
    if (received.fleet) {
        const moonIds = received.fleet.moons ?? [];
        await Promise.all([...received.fleet.voyages, ...moonIds, ...moonIds.map(it => `replies-${it}`)].map(load));
        const state = JSON.stringify(Object.entries(received).sort(([a], [b]) => a < b ? -1 : 1));
        if (state !== drawn) {
            drawn = state;
            fleetNow = received.fleet;
            voyages = fleetNow.voyages.map(it => received[it]).filter(Boolean);
            entries = received.log ?? [];
            sideQuest = received.porthole ?? null;
            moons = moonIds.map(it => received[it]).filter(Boolean);
            repliesTo = Object.fromEntries(moonIds.map(it => [it, received[`replies-${it}`] ?? { verdicts: {}, answers: {}, messages: [] }]));
            draw();
            drawConsole();
        }
    } else if (!fleetNow) {
        logbook.replaceChildren(el("h1", {}, "No charts yet"), el("p", { class: "gist" }, "The voyages are read from logs/bonvoya/fleet.js."));
    }
    setTimeout(refresh, REFRESH_MS);
}

const isSettled = item => item.status === "done" || item.status === "dropped";
const itemsOf = voyage => (voyage.legs ?? []).flatMap(leg => leg.items);
const isLegSettled = leg => leg.items.length > 0 && leg.items.every(isSettled);
// the address of a page is its voyage, and for a paper on the review desk, what the paper is: #moon-2026-12-19/doc/moon-foo
const address = () => location.hash.slice(1).split("/");
const selectedMoon = () => moons.find(it => it.id === address()[0]);
const moonUnderway = () => moons.find(it => !it.ended);
const selected = () => voyages.find(it => it.id === address()[0]);
const plural = (count, noun) => `${count} ${noun}${count === 1 ? "" : "s"}`;

/** The leg a voyage is on: the one with an item underway, or else the first with work left. */
function legNow(voyage) {
    const legs = voyage.legs ?? [];
    const underway = legs.findIndex(leg => leg.items.some(it => it.status === "underway"));
    if (underway >= 0) return underway;
    const unsettled = legs.findIndex(leg => !isLegSettled(leg));
    return unsettled >= 0 ? unsettled : Math.max(legs.length - 1, 0);
}

function draw() {
    const focus = selected();
    const moon = selectedMoon();
    document.title = focus ? `${focus.name}, bonvoya` : moon ? `${moonName(moon)}, bonvoya` : "bonvoya";
    document.documentElement.classList.toggle("night", Boolean(moon ?? moonUnderway()));
    drawIslands(focus);
    drawRoutes(focus);
    keepingFocus(() => logbook.replaceChildren(...(focus ? voyagePage(focus) : moon ? moonPaper(moon) ?? moonPage(moon) : landingPage())));
}

// --- the chart

/** A coastline around a port, the same each time for the same id. */
function coast({ id, x, y, size }) {
    let seed = [...id].reduce((sum, it) => (sum * 31 + it.charCodeAt(0)) >>> 0, 7);
    const random = () => (seed = (seed * 1664525 + 1013904223) >>> 0) / 2 ** 32;
    const count = 11;
    const points = Array.from({ length: count }, (_, i) => {
        const angle = i / count * Math.PI * 2;
        const radius = size * (0.82 + random() * 0.36);
        return [x + Math.cos(angle) * radius * 1.2, y + Math.sin(angle) * radius * 0.85];
    });
    const middle = (a, b) => `${(a[0] + b[0]) / 2} ${(a[1] + b[1]) / 2}`;
    return `M${middle(points.at(-1), points[0])}` + points.map((it, i) => `Q${it[0]} ${it[1]} ${middle(it, points[(i + 1) % count])}`).join("") + "Z";
}

const portIdsOf = voyage => voyage.legs?.length ? voyage.legs.map(it => it.port) : voyage.ports ?? [];

function drawIslands(focus) {
    const ports = fleetNow.ports;
    const isFaded = port => focus && !portIdsOf(focus).includes(port.id);
    const layer = name => ports.map(port => svg("path", { class: name + (isFaded(port) ? " faded" : ""), d: coast(port) }));
    islandLayer.replaceChildren(...layer("shoal-outer"), ...layer("shoal-inner"), ...layer("island"));
    labelLayer.replaceChildren(...ports.map(port => {
        const left = (focus ? [focus] : voyages).flatMap(it => it.legs ?? []).filter(it => it.port === port.id)
            .flatMap(it => it.items).filter(it => !isSettled(it)).length;
        return svg("g", { class: isFaded(port) ? "faded" : "" },
            svg("text", { class: "port-name", x: port.x, y: port.y + (left ? -1 : 7) }, port.name),
            ...(left ? [svg("text", { class: "port-count", x: port.x, y: port.y + 19 }, `${left} left`)] : []));
    }));
}

/** The stops of a voyage, each in the shallows on the side that faces its neighbors, with successive legs at one port joined. */
function stopsOf(voyage, lane) {
    const stops = [];
    portIdsOf(voyage).forEach((id, leg) => {
        const port = fleetNow.ports.find(it => it.id === id);
        if (!port) return;
        if (stops.at(-1)?.port === port) stops.at(-1).legs.push(leg);
        else stops.push({ port, legs: [leg] });
    });
    stops.forEach((stop, i) => {
        const { x, y, size } = stop.port;
        const near = [stops[i - 1], stops[i + 1]].filter(Boolean).map(it => it.port);
        const toward = near.map(it => Math.atan2(it.y - y, it.x - x));
        const dx = toward.reduce((sum, it) => sum + Math.cos(it), 0);
        const dy = toward.reduce((sum, it) => sum + Math.sin(it), 0);
        const angle = (near.length ? Math.atan2(dy, dx) : Math.PI / 2) + lane * 0.4;
        stop.x = x + Math.cos(angle) * (size * 1.2 + 24);
        stop.y = y + Math.sin(angle) * (size * 0.9 + 24);
    });
    return stops;
}

/** A course between two stops, bowed as little as clears the islands. */
function course(from, to) {
    const length = Math.hypot(to.x - from.x, to.y - from.y) || 1;
    const normal = [-(to.y - from.y) / length, (to.x - from.x) / length];
    const bowed = bow => [(from.x + to.x) / 2 + normal[0] * bow, (from.y + to.y) / 2 + normal[1] * bow];
    const overland = control => {
        let count = 0;
        for (let t = 0.04; t < 1; t += 0.04) {
            const at = axis => (1 - t) ** 2 * from[axis] + 2 * t * (1 - t) * control[axis === "x" ? 0 : 1] + t * t * to[axis];
            if (fleetNow.ports.some(it => Math.hypot((at("x") - it.x) / (it.size * 1.2 + 12), (at("y") - it.y) / (it.size * 0.85 + 12)) < 1)) count++;
        }
        return count;
    };
    const controls = [30, -30, 80, -80, 140, -140, 210, -210, 290, -290].map(bowed);
    const control = controls.reduce((best, it) => overland(it) < overland(best) ? it : best);
    return `M${from.x} ${from.y}Q${control[0]} ${control[1]} ${to.x} ${to.y}`;
}

function drawRoutes(focus) {
    let shipAt = null;
    const groups = voyages.map((voyage, lane) => {
        const stops = stopsOf(voyage, lane);
        const at = legNow(voyage);
        const isSailed = stop => voyage.status === "complete" || (voyage.status === "underway" && stop.legs[0] <= at);
        if (voyage.status === "underway") shipAt = stops.find(it => it.legs.includes(at));
        const group = svg("a", { href: `#${voyage.id}`, "aria-label": voyage.name, class: `route ${voyage.status}${focus && focus !== voyage ? " faded" : ""}` }, svg("title", {}, voyage.name));
        stops.slice(1).forEach((stop, i) => {
            const d = course(stops[i], stop);
            group.append(svg("path", { class: "reach", d }), svg("path", { class: isSailed(stop) ? "sailed" : "ahead", d }));
        });
        stops.forEach(stop => {
            const settled = voyage.status === "complete" || (voyage.legs?.length && stop.legs.every(it => isLegSettled(voyage.legs[it])));
            group.append(svg("circle", { class: settled ? "settled" : "", cx: stop.x, cy: stop.y, r: 7 }));
        });
        return [voyage, group];
    });
    // the voyage underway is drawn over the rest
    groups.sort(([a], [b]) => (a.status === "underway") - (b.status === "underway"));
    routeLayer.replaceChildren(...groups.map(([, group]) => group));
    ship.style.display = shipAt ? "" : "none";
    ship.classList.toggle("faded", Boolean(focus && focus.status !== "underway"));
    if (!shipAt) return;
    // her first berth is taken at once, and only a later move is sailed
    const isFirst = !ship.style.transform;
    if (isFirst) ship.style.transition = "none";
    ship.style.transform = `translate(${shipAt.x}px, ${shipAt.y - 16}px)`;
    if (isFirst) {
        ship.getBoundingClientRect();
        ship.style.transition = "";
    }
}

// --- the voyage log

const logTime = new Intl.DateTimeFormat("en-US", { month: "short", day: "numeric", hour: "2-digit", minute: "2-digit", hourCycle: "h23" });

/** The log, newest line last and in view: that of the moon voyage selected or underway, or else that of the voyages. */
function drawConsole() {
    const moon = selectedMoon() ?? moonUnderway();
    document.getElementById("console-title").textContent = moon ? "Moon log" : "Voyage log";
    const lines = moon?.entries ?? entries.map(({ bounties, ...it }) => ({ ...it, text: bounties.join(", ") }));
    consoleLines.replaceChildren(...lines.map(({ at, kind, text }) => el("li", {},
        el("time", { datetime: at }, logTime.format(new Date(at))),
        el("span", { class: kind }, kind),
        el("span", {}, text))));
    consoleLines.scrollTop = consoleLines.scrollHeight;
}

// --- the logbook

const MARKS = {
    open: "",
    partial: `<path class="fill" d="M1 7a6 6 0 0 0 12 0z"/>`,
    underway: `<circle class="fill" cx="7" cy="7" r="3"/>`,
    done: `<path d="M4 7l2.2 2.4L10 5"/>`,
    dropped: `<path d="M4 7h6"/>`,
};

function markOf(status) {
    const mark = svg("svg", { viewBox: "0 0 14 14", role: "img", "aria-label": status });
    mark.innerHTML = `<circle cx="7" cy="7" r="6"/>${MARKS[status] ?? ""}`;
    return mark;
}

function progressOf(voyage) {
    const items = itemsOf(voyage);
    if (!items.length) return null;
    return el("div", {},
        el("div", { class: "scale", "aria-hidden": "true" }, ...items.map(it => el("span", { class: it.status, title: it.name }))),
        el("p", {}, `${items.filter(isSettled).length} of ${items.length} settled`));
}

/** The porthole: the side quest when there is one, or else the item underway in [voyage]. */
function portholeOf(voyage) {
    const item = (voyage.status === "underway" && sideQuest) || itemsOf(voyage).find(it => it.status === "underway");
    if (!item) return null;
    const links = (item.links ?? []).map(it => el("a", { href: fleetNow.site + it.path, target: "_blank" }, it.name));
    return el("div", { class: "porthole" },
        el("p", {}, item === sideQuest ? "Side quest: " : "Working on ", el("strong", {}, item.name)),
        el("p", {}, item.gist),
        links.length ? el("p", { class: "links" }, "See it on the site: ", ...links) : null,
        item.steps?.length ? el("ol", { class: "steps" }, ...item.steps.map(it => el("li", {}, it))) : null);
}

function groupOf(title, entries) {
    if (!entries.length) return null;
    return el("section", { class: "group" }, el("h2", {}, title), el("ul", {}, ...entries.map(({ href, name, gist }) =>
        el("li", {}, el("a", { href }, name), el("p", { class: "gist" }, gist)))));
}

function landingPage() {
    const current = voyages.find(it => it.status === "underway");
    const entriesOf = status => voyages.filter(it => it.status === status).map(it => ({ href: `#${it.id}`, name: it.name, gist: it.gist }));
    const head = current
        ? [el("h1", {}, el("a", { href: `#${current.id}` }, current.name)), el("p", { class: "gist" }, current.gist), progressOf(current), portholeOf(current)]
        : [el("h1", {}, "In port"), el("p", { class: "gist" }, "No voyage is underway. Pick the next from those planned.")];
    const pastMoons = moons.filter(it => it.ended && !hasUnsorted(it)).reverse().map(it => ({ href: `#${it.id}`, name: moonName(it), gist: it.focus }));
    const labs = (fleetNow.labs ?? []).map(it => ({ href: `../../${it.path}`, name: it.name, gist: it.gist }));
    return [...moonCards(), ...head, groupOf("Planned voyages", entriesOf("planned")), groupOf("Past voyages", entriesOf("complete").reverse()), groupOf("Moon voyages", pastMoons), groupOf("Labs", labs)].filter(Boolean);
}

function itemRow(item) {
    const name = item.doc ? el("a", { href: `../../${item.doc}` }, item.name) : item.name;
    return el("li", { class: `item ${item.status}` }, markOf(item.status), el("div", {},
        el("strong", {}, name),
        el("p", {}, item.gist),
        item.note ? el("p", { class: "note" }, item.note) : null));
}

function voyagePage(voyage) {
    const legs = (voyage.legs ?? []).map(leg => {
        const left = leg.items.filter(it => !isSettled(it)).length;
        return el("section", { class: `leg${isLegSettled(leg) ? " settled" : ""}` },
            el("div", { class: "leg-head" }, el("h2", {}, leg.name), el("span", {}, left ? plural(left, "item") + " left" : leg.items.length ? "Settled" : "")),
            el("ul", {}, ...leg.items.map(itemRow)));
    });
    return [
        el("a", { class: "back", href: "#" }, "All voyages"),
        el("h1", {}, voyage.name),
        el("p", { class: "gist" }, voyage.gist),
        voyage.doc ? el("p", {}, el("a", { href: `../../${voyage.doc}` }, "Read its bounty")) : null,
        progressOf(voyage),
        portholeOf(voyage),
        legs.length ? el("div", { class: "course" }, ...legs) : el("p", { class: "porthole" }, "Not charted yet. Its legs are drawn when we plan it."),
    ].filter(Boolean);
}

// --- the moon voyages

const moonDay = new Intl.DateTimeFormat("en-US", { month: "long", day: "numeric" });
const moonName = moon => `Moon voyage, ${moonDay.format(new Date(moon.started))}`;
const isServed = location.protocol !== "file:";

/** Whether the navigator has a bounty to sort or a question to answer. */
const hasUnsorted = moon => moon.bounties.some(it => !repliesTo[moon.id].verdicts[it.name]) || moon.questions.some(it => !repliesTo[moon.id].answers[it.id]);

// what is typed but not sent, kept through a redraw
const drafts = new Map();

/** Runs [redraw], then puts the cursor back in the field it was in. */
function keepingFocus(redraw) {
    const { id, selectionStart, selectionEnd } = document.activeElement ?? {};
    redraw();
    const field = id && document.getElementById(id);
    if (!field || field === document.activeElement || !logbook.contains(field)) return;
    field.focus({ preventScroll: true });
    if (selectionStart != null) field.setSelectionRange(selectionStart, selectionEnd);
}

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

async function sendReply(moon, kind, about, text) {
    const response = await fetch("/replies", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ moon: moon.id, kind, about, text }),
    }).catch(() => null);
    if (!response?.ok) return false;
    const given = repliesTo[moon.id];
    if (kind === "verdict") given.verdicts[about] = text;
    if (kind === "answer") given.answers[about] = text;
    if (kind === "message") given.messages.push({ at: new Date().toISOString(), text });
    draw();
    return true;
}

function button(label, onPress, attributes = {}) {
    const element = el("button", { type: "button", ...attributes }, label);
    element.addEventListener("click", onPress);
    return element;
}

/** A field that sends what is typed as a reply, keeping it when it could not be sent. */
function replyForm(moon, kind, about, label, action) {
    const id = `reply-${moon.id}-${kind}-${about}`;
    const field = el("textarea", { id, rows: 2, maxlength: 4000, required: "" });
    field.value = drafts.get(id) ?? "";
    field.addEventListener("input", () => drafts.set(id, field.value));
    const problem = el("p", { class: "problem", role: "alert" });
    const form = el("form", { class: "reply" }, el("label", { for: id }, label), field, el("button", {}, action), problem);
    form.addEventListener("submit", async event => {
        event.preventDefault();
        const text = field.value.trim();
        if (!text) return;
        drafts.delete(id);
        if (await sendReply(moon, kind, about, text)) return;
        drafts.set(id, text);
        problem.textContent = "Not sent. Is bonvoya still being served?";
    });
    return form;
}

/** The buttons that keep or toss [bounty], none when the page cannot send a reply. */
function choicesOf(moon, bounty) {
    if (!isServed) return null;
    const verdict = repliesTo[moon.id].verdicts[bounty.name];
    const choice = (value, label) => button(label, () => sendReply(moon, "verdict", bounty.name, verdict === value ? "" : value),
        { id: `${value}-${bounty.name}`, "aria-pressed": String(verdict === value), "aria-label": `${label} ${bounty.name}` });
    return el("div", { class: "choices" }, choice("keep", "Keep"), choice("toss", "Toss"));
}

function bountyRow(moon, bounty) {
    const verdict = repliesTo[moon.id].verdicts[bounty.name];
    return el("li", { class: `catch ${verdict ?? ""}` },
        el("div", {}, el("a", { href: isServed ? `#${moon.id}/doc/${bounty.name}` : `../../${bounty.doc}` }, bounty.name), el("p", { class: "gist" }, bounty.gist)),
        choicesOf(moon, bounty));
}

function questionRow(moon, question) {
    const answer = repliesTo[moon.id].answers[question.id];
    const head = [el("strong", {}, ...inline(question.text)), el("p", { class: "gist" }, ...inline(`Leadline recommends: ${question.recommendation}`))];
    if (answer) return el("li", {}, ...head, el("p", { class: "answer" }, answer),
        isServed ? button("Change answer", () => {
            drafts.set(`reply-${moon.id}-answer-${question.id}`, answer);
            sendReply(moon, "answer", question.id, "");
        }, { class: "quiet" }) : null);
    return el("li", {}, ...head, ...(isServed ? [
        button("Aye, as recommended", () => sendReply(moon, "answer", question.id, "Aye, as recommended.")),
        replyForm(moon, "answer", question.id, "Or answer in yer own words", "Answer"),
    ] : []));
}

const millions = count => (count / 1e6).toFixed(1);

/** The item underway on [moon], as the porthole shows it. */
function moonPorthole(moon) {
    const item = moon.items.find(it => it.status === "underway");
    return item && el("div", { class: "porthole" }, el("p", {}, "Working on ", el("strong", {}, item.name)), el("p", {}, item.gist));
}

/** A moon voyage on the landing page, while it is underway or has something for the navigator to sort. */
function moonCards() {
    return moons.filter(it => !it.ended || hasUnsorted(it)).reverse().map(moon => el("section", { class: "moon-card" },
        moonFace(new Date(moon.started)),
        el("div", {},
            el("h2", {}, el("a", { href: `#${moon.id}` }, moonName(moon))),
            el("p", { class: "gist" }, moon.ended ? moon.summary : moon.focus),
            moonPorthole(moon))));
}

function section(title, list) {
    return list.length ? el("section", { class: "group" }, el("h2", {}, title), el("ul", {}, ...list)) : null;
}

// --- the review desk: a bounty or an item's work, read in the page

// the text of each paper read, by its address
const papers = new Map();
const reading = new Set();

/** The stashes that hold an item's work, or the commit that does on the first voyages. */
function workOf(item) {
    if (item.commit) return [{ label: "Commit", hash: item.commit, repo: item.repo }];
    return (item.stashes ?? []).map(it => ({ label: "Stash", ...it }));
}

/** The paper the address names, or `null` when it names none. */
function moonPaper(moon) {
    const [, kind, name] = address();
    const bounty = kind === "doc" && moon.bounties.find(it => it.name === name);
    const item = kind === "work" && moon.items.find(it => workOf(it).some(work => work.hash === name));
    if (!bounty && !item) return null;
    const url = bounty ? `/${bounty.doc}` : `/work/${name}`;
    const list = bounty ? moon.bounties.map(it => it.name) : moon.items.flatMap(workOf).map(it => it.hash);
    const next = list[list.indexOf(name) + 1];
    const text = papers.get(url);
    if (text === undefined && !reading.has(url)) readPaper(url);
    const body = text === undefined ? [el("p", {}, "Reading…")] : text === null ? [el("p", {}, "It could not be read. It may have been moved or renamed.")]
        : bounty ? markdown(text) : diff(text);
    return [
        el("a", { class: "back", href: `#${moon.id}` }, moonName(moon)),
        bounty ? null : el("h1", {}, item.name),
        bounty ? null : el("p", { class: "gist" }, item.note ?? ""),
        el("article", { class: "paper" }, ...body),
        bounty ? choicesOf(moon, bounty) : null,
        next ? el("p", { class: "next" }, el("a", { href: `#${moon.id}/${kind}/${next}` }, bounty ? "Next bounty" : "Next item")) : null,
    ].filter(Boolean);
}

async function readPaper(url) {
    reading.add(url);
    const response = await fetch(url).catch(() => null);
    papers.set(url, response?.ok ? await response.text() : null);
    reading.delete(url);
    draw();
}

/** The inline marks of markdown: code, bold, and links, whose address is shown as text unless it is a page of the web. */
function inline(text) {
    return text.split(/(`[^`]+`|\*\*.+?\*\*|(?<!\w)\*[^*\s][^*]*\*|\[[^\]]+\]\([^)]+\))/).filter(Boolean).map(part => {
        if (part.startsWith("`") && part.length > 2) return el("code", {}, part.slice(1, -1));
        if (part.startsWith("**") && part.length > 4) return el("strong", {}, ...inline(part.slice(2, -2)));
        if (part.startsWith("*") && part.length > 2) return el("em", {}, ...inline(part.slice(1, -1)));
        const link = part.match(/^\[([^\]]+)\]\(([^)]+)\)$/);
        if (!link) return part;
        return /^https?:/.test(link[2]) ? el("a", { href: link[2], target: "_blank", rel: "noreferrer" }, link[1]) : link[1];
    });
}

/** The blocks of a bounty document: headings, lists, tables, fenced code and paragraphs. */
function markdown(text) {
    const blocks = [];
    const lines = text.split("\n");
    const itemOf = line => line.match(/^(\s*)([*-]|\d+\.)\s+(.*)$/);
    const cellsOf = line => line.trim().replace(/^\||\|$/g, "").split(/(?<!\\)\|/).map(it => it.trim().replaceAll("\\|", "|"));
    while (lines.length) {
        const line = lines.shift();
        if (!line.trim()) continue;
        const heading = line.match(/^(#{1,6}) (.*)$/);
        if (line.startsWith("```")) {
            const code = [];
            while (lines.length && !lines[0].startsWith("```")) code.push(lines.shift());
            lines.shift();
            blocks.push(el("pre", { tabindex: 0 }, el("code", {}, code.join("\n"))));
        } else if (heading) blocks.push(el(`h${Math.min(heading[1].length, 3)}`, {}, ...inline(heading[2])));
        else if (line.startsWith("|")) {
            const rows = [line];
            while (lines[0]?.startsWith("|")) rows.push(lines.shift());
            const [head, , ...body] = rows.map(cellsOf);
            blocks.push(el("div", { class: "wide", tabindex: 0 }, el("table", {},
                el("thead", {}, el("tr", {}, ...head.map(it => el("th", {}, ...inline(it))))),
                el("tbody", {}, ...body.map(row => el("tr", {}, ...row.map(it => el("td", {}, ...inline(it)))))))));
        } else if (itemOf(line)) {
            const items = [itemOf(line)];
            // an item runs on through the lines indented beneath it
            while (lines.length && (itemOf(lines[0]) || /^\s+\S/.test(lines[0]))) {
                const item = itemOf(lines[0]);
                if (item) items.push(item);
                else items.at(-1)[3] += ` ${lines[0].trim()}`;
                lines.shift();
            }
            blocks.push(el(/\d/.test(items[0][2]) ? "ol" : "ul", {}, ...items.map(it => el("li", it[1] ? { class: "nested" } : {}, ...inline(it[3])))));
        } else {
            const words = [line];
            while (lines.length && lines[0].trim() && !/^(#|\||```)/.test(lines[0]) && !itemOf(lines[0])) words.push(lines.shift());
            blocks.push(el("p", {}, ...inline(words.join(" "))));
        }
    }
    return blocks;
}

/** A stash or commit as git shows it: its message, then each file folded under its name, open when it is short. */
function diff(text) {
    const [head, ...files] = text.split(/^(?=diff --git )/m);
    const [message, ...stat] = head.trim().split(/\n(?= \S+ +\| )/);
    return [
        el("p", { class: "message" }, message.replace(/\n---\s*$/, "").trim()),
        el("pre", { tabindex: 0 }, el("code", {}, stat.join("\n"))),
        ...files.map(file => {
            const lines = file.trimEnd().split("\n");
            const name = lines[0].replace(/^.* b\//, "");
            const shown = lines.slice(Math.max(lines.findIndex(it => it.startsWith("@@")), 1));
            const count = mark => shown.filter(it => it.startsWith(mark)).length;
            return el("details", shown.length <= 120 ? { open: "" } : {},
                el("summary", {}, el("code", {}, name), ` +${count("+")} −${count("-")}`),
                el("pre", { tabindex: 0 }, ...shown.map(line => el("span", { class: { "+": "added", "-": "removed", "@": "hunk" }[line[0]] ?? "" }, `${line}\n`))));
        }),
    ];
}

function moonPage(moon) {
    const { used, limit } = moon.tokens;
    const items = moon.items.map(item => el("li", { class: `item ${item.status}` }, markOf(item.status), el("div", {},
        el("strong", {}, item.name),
        item.gist ? el("p", {}, item.gist) : null,
        item.note ? el("p", { class: "note" }, item.note) : null,
        ...workOf(item).map(({ label, hash, repo }) => el("p", { class: "note" }, `${label} `,
            isServed ? el("a", { href: `#${moon.id}/work/${hash}` }, el("code", {}, hash)) : el("code", {}, hash), repo !== "." ? ` in ${repo}` : "")))));
    const messages = repliesTo[moon.id].messages.map(it => el("li", {}, it.text));
    return [
        el("a", { class: "back", href: "#" }, "All voyages"),
        el("div", { class: "moon-head" }, moonFace(new Date(moon.started)), el("h1", {}, moonName(moon))),
        el("p", { class: "gist" }, moon.focus),
        el("p", { class: "tokens" },
            el("meter", { value: used, max: limit, "aria-label": "Tokens used" }),
            `${millions(used)}M of ${millions(limit)}M tokens`),
        moon.summary ? el("div", { class: "porthole" }, el("p", {}, moon.summary),
            moon.first ? el("p", { class: "first" }, el("strong", {}, "Look first at "), moon.first) : null) : moonPorthole(moon),
        section("Questions", moon.questions.map(it => questionRow(moon, it))),
        section("Work", items),
        section("Bounties", moon.bounties.map(it => bountyRow(moon, it))),
        section("Yer words to Leadline", messages),
        isServed ? replyForm(moon, "message", "", "Leave a word for Leadline", "Leave it")
            : el("p", { class: "gist" }, "Run bonvoya.py serve to sort the bounties and answer from this page."),
    ].filter(Boolean);
}

window.addEventListener("hashchange", () => {
    if (!fleetNow) return;
    // a paper is read afresh each time it is opened
    papers.clear();
    draw();
    drawConsole();
    scrollTo(0, 0);
});

refresh();
