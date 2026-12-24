// Draws the page in view, and draws it again when a chart changes.

const page = document.getElementById("page");
// what was on deck at the last draw, so a new porthole is read from its top
let deckKey = null;

function draw() {
    const voyage = selected();
    const moon = selectedMoon();
    document.title = voyage ? `${voyage.name}, bonvoya` : moon ? `${moonName(moon)}, bonvoya` : "bonvoya";
    document.documentElement.classList.toggle("night", Boolean(moon ?? (!voyage && moonUnderway())));
    drawLog(voyage, moon);
    const isAtBottom = innerHeight + scrollY >= document.documentElement.scrollHeight - 8;
    // the sidebar of a moon voyage opens at its foot, on the last word, and stays there while it is read there
    const sidebar = document.querySelector(".sidebar-scroll");
    const isSidebarAtFoot = !sidebar || sidebar.scrollTop + sidebar.clientHeight >= sidebar.scrollHeight - 8;
    keepingFocus(() => page.replaceChildren(voyage ? voyageDeck(voyage) : moon ? moonDeck(moon) : overview()));
    // the map is on no page of a moon voyage
    if (!moon) drawMap(voyage);
    voiceSwitch.setAttribute("aria-checked", String(Boolean(charts.config.voice)));
    const top = charts.focus?.stack.at(-1);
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

/** The page before there is anything to draw. */
function drawEmpty() {
    page.replaceChildren(el("main", { class: "harbor" }, el("h1", {}, "No charts yet"), el("p", { class: "gist" }, "The voyages are read from logs/bonvoya/fleet.js.")));
}

const routeIdsOf = voyage => voyage.legs?.length ? [...new Set(voyage.legs.map(it => it.route).filter(Boolean))] : voyage.routes ?? [];

/** Shows on the map where the level in view lies, or the trade routes of the voyage, or on the overview, the whole realm. */
function drawMap(voyage) {
    const stack = stackOf(voyage);
    const level = stack.length ? placedLevel(stack, shownLevel(stack)) : null;
    const underway = voyage ?? voyageUnderway();
    realmMap.show({ where: level?.where ?? [], track: level?.track ?? [], routes: underway ? routeIdsOf(underway) : [], isWhole: !voyage });
}

window.addEventListener("hashchange", () => {
    if (!charts.fleet) return;
    // a paper is read afresh each time it is opened
    papers.clear();
    draw();
    scrollTo(0, 0);
});

refresh();
