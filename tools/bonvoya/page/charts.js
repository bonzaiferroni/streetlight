// The charts of logs/bonvoya, which the server names as they change. They come by script tag rather than fetch, so that a
// page opened from disk can show them too, once. Each is a call that hands over what it holds.

const DATA = "../../logs/bonvoya/";
const SHARED = ["fleet", "log", "focus", "events", "heard", "config", "spoken"];
const NO_REPLIES = { verdicts: {}, answers: {}, steers: {}, messages: [] };

/** What the page draws from: the charts as they were last read. */
const charts = {
    fleet: null,
    voyages: [],
    moons: [],
    // the navigator's replies to each moon voyage, by its id
    replies: {},
    log: [],
    // the levels on deck, what the navigator sent about them, and how many of those the agent has heard
    focus: null,
    events: [],
    heard: 0,
    spoken: [],
    config: {},
};

// what each file last handed over, by its name
const received = {};
// the files to read next, and whether a reading is underway
const waiting = new Set();
let isReading = false;
// the charts as last drawn, as text, so that nothing is drawn again for no change
let drawn = "";

for (const name of ["fleet", "log", "events", "heard", "config", "spoken"]) window[name] = value => { received[name] = value; };
// the window has a focus() of its own
window.onDeck = value => { received.focus = value; };
window.voyage = window.moon = value => { received[value.id] = value; };
window.replies = value => { received[`replies-${value.id}`] = value; };

// the address never changes, since Firefox holds on to each script it loads from a new one. The server's no-store keeps it fresh
const load = name => new Promise(resolve => {
    const script = el("script", { src: `${DATA}${name}.js` });
    script.onload = script.onerror = () => { script.remove(); resolve(); };
    document.head.append(script);
});

/** Follows the charts: the server names all of them at first, and at each new connection, then each one that changes. */
async function follow() {
    if (isServed) {
        new EventSource("/changes").onmessage = ({ data }) => read(JSON.parse(data));
        return;
    }
    await read(SHARED);
    const { voyages = [], moons = [] } = charts.fleet ?? {};
    await read([...voyages, ...moons, ...moons.map(it => `replies-${it}`)]);
}

/** Reads the charts [names], and whatever is named meanwhile, and draws the page when one has changed. */
async function read(names) {
    names.forEach(it => waiting.add(it));
    if (isReading) return;
    isReading = true;
    while (waiting.size) {
        const now = [...waiting];
        waiting.clear();
        await Promise.all(now.map(load));
        if (!received.fleet) {
            drawEmpty();
            continue;
        }
        const text = JSON.stringify(Object.entries(received).sort(([a], [b]) => a < b ? -1 : 1));
        if (text === drawn) continue;
        drawn = text;
        keepCharts(received);
        playSpoken(charts.spoken);
        draw();
    }
    isReading = false;
    realmMap.renew();
}

function keepCharts({ fleet, log, focus, events, heard, config, spoken, ...read }) {
    const moonIds = fleet.moons ?? [];
    Object.assign(charts, {
        fleet,
        voyages: fleet.voyages.map(it => read[it]).filter(Boolean),
        moons: moonIds.map(it => read[it]).filter(Boolean),
        replies: Object.fromEntries(moonIds.map(it => [it, { ...structuredClone(NO_REPLIES), ...read[`replies-${it}`] }])),
        log: log ?? [],
        focus: focus ?? null,
        events: events?.events ?? [],
        heard: heard?.count ?? 0,
        spoken: spoken?.lines ?? [],
        config: config ?? {},
    });
}

// --- what the charts say

const isSettled = item => item.status === "done" || item.status === "dropped";
const isLegSettled = leg => leg.items.length > 0 && leg.items.every(isSettled);
const itemsOf = voyage => (voyage.legs ?? []).flatMap(leg => leg.items);
const voyageUnderway = () => charts.voyages.find(it => it.status === "underway");
const moonUnderway = () => charts.moons.find(it => !it.ended);
/** The levels of the focus that belong to [voyage], broadest first. */
const stackOf = voyage => voyage && charts.focus?.voyage === voyage.id ? charts.focus.stack : [];

// --- the page in view

// the address of a page is its voyage, then what in it is shown: #moon-2026-12-19/doc/moon-foo, #pre-deploy/at/item-4
const address = () => location.hash.slice(1).split("/");
const selected = () => charts.voyages.find(it => it.id === address()[0]);
const selectedMoon = () => charts.moons.find(it => it.id === address()[0]);
