// The charts of logs/bonvoya, read again and again so that the page follows them. They come by script tag rather than
// fetch, so the page also works opened from disk, and each is a call that hands over what it holds.

const DATA = "../../logs/bonvoya/";
const REFRESH_MS = 3000;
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
    config: { voice: false },
};

// what the files have handed over in the reading underway
let received = {};
// the charts as last drawn, as text, so that nothing is drawn again for no change
let drawn = "";

for (const name of ["fleet", "log", "events", "heard", "config", "spoken"]) window[name] = value => { received[name] = value; };
// the window has a focus() of its own
window.onDeck = value => { received.focus = value; };
window.voyage = window.moon = value => { received[value.id] = value; };
window.replies = value => { received[`replies-${value.id}`] = value; };

const load = name => new Promise(resolve => {
    const script = el("script", { src: `${DATA}${name}.js?${Date.now()}` });
    script.onload = script.onerror = () => { script.remove(); resolve(); };
    document.head.append(script);
});

/** Reads every chart, draws the page when one has changed, and does so again in a while. */
async function refresh() {
    received = {};
    await Promise.all(["fleet", "log", "focus", "events", "heard", "config", "spoken"].map(load));
    const { fleet } = received;
    if (fleet) {
        const moonIds = fleet.moons ?? [];
        await Promise.all([...fleet.voyages, ...moonIds, ...moonIds.map(it => `replies-${it}`)].map(load));
        const read = JSON.stringify(Object.entries(received).sort(([a], [b]) => a < b ? -1 : 1));
        if (read !== drawn) {
            drawn = read;
            keepCharts(received);
            playSpoken(charts.spoken);
            draw();
        }
    } else if (!charts.fleet) drawEmpty();
    realmMap.renew();
    setTimeout(refresh, REFRESH_MS);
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
        config: config ?? { voice: false },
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

// the address of a page is its voyage, then what in it is shown: #moon-2026-12-19/doc/moon-foo, #maiden-voyage/at/item-4
const address = () => location.hash.slice(1).split("/");
const selected = () => charts.voyages.find(it => it.id === address()[0]);
const selectedMoon = () => charts.moons.find(it => it.id === address()[0]);
