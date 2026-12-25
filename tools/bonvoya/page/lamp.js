// The lamp at the foot of a voyage: whose move it is, and beside it the log's toggle and the settings.

const SETTINGS = {
    voice: "Speak each new porthole aloud, through Kokoro",
    bell: "Ring a bell when something wants me",
};

const switches = Object.entries(SETTINGS).map(([name, label]) => {
    const it = el("button", { type: "button", class: "switch", role: "switch", "aria-labelledby": `${name}-label` }, el("span", { class: "knob" }));
    it.addEventListener("click", async () => {
        const setting = { [name]: !charts.config[name] };
        if (!await post("/config", setting)) return;
        charts.config = { ...charts.config, ...setting };
        showSettings();
    });
    return { name, label, it };
});

// the settings, a popover kept outside the page so a redraw does not close it
const settings = el("div", { id: "settings", popover: "" },
    el("h3", {}, "Settings"),
    ...switches.map(({ name, label, it }) => el("div", { class: "setting" }, el("span", { id: `${name}-label` }, label), it)));

document.body.append(settings);

function showSettings() {
    for (const { name, it } of switches) it.setAttribute("aria-checked", String(Boolean(charts.config[name])));
}

// the popover opens above the gear that opened it
settings.addEventListener("beforetoggle", event => {
    const gear = document.querySelector(".gear");
    if (event.newState !== "open" || !gear) return;
    const rect = gear.getBoundingClientRect();
    settings.style.right = `${innerWidth - rect.right}px`;
    settings.style.bottom = `${innerHeight - rect.top + 8}px`;
});

const LOG_LINES = `<path d="M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01"/>`;
const GEAR = `<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/>`;

/** The lamp: one line of what the agent is doing or waiting on, with the settings beside it. */
function lampOf() {
    const iconOf = drawing => {
        const icon = svg("svg", { viewBox: "0 0 24 24", "aria-hidden": "true" });
        icon.innerHTML = drawing;
        return icon;
    };
    const logToggle = el("button", { type: "button", class: "icon", "aria-label": "Log", "aria-pressed": String(!logList.hidden) }, iconOf(LOG_LINES));
    logToggle.addEventListener("click", () => {
        logList.hidden = !logList.hidden;
        localStorage.setItem(LOG_HIDDEN, String(logList.hidden));
        logToggle.setAttribute("aria-pressed", String(!logList.hidden));
    });
    const status = charts.focus ? statusLine() : el("p", { class: "status" }, "In port");
    return el("footer", { class: `lamp ${status.classList[1] ?? ""}` }, status,
        el("div", { class: "lamp-tools" }, logToggle,
            isServed ? el("button", { type: "button", class: "icon gear", popovertarget: "settings", "aria-label": "Settings" }, iconOf(GEAR)) : null));
}

/** Whether the agent has heard what was sent, and what it is doing. */
function statusLine() {
    // a cut asks nothing of the agent, and is heard with what comes next
    if (charts.events.slice(charts.heard).some(it => it.kind !== "cut")) return el("p", { class: "status sent" }, "Sent. Leadline has not heard it yet.");
    if (charts.focus.state === "working") return el("p", { class: "status working" }, "Leadline is on it", charts.focus.note ? `: ${charts.focus.note}` : ".");
    return el("p", { class: "status waiting" }, "Awaiting yer word");
}
