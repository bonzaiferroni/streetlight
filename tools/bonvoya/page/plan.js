// The plan of a voyage: its legs and items, and how far along they are.

const MARKS = {
    open: "",
    partial: `<path class="fill" d="M1 7a6 6 0 0 0 12 0z"/>`,
    underway: `<circle class="fill" cx="7" cy="7" r="3"/>`,
    done: `<path d="M4 7l2.2 2.4L10 5"/>`,
    dropped: `<path d="M4 7h6"/>`,
};

function markOf(status) {
    const mark = svg("svg", { class: "status-mark", viewBox: "0 0 14 14", role: "img", "aria-label": status });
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
