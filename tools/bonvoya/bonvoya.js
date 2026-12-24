// Draws the voyages of logs/bonvoya, and draws them again when a file there changes. The data comes by script tag
// rather than fetch, so the page also works opened from disk.
const DATA = "../../logs/bonvoya/";
const REFRESH_MS = 3000;
const LATELY_DAYS = 14;
const SVG = "http://www.w3.org/2000/svg";

const page = document.getElementById("page");
const flagButton = document.getElementById("flag-selection");
const chart = svg("svg", { id: "chart", viewBox: "0 0 1000 900", role: "img", "aria-label": "Chart of voyages" });
const glowLayer = svg("g");
const islandLayer = svg("g");
const routeLayer = svg("g");
const labelLayer = svg("g");
const ship = svg("g", { class: "ship" }, svg("path", { d: "M-2-34V-8H-18ZM3-28L18-8H3ZM-22-4H22L14 8H-14Z" }));
chart.append(glowLayer, islandLayer, routeLayer, labelLayer, ship);
// the log is one list, which scrolls itself
const consoleLines = el("ol", { id: "console", class: "console", role: "log", tabindex: 0 });
const consoleBox = consoleLines;
consoleBox.hidden = localStorage.getItem("bonvoya.logHidden") === "true";

let received = {};
let fleetNow = null;
let voyages = [];
let entries = [];
let moons = [];
let repliesTo = {};
let deck = null;
let sentEvents = [];
let heardCount = 0;
let configNow = { voice: false };
let spokenNow = [];
// what was on deck at the last draw, so a new porthole is read from its top
let deckKey = null;
let drawn = "";

// the calls the data files make
window.fleet = value => { received.fleet = value; };
window.log = value => { received.log = value; };
window.onDeck = value => { received.focus = value; };
window.events = value => { received.events = value; };
window.heard = value => { received.heard = value; };
window.config = value => { received.config = value; };
window.spoken = value => { received.spoken = value; };
window.porthole = () => {};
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
    for (const [name, value] of Object.entries(attributes)) if (value != null && value !== false) element.setAttribute(name, value);
    element.append(...children.flat().filter(it => it != null));
    return element;
}

const load = name => new Promise(resolve => {
    const script = el("script", { src: `${DATA}${name}.js?${Date.now()}` });
    script.onload = script.onerror = () => { script.remove(); resolve(); };
    document.head.append(script);
});

async function refresh() {
    received = {};
    await Promise.all(["fleet", "log", "focus", "events", "heard", "config", "spoken"].map(load));
    if (received.fleet) {
        const moonIds = received.fleet.moons ?? [];
        await Promise.all([...received.fleet.voyages, ...moonIds, ...moonIds.map(it => `replies-${it}`)].map(load));
        const state = JSON.stringify(Object.entries(received).sort(([a], [b]) => a < b ? -1 : 1));
        if (state !== drawn) {
            drawn = state;
            fleetNow = received.fleet;
            voyages = fleetNow.voyages.map(it => received[it]).filter(Boolean);
            entries = received.log ?? [];
            deck = received.focus ?? null;
            sentEvents = received.events?.events ?? [];
            heardCount = received.heard?.count ?? 0;
            configNow = received.config ?? { voice: false };
            spokenNow = received.spoken?.lines ?? [];
            playSpoken(spokenNow);
            moons = moonIds.map(it => received[it]).filter(Boolean);
            repliesTo = Object.fromEntries(moonIds.map(it => [it, received[`replies-${it}`] ?? { verdicts: {}, answers: {}, messages: [] }]));
            draw();
        }
    } else if (!fleetNow) {
        page.replaceChildren(el("main", { class: "harbor" }, el("h1", {}, "No charts yet"), el("p", { class: "gist" }, "The voyages are read from logs/bonvoya/fleet.js.")));
    }
    setTimeout(refresh, REFRESH_MS);
}

const isSettled = item => item.status === "done" || item.status === "dropped";
const itemsOf = voyage => (voyage.legs ?? []).flatMap(leg => leg.items);
const isLegSettled = leg => leg.items.length > 0 && leg.items.every(isSettled);
// the address of a page is its voyage, then what in it is shown: #moon-2026-12-19/doc/moon-foo, #maiden-voyage/at/item-4
const address = () => location.hash.slice(1).split("/");
const selectedMoon = () => moons.find(it => it.id === address()[0]);
const moonUnderway = () => moons.find(it => !it.ended);
const selected = () => voyages.find(it => it.id === address()[0]);
const plural = (count, noun) => `${count} ${noun}${count === 1 ? "" : "s"}`;
const isServed = location.protocol !== "file:";

/** The leg a voyage is on: the one with an item underway, or else the first with work left. */
function legNow(voyage) {
    const legs = voyage.legs ?? [];
    const underway = legs.findIndex(leg => leg.items.some(it => it.status === "underway"));
    if (underway >= 0) return underway;
    const unsettled = legs.findIndex(leg => !isLegSettled(leg));
    return unsettled >= 0 ? unsettled : Math.max(legs.length - 1, 0);
}

function draw() {
    const voyage = selected();
    const moon = selectedMoon();
    document.title = voyage ? `${voyage.name}, bonvoya` : moon ? `${moonName(moon)}, bonvoya` : "bonvoya";
    document.documentElement.classList.toggle("night", Boolean(moon ?? (!voyage && moonUnderway())));
    chart.classList.toggle("mini", Boolean(voyage));
    drawIslands(voyage);
    drawRoutes(voyage);
    drawConsole(voyage, moon);
    const isAtBottom = innerHeight + scrollY >= document.documentElement.scrollHeight - 8;
    // the sidebar of a moon voyage opens at its foot, on the last word, and stays there while it is read there
    const sidebar = document.querySelector(".sidebar-scroll");
    const isSidebarAtFoot = !sidebar || sidebar.scrollTop + sidebar.clientHeight >= sidebar.scrollHeight - 8;
    keepingFocus(() => page.replaceChildren(voyage ? voyageDeck(voyage) : moon ? moonDeck(moon) : harbor()));
    voiceSwitch.setAttribute("aria-checked", String(Boolean(configNow.voice)));
    const top = deck?.stack.at(-1);
    const key = top ? `${top.id}:${top.versions?.length ?? ""}` : "";
    // a new porthole, or a new version of a roll, is read from its top
    if (voyage && key !== deckKey) scrollTo(0, 0);
    // read at the bottom, the porthole follows what is added there
    else if (voyage && isAtBottom) scrollTo({ top: document.documentElement.scrollHeight, behavior: "smooth" });
    deckKey = key;
    const newSidebar = moon && document.querySelector(".sidebar-scroll");
    if (newSidebar && isSidebarAtFoot) newSidebar.scrollTop = newSidebar.scrollHeight;
    placeFlagButton();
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

/** The items settled at [port] in the last [LATELY_DAYS] days, on any voyage. */
function settledLately(port) {
    const since = new Date(Date.now() - LATELY_DAYS * 86400000).toISOString().slice(0, 10);
    return voyages.flatMap(it => it.legs ?? []).filter(it => it.port === port.id)
        .flatMap(it => it.items).filter(it => isSettled(it) && (it.on ?? "") >= since).length;
}

function drawIslands(focus) {
    const ports = fleetNow.ports;
    const isFaded = port => focus && !portIdsOf(focus).includes(port.id);
    const layer = name => ports.map(port => svg("path", { class: name + (isFaded(port) ? " faded" : ""), d: coast(port) }));
    // on the overview, a port glows with the work done there of late
    glowLayer.replaceChildren(...(focus ? [] : ports.map(port => {
        const lately = Math.min(settledLately(port), 8);
        return lately ? svg("ellipse", { class: "glow", cx: port.x, cy: port.y, rx: port.size * (1.55 + lately * 0.05), ry: port.size * (1.25 + lately * 0.05), "fill-opacity": 0.06 + lately * 0.025 }) : null;
    }).filter(Boolean)));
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

// --- the log: where we have been

const logTime = new Intl.DateTimeFormat("en-US", { month: "short", day: "numeric", hour: "2-digit", minute: "2-digit", hourCycle: "h23" });

/** The log, newest line last and in view: that of the moon voyage, of the voyage, or on the overview, of all voyages. */
function drawConsole(voyage, moon) {
    const night = moon ?? (!voyage && moonUnderway());
    consoleLines.setAttribute("aria-label", night ? "Moon log" : "Voyage log");
    const fleetLines = entries.filter(it => !voyage || it.voyage === voyage.id).map(({ bounties, text, ...it }) => ({ ...it, text: text ?? bounties.join(", ") }));
    const lines = night ? night.entries : fleetLines;
    consoleLines.replaceChildren(...lines.map(({ at, kind, text }) => el("li", {},
        el("time", { datetime: at }, logTime.format(new Date(at))),
        el("span", { class: `kind-${kind.replace(/\W+/g, "-")}` }, kind),
        el("span", {}, text))));
    if (!lines.length) consoleLines.append(el("li", { class: "empty" }, "Nothing logged yet."));
    requestAnimationFrame(() => { consoleLines.scrollTop = consoleLines.scrollHeight; });
}

// --- marks and small pieces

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
    return el("div", { class: "progress" },
        el("div", { class: "scale", "aria-hidden": "true" }, ...items.map(it => el("span", { class: it.status, title: it.name }))),
        el("p", {}, `${items.filter(isSettled).length} of ${items.length} settled`));
}

function groupOf(title, list) {
    if (!list.length) return null;
    return el("section", { class: "group" }, el("h2", {}, title), el("ul", {}, ...list.map(({ href, name, gist, meta }) =>
        el("li", {}, el("div", { class: "group-head" }, el("a", { href }, name), meta ? el("span", {}, meta) : null), gist ? el("p", { class: "gist" }, gist) : null))));
}

function section(title, list) {
    return list.length ? el("section", { class: "group" }, el("h2", {}, title), el("ul", {}, ...list)) : null;
}

function button(label, onPress, attributes = {}) {
    const element = el("button", { type: "button", ...attributes }, label);
    element.addEventListener("click", onPress);
    return element;
}

function itemRow(item) {
    const name = item.doc ? el("a", { href: `../../${item.doc}` }, item.name) : item.name;
    return el("li", { class: `item ${item.status}` }, markOf(item.status), el("div", {},
        el("strong", {}, name),
        el("p", {}, ...inline(item.gist)),
        item.note ? el("p", { class: "note" }, item.note) : null));
}

function legsOf(voyage) {
    return (voyage.legs ?? []).map(leg => {
        const left = leg.items.filter(it => !isSettled(it)).length;
        return el("section", { class: `leg${isLegSettled(leg) ? " settled" : ""}` },
            el("div", { class: "leg-head" }, el("h3", {}, leg.name), el("span", {}, left ? `${left} left` : leg.items.length ? "Settled" : "")),
            el("ul", {}, ...leg.items.map(itemRow)));
    });
}

const shortDay = new Intl.DateTimeFormat("en-US", { month: "short", day: "numeric" });
const dayOf = date => shortDay.format(new Date(`${date}T12:00`));

// --- the overview: where we stand, and what came before

function harbor() {
    const current = voyages.find(it => it.status === "underway");
    const entriesOf = status => voyages.filter(it => it.status === status).map(it => {
        const items = itemsOf(it);
        const when = it.ended ? dayOf(it.ended) : it.started ? `since ${dayOf(it.started)}` : null;
        const count = items.length ? `${items.filter(isSettled).length}/${items.length}` : null;
        return { href: `#${it.id}`, name: it.name, gist: it.gist, meta: [when, count].filter(Boolean).join(" · ") };
    });
    const pastMoons = moons.filter(it => it.ended && !hasUnsorted(it)).reverse().map(it => ({ href: `#${it.id}`, name: moonName(it), gist: it.focus }));
    const labs = (fleetNow.labs ?? []).map(it => ({ href: `../../${it.path}`, name: it.name, gist: it.gist }));
    return el("div", { class: "harbor" },
        el("header", { class: "harbor-head" }, el("h1", {}, "bonvoya"), el("p", { class: "gist" }, "Where we stand, where we have sailed, and where we are bound.")),
        el("div", { class: "harbor-grid" },
            el("div", { class: "harbor-chart" },
                el("div", { class: "chart-frame" }, chart),
                el("p", { class: "legend" }, `A glowing port saw work in the last ${LATELY_DAYS} days.`),
                consoleBox),
            el("div", { class: "harbor-side" },
                currentCard(current),
                ...moonCards(),
                groupOf("Past voyages", entriesOf("complete").reverse()),
                groupOf("Planned voyages", entriesOf("planned")),
                groupOf("Moon voyages", pastMoons),
                groupOf("Labs", labs))));
}

/** The voyage underway, with what is on deck. */
function currentCard(current) {
    if (!current) return el("section", { class: "current-card" }, el("p", { class: "kicker" }, "In port"), el("p", { class: "gist" }, "No voyage is underway. Pick the next from those planned."));
    const top = deck?.voyage === current.id ? deck.stack.at(-1) : null;
    return el("section", { class: "current-card" },
        el("p", { class: "kicker" }, "Underway"),
        el("h2", {}, el("a", { href: `#${current.id}` }, current.name)),
        el("p", { class: "gist" }, current.gist),
        progressOf(current),
        top ? el("p", { class: "on-deck" }, "On deck: ", el("span", { class: "kind" }, KIND_LABELS[top.kind]), " ", el("strong", {}, ...inline(top.name))) : null,
        top ? statusLine() : null,
        el("p", {}, el("a", { class: "join", href: `#${current.id}` }, "Join the voyage")));
}

// --- a voyage: the porthole and the log beside the chart and the plan

function voyageDeck(voyage) {
    const stack = deck?.voyage === voyage.id ? deck.stack : [];
    const shown = stack.length ? shownLevel(stack) : null;
    // the helm stands in the foot, below the porthole, which scrolls above it
    const parts = (shown ? VIEWS[shown.kind](shown, shown === stack.at(-1), stack) : idleView(voyage)).flat(Infinity).filter(Boolean);
    const helm = parts.find(it => it.classList?.contains("helm")) ?? null;
    const content = parts.filter(it => it !== helm);
    return el("div", { class: "deck" },
        el("main", { class: "bench" },
            crowsNest(voyage, stack, shown),
            titleRow(voyage, stack, shown),
            el("div", { class: "level", "data-kind": shown?.kind ?? "idle" }, ...content, shown ? exchangeOf(shown) : null),
            el("div", { class: "foot" }, helm, consoleBox, lampOf())),
        el("aside", { class: "sidebar", "aria-label": "Where we are going" }, el("div", { class: "sidebar-scroll" },
            el("div", { class: "minimap" }, chart),
            el("div", { class: "plan" },
                el("p", { class: "gist" }, voyage.gist, voyage.doc ? [" ", el("a", { href: `../../${voyage.doc}` }, "Read its bounty")] : null),
                progressOf(voyage),
                ...legsOf(voyage),
                voyage.legs?.length ? null : el("p", { class: "gist" }, "Not charted yet. Its legs are drawn when we plan it.")))));
}

/** The bounties still open on the voyage underway, for the navigator to choose the next from at a parlay. */
function bountiesOf(level, canChoose) {
    const voyage = voyages.find(it => it.id === deck?.voyage);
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

/** The exchange over [level]: what the navigator sent about it and Leadline's replies, oldest first. */
function exchangeOf(level) {
    const sent = sentEvents.filter(it => it.about === level.id && ["answer", "voice", "greenlight"].includes(it.kind) && (it.text || it.kind === "greenlight"))
        .map(it => ({ at: it.at, from: "navigator", text: it.kind === "greenlight" ? ["Greenlit", it.text].filter(Boolean).join(": ") : it.text }));
    const replies = spokenNow.filter(it => it.about === level.id).map(it => ({ at: it.at, from: "leadline", text: it.text }));
    const lines = [...sent, ...replies].sort((a, b) => a.at < b.at ? -1 : 1);
    if (!lines.length) return null;
    return el("ol", { class: "exchange", "aria-label": "Our exchange" },
        ...lines.map(it => el("li", { class: `from-${it.from}` }, el("div", {}, ...inline(it.text)))));
}

const KIND_LABELS = { parlay: "Parlay", bounty: "Bounty", item: "Sweep item", choice: "Question", wording: "Wording", review: "Review" };

/** The [demo] links of [demos], each to its page of the site. */
function demosOf(demos) {
    if (!demos?.length) return null;
    return el("p", { class: "links" }, ...demos.map(it => el("a", { href: fleetNow.site + it.path, target: "_blank" }, it.name, " ", el("span", { class: "demo" }, "[demo]"))));
}

/** The wake: the item swept last on [bounty], with what it did, its demos, its commit, and a way to revisit it. */
function wakeOf(bounty, isLive) {
    const wake = bounty?.wake;
    if (!wake) return null;
    const asked = eventsAbout(bounty, "revisit").length > 0;
    const revisit = isLive && isServed && !deck.stack.some(it => it.kind === "review")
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

/** The diff of the working trees since the last commit, read from bonvoya, folded. */
function workingDiffOf() {
    if (!isServed) return null;
    // read afresh each time the agent acts on the focus
    const url = `/diff?${deck?.at ?? ""}`;
    const text = papers.get(url);
    if (text === undefined && !reading.has(url)) readPaper(url);
    const body = text === undefined ? [el("p", {}, "Reading…")] : !text?.trim() ? [el("p", { class: "gist" }, "Nothing since the last commit.")] : diff(text);
    return el("details", { class: "doc" }, el("summary", {}, "The diff since the last commit"), el("article", { class: "paper" }, ...body));
}

/** The level of the focus the address names, or else the deepest. */
function shownLevel(stack) {
    const [, at, id] = address();
    return (at === "at" && stack.find(it => it.id === id)) || stack.at(-1);
}

/** The crow's nest, held in view: the crumbs from home to the level above the one shown. */
function crowsNest(voyage, stack, shown) {
    const top = stack.at(-1);
    const above = shown ? stack.slice(0, stack.indexOf(shown)) : [];
    const crumbs = [
        el("a", { href: "#" }, "Home"),
        shown ? el("a", { href: `#${voyage.id}` }, voyage.name) : null,
        ...above.map(level => el("a", { href: `#${voyage.id}/at/${level.id}` }, ...inline(level.name))),
    ].filter(Boolean);
    return el("header", { class: "crows-nest" },
        el("nav", { "aria-label": "Crumbs" }, el("ol", { class: "crumbs" }, ...crumbs.map(it => el("li", {}, it)))),
        shown && shown !== top ? el("a", { href: `#${voyage.id}` }, "Back to what is on deck") : null);
}

/** The name of what is on deck, its kind, and the progress of its sweep, spread across the row. */
function titleRow(voyage, stack, shown) {
    return el("div", { class: "title-row" },
        el("h1", {}, ...(shown ? inline(shown.name) : [voyage.name])),
        ...(shown ? metaOf(shown, stack) : []));
}

/** What sits beside the name of a level: its kind, and the bar of the sweep or the versions of a roll. */
function metaOf(level, stack) {
    const label = el("span", { class: "kind" }, level.side ? "Side quest" : level.stashes ? "Moon stash" : KIND_LABELS[level.kind]);
    const sweep = stack.find(it => it.kind === "bounty")?.sweep ?? [];
    if (level.kind === "wording") return [label, versionTabs(level)];
    if (!sweep.length || level.side || level.kind === "parlay") return [label];
    return [label, el("div", { class: "sweep-bar", "aria-hidden": "true" }, ...sweep.map(it => el("span", { class: it.status, title: it.name })))];
}

function idleView(voyage) {
    return [el("p", { class: "gist" }, voyage.status === "underway" ? "Nothing on deck yet. We talk it over in the terminal." : "This voyage is not the one underway.")];
}

const LOG_LINES = `<path d="M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01"/>`;
const GEAR = `<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/>`;

// the settings, a popover kept outside the page so a redraw does not close it
const voiceSwitch = el("button", { type: "button", class: "switch", role: "switch", "aria-checked": "false", "aria-labelledby": "voice-label" }, el("span", { class: "knob" }));
const settings = el("div", { id: "settings", popover: "" },
    el("h3", {}, "Settings"),
    el("div", { class: "setting" }, el("span", { id: "voice-label" }, "Speak each new porthole aloud, through Kokoro"), voiceSwitch));
document.body.append(settings);
voiceSwitch.addEventListener("click", async () => {
    const voice = !configNow.voice;
    const response = await fetch("/config", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ voice }) }).catch(() => null);
    if (!response?.ok) return;
    configNow = { ...configNow, voice };
    voiceSwitch.setAttribute("aria-checked", String(voice));
});
// the popover opens above the gear that opened it
settings.addEventListener("beforetoggle", event => {
    const gear = document.querySelector(".gear");
    if (event.newState !== "open" || !gear) return;
    const rect = gear.getBoundingClientRect();
    settings.style.right = `${innerWidth - rect.right}px`;
    settings.style.bottom = `${innerHeight - rect.top + 8}px`;
});

/** The lamp: one line of what the agent is doing or waiting on, with the settings beside it. */
function lampOf() {
    const gear = svg("svg", { viewBox: "0 0 24 24", "aria-hidden": "true" });
    gear.innerHTML = GEAR;
    const lines = svg("svg", { viewBox: "0 0 24 24", "aria-hidden": "true" });
    lines.innerHTML = LOG_LINES;
    const logToggle = el("button", { type: "button", class: "icon", "aria-label": "Log", "aria-pressed": String(!consoleBox.hidden) }, lines);
    logToggle.addEventListener("click", () => {
        consoleBox.hidden = !consoleBox.hidden;
        localStorage.setItem("bonvoya.logHidden", String(consoleBox.hidden));
        logToggle.setAttribute("aria-pressed", String(!consoleBox.hidden));
    });
    const status = deck ? statusLine() : el("p", { class: "status" }, "In port");
    return el("footer", { class: `lamp ${status.classList[1] ?? ""}` }, status,
        el("div", { class: "lamp-tools" }, logToggle,
            isServed ? el("button", { type: "button", class: "icon gear", popovertarget: "settings", "aria-label": "Settings" }, gear) : null));
}

/** Whether the agent has heard what was sent, and what it is doing. */
function statusLine() {
    if (sentEvents.length > heardCount) return el("p", { class: "status sent" }, "Sent. Leadline has not heard it yet.");
    if (deck.state === "working") return el("p", { class: "status working" }, "Leadline is on it", deck.note ? `: ${deck.note}` : ".");
    return el("p", { class: "status waiting" }, "Awaiting yer word");
}

const eventsAbout = (level, kind) => sentEvents.filter(it => it.about === level.id && (!kind || it.kind === kind));

async function sendEvent(body) {
    const response = await fetch("/events", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(body),
    }).catch(() => null);
    if (!response?.ok) return false;
    sentEvents = [...sentEvents, { ...body, at: new Date().toISOString(), seq: sentEvents.length + 1 }];
    draw();
    return true;
}

/** A field that sends what is typed with [send], keeping it when it could not be sent. */
function replyForm(id, label, action, send, beside = null) {
    // a form without a label reads as the helm, whose purpose is plain where it stands
    const field = el("textarea", { id, rows: 2, maxlength: 4000, required: "", "aria-label": label ?? "Yer word", placeholder: label });
    field.value = drafts.get(id) ?? "";
    field.addEventListener("input", () => drafts.set(id, field.value));
    const problem = el("p", { class: "problem", role: "alert" });
    const form = el("form", { class: "reply" }, field, el("div", { class: "form-row" }, el("button", {}, action), beside), problem);
    form.addEventListener("submit", async event => {
        event.preventDefault();
        const text = field.value.trim();
        if (!text) return;
        drafts.delete(id);
        if (await send(text)) return;
        drafts.set(id, text);
        problem.textContent = "Not sent. Is bonvoya still being served?";
    });
    return form;
}


function linksOf(level) {
    const links = (level.links ?? []).map(it => el("a", { href: fleetNow.site + it.path, target: "_blank" }, it.name));
    return links.length ? el("p", { class: "links" }, "See it on the site: ", ...links) : null;
}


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
            level.stashes && isLive ? workingDiffOf() : null,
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
            workingDiffOf(),
            isLive ? itemActions(level, "All good") : null,
        ];
    },
};

const LETTERS = "abcdefghijklmnopqrstuvwxyz";

/** A part of an item in a container of its own, under its heading and a count. */
function part(title, kind, count, ...children) {
    return el("section", { class: `part ${kind}` },
        el("header", {}, el("h3", {}, title), el("span", { class: "count" }, String(count))),
        ...children);
}

/** A part of a moon stash's review sheet, written in markdown. */
function sheetPart(title, text) {
    if (!text) return null;
    return el("section", { class: "part seen" }, el("header", {}, el("h3", {}, title)), el("div", { class: "seen-body" }, ...markdown(text)));
}

/** Asks for the moon stash on deck to be tossed. */
function tossButton(level) {
    return eventsAbout(level, "answer").some(it => it.text === "Toss it.") ? el("span", { class: "lit" }, "Toss asked.")
        : button("Toss", () => sendEvent({ kind: "answer", about: level.id, text: "Toss it." }), { class: "quiet" });
}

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

const STANCE_STORE = "bonvoya-stances";
// where the navigator stands on each question, by level id and number, kept until the greenlight carries it
const stances = new Map(Object.entries(JSON.parse(localStorage.getItem(STANCE_STORE) ?? "{}")));
const keepStances = () => localStorage.setItem(STANCE_STORE, JSON.stringify(Object.fromEntries(stances)));
const stanceOf = (level, i) => stances.get(`${level.id}/${i}`) ?? { isAye: true, text: "" };

/** A switch to agree, on by default, keyed by [key] in the stances. Turned off, a field for where the navigator stands. */
function stanceSwitch(key, label, prompt) {
    const stance = stances.get(key) ?? { isAye: true, text: "" };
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

/** Where the navigator stands on the questions and calls of [level], one line to each, for the greenlight to carry. */
function stancesText(level) {
    const questions = (level.questions ?? []).map((it, i) => {
        const stance = stanceOf(level, i);
        const hasRecommendation = /\*\*Recommendation:\*\*/i.test(it);
        if (hasRecommendation && stance.isAye) return `${i + 1}. Aye, as recommended.`;
        return `${i + 1}. ${stance.text.trim() || (hasRecommendation ? "Not as recommended." : "No answer.")}`;
    });
    const calls = (level.wake?.calls ?? level.calls ?? []).map((_, i) => {
        const stance = stances.get(`${level.id}/c${i}`) ?? { isAye: true, text: "" };
        return `Call ${i + 1}. ${stance.isAye ? "Aye." : stance.text.trim() || "Not as made."}`;
    });
    return [...questions, ...calls].join("\n");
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
            if (isSent && voice.stream) await fetch("/voice/drop", { method: "POST" }).catch(() => null);
            return isSent;
        },
            el("div", { class: "helm-tools" }, micButton, other, go)));
}

// --- voice mode: the microphone goes to the ear through bonvoya, and Leadline's replies play here, so their echo is cancelled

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
    const response = await fetch("/voice/open", { method: "POST" }).catch(() => null);
    voice.mode = response?.ok ? (await response.json()).mode : "offline";
    showMic();
}

async function stopVoice() {
    clearInterval(voice.timer);
    voice.stream.getTracks().forEach(it => it.stop());
    await voice.context.close();
    Object.assign(voice, { stream: null, context: null, timer: null, buffer: [], mode: "off" });
    showMic();
    await fetch("/voice/stop", { method: "POST" }).catch(() => null);
}

async function sendVoice() {
    if (voice.isSending || !voice.buffer.length) return;
    const chunks = voice.buffer.splice(0);
    const audio = new Float32Array(chunks.reduce((sum, it) => sum + it.length, 0));
    chunks.reduce((at, it) => (audio.set(it, at), at + it.length), 0);
    voice.isSending = true;
    const about = encodeURIComponent(deck?.stack.at(-1)?.id ?? "");
    const response = await fetch(`/voice/hear?about=${about}`, { method: "POST", headers: { "Content-Type": "application/octet-stream" }, body: audio.buffer }).catch(() => null);
    voice.isSending = false;
    if (!voice.stream) return;
    const state = response?.ok ? await response.json() : null;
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
        const response = await fetch("/voice/follow", { method: "POST" }).catch(() => null);
        if (voice.stream && response?.ok) { voice.mode = (await response.json()).mode; showMic(); }
    };
    audio.play().catch(audio.onended);
}

/** A document read into the page, folded unless [isOpen]. */
function docOf(doc, isOpen) {
    if (!isServed) return el("p", {}, el("a", { href: `../../${doc}` }, "Read the bounty"));
    const url = `/${doc}`;
    const text = papers.get(url);
    if (text === undefined && !reading.has(url)) readPaper(url);
    const body = text === undefined ? [el("p", {}, "Reading…")] : text === null ? [el("p", {}, "It could not be read.")] : markdown(text);
    return el("details", { class: "doc", open: isOpen ? "" : null }, el("summary", {}, "The bounty document"), el("article", { class: "paper" }, ...body));
}

// --- the roll: a section of documentation, flagged and rerolled until we are proud of it

const ROLL_STORE = "bonvoya-flags";
// the flags not yet sent, by roll id
const unsent = new Map(Object.entries(JSON.parse(localStorage.getItem(ROLL_STORE) ?? "{}")));
// the version shown of each roll, when not the latest
const versionShown = new Map();

const flagsOf = id => unsent.get(id) ?? [];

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
    if (at > 0) markChanges(units, unitsOf(markdown(versions[at - 1])), level.rounds?.[at - 1] ?? []);
    for (const unit of units) {
        if (flags.some(flag => piecesOf(flag.text).some(piece => unit.textContent.includes(piece)))) unit.classList.add("flagged");
    }
    const sentOn = eventsAbout(level, "flags").filter(it => it.version === versions.length).length > 0;
    return [
        level.source ? el("p", { class: "gist source" }, "For ", el("code", {}, level.source)) : null,
        at > 0 ? el("p", { class: "legend" }, el("mark", { class: "rerolled" }, "rerolled from a flag"), " ", el("mark", { class: "carried" }, "carried by a ruling")) : null,
        el("article", { class: "paper roll", "data-roll": canFlag && !settled ? level.id : null }, ...blocks),
        settled ? el("p", { class: "lit" }, "Settled. Leadline carries it to its source.")
            : canFlag ? flagDesk(level, flags, sentOn) : null,
    ];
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
        flags.length ? el("ol", {}, ...rows) : el("p", { class: "gist" }, "Select a passage to flag it for a reroll."),
        el("div", { class: "choices" },
            button("Send for a reroll", async () => {
                const sent = flagsOf(level.id);
                if (await sendEvent({ kind: "flags", about: level.id, flags: sent, version: level.versions.length })) keepFlags(level.id, []);
                draw();
            }, { class: "go", disabled: flags.length ? null : "" }),
            flags.length ? null : button("Proud of it", () => sendEvent({ kind: "settle", about: level.id }))));
}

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

/** Shows the flag button under a selection inside a roll that takes flags. */
function placeFlagButton() {
    const selection = getSelection();
    const range = selection.rangeCount ? selection.getRangeAt(0) : null;
    const container = range && (range.commonAncestorContainer.nodeType === 1 ? range.commonAncestorContainer : range.commonAncestorContainer.parentElement);
    const roll = container?.closest(".roll[data-roll]");
    if (!roll || selection.isCollapsed || !selection.toString().trim()) {
        flagButton.hidden = true;
        return;
    }
    const rect = range.getBoundingClientRect();
    flagButton.dataset.roll = roll.dataset.roll;
    flagButton.style.top = `${Math.min(rect.bottom + 8, innerHeight - 52)}px`;
    flagButton.style.left = `${Math.max(rect.left, 8)}px`;
    flagButton.hidden = false;
}

document.addEventListener("selectionchange", placeFlagButton);
addEventListener("scroll", placeFlagButton, { passive: true });
// pressing the button keeps the selection it flags
flagButton.addEventListener("pointerdown", event => event.preventDefault());
flagButton.addEventListener("click", () => {
    const text = getSelection().toString().trim();
    const id = flagButton.dataset.roll;
    if (!text || !id) return;
    keepFlags(id, [...flagsOf(id), { text, reason: "" }]);
    getSelection().removeAllRanges();
    draw();
    document.getElementById(`reason-${id}-${flagsOf(id).length - 1}`)?.focus({ preventScroll: true });
});

// --- the moon voyages

const moonDay = new Intl.DateTimeFormat("en-US", { month: "long", day: "numeric" });
const moonName = moon => {
    const number = moon.id.match(/-\d{2}-\d{2}-(\d+)$/)?.[1];
    return `Moon voyage, ${moonDay.format(new Date(moon.started))}${number ? `, the ${["", "", "second", "third", "fourth"][number] ?? `${number}th`}` : ""}`;
};

/** Whether the navigator has a bounty to sort or a question to answer. */
const hasUnsorted = moon => moon.bounties.some(it => !repliesTo[moon.id].verdicts[it.name]) || moon.questions.some(it => !repliesTo[moon.id].answers[it.id]);

// what is typed but not sent, kept through a redraw
const drafts = new Map();

/** Runs [redraw], then puts the cursor back in the field it was in. */
function keepingFocus(redraw) {
    const { id, selectionStart, selectionEnd } = document.activeElement ?? {};
    redraw();
    const field = id && document.getElementById(id);
    if (!field || field === document.activeElement || !page.contains(field)) return;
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
    if (kind === "steer") (given.steers ??= {})[about] = text;
    draw();
    return true;
}

const moonReplyForm = (moon, kind, about, label, action) =>
    replyForm(`reply-${moon.id}-${kind}-${about}`, label, action, text => sendReply(moon, kind, about, text));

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
        moonReplyForm(moon, "answer", question.id, "Or answer in yer own words", "Answer"),
    ] : []));
}

const millions = count => (count / 1e6).toFixed(1);

/** The item underway on [moon]. */
/** The item underway, with a way to steer it: skip it, or go deeper. Leadline heeds the steer at its next look. */
function moonGlimpse(moon) {
    const item = moon.items.find(it => it.status === "underway");
    if (!item) return null;
    const steer = repliesTo[moon.id].steers?.[item.name];
    const steering = isServed && !moon.ended
        ? el("div", { class: "choices" },
            ...[["skip", "Skip"], ["deeper", "Go deeper"]].map(([value, label]) =>
                button(label, () => sendReply(moon, "steer", item.name, steer === value ? "" : value), { class: "quiet", "aria-pressed": String(steer === value) })))
        : null;
    return el("div", { class: "glimpse" }, el("p", {}, "Working on ", el("strong", {}, item.name)), el("p", {}, item.gist), steering);
}

/** A moon voyage on the overview, while it is underway or has something for the navigator to sort. */
function moonCards() {
    return moons.filter(it => !it.ended || hasUnsorted(it)).reverse().map(moon => el("section", { class: "moon-card" },
        moonFace(new Date(moon.started)),
        el("div", {},
            el("p", { class: "kicker" }, moon.ended ? "Back in port, with work to sort" : "Sailing by moonlight"),
            el("h2", {}, el("a", { href: `#${moon.id}` }, moonName(moon))),
            el("p", { class: "gist" }, moon.ended ? moon.summary : moon.focus),
            moonGlimpse(moon),
            el("p", {}, el("a", { class: "join", href: `#${moon.id}` }, moon.ended ? "Sort the catch" : "Watch the voyage")))));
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

async function readPaper(url) {
    reading.add(url);
    const response = await fetch(url).catch(() => null);
    papers.set(url, response?.ok ? await response.text() : null);
    reading.delete(url);
    draw();
}

/** The inline marks of markdown: code, bold, and links, whose address is shown as text unless it is a page of the web. */
function inline(text) {
    return String(text ?? "").split(/(`[^`]+`|\*\*.+?\*\*|(?<!\w)\*[^*\s][^*]*\*|!\[[^\]]*\]\([^)]+\)|\[[^\]]+\]\([^)]+\))/).filter(Boolean).map(part => {
        if (part.startsWith("`") && part.length > 2) return codeOf(part.slice(1, -1));
        // a picture kept beside the work, such as a walk's screenshot, from the folders this page serves
        const picture = part.match(/^!\[([^\]]*)\]\(((?:logs|data|tools)\/[^)]+)\)$/);
        if (picture) return el("a", { href: `../../${picture[2]}`, target: "_blank" }, el("img", { class: "shot", src: `../../${picture[2]}`, alt: picture[1], loading: "lazy" }));
        if (part.startsWith("**") && part.length > 4) return el("strong", {}, ...inline(part.slice(2, -2)));
        if (part.startsWith("*") && part.length > 2) return el("em", {}, ...inline(part.slice(1, -1)));
        const link = part.match(/^\[([^\]]+)\]\(([^)]+)\)$/);
        if (!link) return part;
        const href = hrefOf(link[2]);
        if (!href) return inline(link[1]);
        if (link[1] === "demo") return el("a", { class: "demo", href, target: "_blank" }, "[demo]");
        return el("a", { href, target: "_blank", rel: "noreferrer" }, ...inline(link[1]));
    });
}

/**
 * Where a link of markdown goes: a page of the web as it is, a path from the site's root to the site, a file of a
 * repository to its code on GitHub, as `web/src/foo.kt#L12-L20`, and a file of the logs to its copy here.
 */
function hrefOf(target) {
    if (/^https?:/.test(target)) return target;
    if (!fleetNow) return null;
    if (target.startsWith("/")) return fleetNow.site + target;
    const [path, lines] = target.split("#");
    if (/^(logs|data|tools)\//.test(path)) return `../../${target}`;
    const repo = (fleetNow.repos ?? []).find(it => !it.path || path.startsWith(`${it.path}/`));
    if (!repo || path.startsWith(".")) return null;
    return `${repo.url}/blob/${repo.branch ?? "main"}/${repo.path ? path.slice(repo.path.length + 1) : path}${lines ? `#${lines}` : ""}`;
}

/** Code, colored as [language] when highlight.js has loaded, and plain when the page is offline. */
function codeOf(text, language = "kotlin") {
    const code = el("code", {});
    if (window.hljs?.getLanguage(language)) code.innerHTML = hljs.highlight(text, { language, ignoreIllegals: true }).value;
    else code.textContent = text;
    return code;
}

/** The blocks of a markdown document: headings, lists, tables, fenced code and paragraphs. */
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
            blocks.push(el("pre", { tabindex: 0 }, codeOf(code.join("\n"), line.slice(3).trim() || "kotlin")));
        } else if (heading) blocks.push(el(`h${Math.min(heading[1].length + 1, 4)}`, {}, ...inline(heading[2])));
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

const FEED_LABELS = { walk: "Walks", tests: "Tests", lab: "Labs", survey: "Surveys", bonvoya: "Bonvoya", review: "Reviews", quest: "Other quests",
    bounty: "Bounties", question: "Questions", note: "Notes", summary: "Summary" };

/** A quest's card: its kind, its steps laid out in a row, each turn with its screenshot, its report and its stashes. */
function questCard(moon, item, started) {
    const steps = item.steps ?? [];
    const turns = steps.filter(it => it.turn);
    const steer = repliesTo[moon.id].steers?.[item.name];
    const steering = item.status === "underway" && isServed && !moon.ended
        ? el("div", { class: "choices" }, ...[["skip", "Skip"], ["deeper", "Go deeper"]].map(([value, label]) =>
            button(label, () => sendReply(moon, "steer", item.name, steer === value ? "" : value), { class: "quiet", "aria-pressed": String(steer === value) })))
        : null;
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
        steering);
}

/** What waits on the navigator: the questions unanswered and the bounties unsorted, with a link to the oldest. */
function waitingOf(moon) {
    const given = repliesTo[moon.id];
    const questions = moon.questions.filter(it => !given.answers[it.id]);
    const bounties = moon.bounties.filter(it => !given.verdicts[it.name]);
    if (!questions.length && !bounties.length) return null;
    const first = questions[0] ? `question-${questions[0].id}` : `bounty-${bounties[0].name}`;
    const parts = [questions.length ? `${questions.length} question${questions.length > 1 ? "s" : ""}` : null, bounties.length ? `${bounties.length} ${bounties.length > 1 ? "bounties" : "bounty"} to sort` : null].filter(Boolean);
    return el("p", { class: "waiting" }, `Waiting on ye: ${parts.join(", ")}. `, el("a", { href: `#${first}`, onclick: "event.preventDefault(); document.getElementById(this.hash.slice(1))?.scrollIntoView({ behavior: 'smooth', block: 'center' })" }, "The oldest"));
}

/** The navigator's words and Leadline's replies, oldest first. */
function moonExchangeOf(moon) {
    const lines = [...repliesTo[moon.id].messages.map(it => ({ ...it, from: "navigator" })), ...(moon.exchange ?? []).map(it => ({ ...it, from: "leadline" }))]
        .sort((a, b) => a.at < b.at ? -1 : 1);
    return lines.length ? el("ol", { class: "exchange", "aria-label": "Our exchange" },
        ...lines.map(it => el("li", { class: `from-${it.from}` }, el("div", {}, ...inline(it.text))))) : el("p", { class: "gist" }, "No words yet.");
}

window.addEventListener("hashchange", () => {
    if (!fleetNow) return;
    // a paper is read afresh each time it is opened
    papers.clear();
    draw();
    scrollTo(0, 0);
});

refresh();
