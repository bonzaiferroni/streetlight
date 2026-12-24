// The overview: where we stand, and what came before.

const shortDay = new Intl.DateTimeFormat("en-US", { month: "short", day: "numeric" });
const dayOf = date => shortDay.format(new Date(`${date}T12:00`));

function overview() {
    const entriesOf = status => charts.voyages.filter(it => it.status === status).map(it => {
        const items = itemsOf(it);
        const when = it.ended ? dayOf(it.ended) : it.started ? `since ${dayOf(it.started)}` : null;
        const count = items.length ? `${items.filter(isSettled).length}/${items.length}` : null;
        return { href: `#${it.id}`, name: it.name, gist: it.gist, meta: [when, count].filter(Boolean).join(" · ") };
    });
    const pastMoons = charts.moons.filter(it => it.ended && !hasUnsorted(it)).reverse().map(it => ({ href: `#${it.id}`, name: moonName(it), gist: it.focus }));
    const labs = (charts.fleet.labs ?? []).map(it => ({ href: `../../${it.path}`, name: it.name, gist: it.gist }));
    return el("div", { class: "harbor" },
        el("header", { class: "harbor-head" }, el("h1", {}, "bonvoya"), el("p", { class: "gist" }, "Where we stand, where we have sailed, and where we are bound.")),
        el("div", { class: "harbor-grid" },
            el("div", { class: "harbor-chart" },
                realmMap.element,
                logList),
            el("div", { class: "harbor-side" },
                currentCard(voyageUnderway()),
                ...moonCards(),
                groupOf("Past voyages", entriesOf("complete").reverse()),
                groupOf("Planned voyages", entriesOf("planned")),
                groupOf("Moon voyages", pastMoons),
                groupOf("Labs", labs))));
}

/** The voyage underway, with what is on deck. */
function currentCard(current) {
    if (!current) return el("section", { class: "current-card" }, el("p", { class: "kicker" }, "In port"), el("p", { class: "gist" }, "No voyage is underway. Pick the next from those planned."));
    const top = stackOf(current).at(-1);
    return el("section", { class: "current-card" },
        el("p", { class: "kicker" }, "Underway"),
        el("h2", {}, el("a", { href: `#${current.id}` }, current.name)),
        el("p", { class: "gist" }, current.gist),
        progressOf(current),
        top ? el("p", { class: "on-deck" }, "On deck: ", el("span", { class: "kind" }, KIND_LABELS[top.kind]), " ", el("strong", {}, ...inline(top.name))) : null,
        top ? statusLine() : null,
        el("p", {}, el("a", { class: "join", href: `#${current.id}` }, "Join the voyage")));
}

/** A moon voyage on the overview, while it is underway or has something for the navigator to sort. */
function moonCards() {
    return charts.moons.filter(it => !it.ended || hasUnsorted(it)).reverse().map(moon => el("section", { class: "moon-card" },
        moonFace(new Date(moon.started)),
        el("div", {},
            el("p", { class: "kicker" }, moon.ended ? "Back in port, with work to sort" : "Sailing by moonlight"),
            el("h2", {}, el("a", { href: `#${moon.id}` }, moonName(moon))),
            el("p", { class: "gist" }, moon.ended ? moon.summary : moon.focus),
            moonGlimpse(moon),
            el("p", {}, el("a", { class: "join", href: `#${moon.id}` }, moon.ended ? "Sort the catch" : "Watch the voyage")))));
}

/** The item underway, with a way to steer it: skip it, or go deeper. Leadline heeds the steer at its next look. */
function moonGlimpse(moon) {
    const item = moon.items.find(it => it.status === "underway");
    if (!item) return null;
    return el("div", { class: "glimpse" }, el("p", {}, "Working on ", el("strong", {}, item.name)), el("p", {}, item.gist), steeringOf(moon, item));
}
