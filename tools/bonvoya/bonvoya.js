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
let drawn = "";

// the calls the data files make
window.fleet = value => { received.fleet = value; };
window.log = value => { received.log = value; };
window.porthole = value => { received.porthole = value; };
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
        await Promise.all(received.fleet.voyages.map(load));
        const state = JSON.stringify([received.fleet, received.log, received.porthole, received.fleet.voyages.map(it => received[it])]);
        if (state !== drawn) {
            drawn = state;
            fleetNow = received.fleet;
            voyages = fleetNow.voyages.map(it => received[it]).filter(Boolean);
            entries = received.log ?? [];
            sideQuest = received.porthole ?? null;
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
const selected = () => voyages.find(it => it.id === location.hash.slice(1));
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
    document.title = focus ? `${focus.name}, bonvoya` : "bonvoya";
    drawIslands(focus);
    drawRoutes(focus);
    logbook.replaceChildren(...(focus ? voyagePage(focus) : landingPage()));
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

/** The log, newest line last and in view. */
function drawConsole() {
    consoleLines.replaceChildren(...entries.map(({ at, kind, bounties }) => el("li", {},
        el("time", { datetime: at }, logTime.format(new Date(at))),
        el("span", { class: kind }, kind),
        el("span", {}, bounties.join(", ")))));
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
    const labs = (fleetNow.labs ?? []).map(it => ({ href: `../../${it.path}`, name: it.name, gist: it.gist }));
    return [...head, groupOf("Planned voyages", entriesOf("planned")), groupOf("Past voyages", entriesOf("complete").reverse()), groupOf("Labs", labs)].filter(Boolean);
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

window.addEventListener("hashchange", () => {
    if (!fleetNow) return;
    draw();
    scrollTo(0, 0);
});

refresh();
