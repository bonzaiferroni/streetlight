// The log: where we have been. One list, which scrolls itself, kept across redraws.

const LOG_HIDDEN = "bonvoya.logHidden";
const logList = el("ol", { id: "console", class: "console", role: "log", tabindex: 0 });
logList.hidden = localStorage.getItem(LOG_HIDDEN) === "true";

const logTime = new Intl.DateTimeFormat("en-US", { month: "short", day: "numeric", hour: "2-digit", minute: "2-digit", hourCycle: "h23" });

/** The log, newest line last and in view: that of the moon voyage, of the voyage, or on the overview, of all voyages. */
function drawLog(voyage, moon) {
    const night = moon ?? (!voyage && moonUnderway());
    logList.setAttribute("aria-label", night ? "Moon log" : "Voyage log");
    const fleetLines = charts.log.filter(it => !voyage || it.voyage === voyage.id).map(({ bounties, text, ...it }) => ({ ...it, text: text ?? bounties.join(", ") }));
    const lines = night ? night.entries : fleetLines;
    logList.replaceChildren(...lines.map(({ at, kind, text }) => el("li", {},
        el("time", { datetime: at }, logTime.format(new Date(at))),
        el("span", { class: `kind-${kind.replace(/\W+/g, "-")}` }, kind),
        el("span", {}, text))));
    if (!lines.length) logList.append(el("li", { class: "empty" }, "Nothing logged yet."));
    requestAnimationFrame(() => { logList.scrollTop = logList.scrollHeight; });
}
