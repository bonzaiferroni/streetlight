// A voyage: the porthole and the log beside the chart and the plan.

function voyageDeck(voyage) {
    const stack = stackOf(voyage);
    const shown = stack.length ? shownLevel(stack) : null;
    // the helm stands in the foot, below the porthole, which scrolls above it
    const parts = (shown ? VIEWS[shown.kind](shown, shown === stack.at(-1), stack) : idleView(voyage)).flat(Infinity).filter(Boolean);
    const helm = parts.find(it => it.classList?.contains("helm")) ?? null;
    const content = parts.filter(it => it !== helm);
    return el("div", { class: "deck" },
        el("main", { class: "bench" },
            crowsNest(voyage, stack, shown),
            titleRow(voyage, stack, shown),
            shown ? realmMap.where(placedLevel(stack, shown)?.where) : null,
            el("div", { class: "level", "data-kind": shown?.kind ?? "idle" }, ...content, shown ? exchangeOf(shown) : null),
            el("div", { class: "foot" }, helm, logList, lampOf())),
        el("aside", { class: "sidebar", "aria-label": "Where we are going" }, realmMap.element, el("div", { class: "sidebar-scroll" },
            el("div", { class: "plan" },
                el("p", { class: "gist" }, voyage.gist, voyage.doc ? [" ", el("a", { href: `../../${voyage.doc}` }, "Read its bounty")] : null),
                progressOf(voyage),
                ...legsOf(voyage),
                voyage.legs?.length ? null : el("p", { class: "gist" }, "Not charted yet. Its legs are drawn when we plan it.")))));
}

/** The level of the focus the address names, or else the deepest. */
function shownLevel(stack) {
    const [, at, id] = address();
    return (at === "at" && stack.find(it => it.id === id)) || stack.at(-1);
}

/** The deepest level down to [shown] that has a place: a question lies where its item does. */
const placedLevel = (stack, shown) => stack.slice(0, stack.indexOf(shown) + 1).findLast(it => it.where?.length) ?? null;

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
