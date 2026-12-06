// Rigging shared by the web labs: a store, the ship's view transition rule, element building and a lab panel.

/** A value that tells its subscribers when it changes, as kampfire's storeOf. */
export function store(initial) {
    let now = initial;
    const subscribers = new Set();
    return {
        get now() { return now; },
        set(value) {
            now = value;
            subscribers.forEach(it => it(value));
        },
        update(change) { this.set(change(now)); },
        subscribe(subscriber) {
            subscribers.add(subscriber);
            return () => subscribers.delete(subscriber);
        },
    };
}

let pending = null;
let running = null;

/**
 * Runs [update] inside a view transition of [types], as koala's Document.viewTransition: a call made while one waits
 * to capture joins it, and one made while one animates runs at once inside it.
 */
export function viewTransition(types, update) {
    if (!document.startViewTransition || document.documentElement.classList.contains("lab-no-transitions")) {
        update();
        return null;
    }
    if (pending) {
        pending.updates.push(update);
        types.forEach(type => pending.transition.types.add(type));
        return pending.transition;
    }
    if (running) {
        update();
        return running;
    }
    const next = { updates: [update] };
    pending = next;
    const transition = document.startViewTransition({
        types,
        update: () => {
            pending = null;
            next.updates.forEach(it => it());
        },
    });
    next.transition = transition;
    running = transition;
    transition.finished.finally(() => {
        if (running === transition) running = null;
    });
    return transition;
}

/** The lab's duration multiplier, read from the root. */
export const speed = () => Number(getComputedStyle(document.documentElement).getPropertyValue("--speed")) || 1;

/** A promise that settles after [ms], scaled by the lab's speed. */
export const wait = ms => new Promise(resolve => setTimeout(resolve, ms * speed()));

/**
 * An element of [tag] with [props] and [children]: `class`, `style`, `vt` for its view-transition-name, `vtClass` for its
 * view-transition-class, `on<Event>` handlers, and any other key as an attribute. A false or null child is skipped.
 */
export function el(tag, props = {}, ...children) {
    const node = tag === "svg" || props.svg
        ? document.createElementNS("http://www.w3.org/2000/svg", tag)
        : document.createElement(tag);
    // the style first, since its text replaces any property set before it
    if (props.style) node.style.cssText = props.style;
    for (const [key, value] of Object.entries(props)) {
        if (value == null || value === false || key === "svg" || key === "style") continue;
        if (key === "class") node.setAttribute("class", value);
        else if (key === "vt") node.style.viewTransitionName = value;
        else if (key === "vtClass") node.style.viewTransitionClass = value;
        else if (key.startsWith("on")) node.addEventListener(key.slice(2).toLowerCase(), value);
        else if (key === "ref") value(node);
        else node.setAttribute(key, value === true ? "" : value);
    }
    for (const child of children.flat(Infinity)) {
        if (child == null || child === false) continue;
        node.append(child instanceof Node ? child : document.createTextNode(String(child)));
    }
    return node;
}

/** An icon from the stroked [paths] of a 24 unit square. */
export function icon(...paths) {
    const svg = el("svg", { class: "icon", viewBox: "0 0 24 24", "aria-hidden": "true" });
    svg.innerHTML = paths.map(d => `<path d="${d}"/>`).join("");
    return svg;
}

export const icons = {
    mic: () => icon("M9 5a3 3 0 0 1 6 0v5a3 3 0 0 1 -6 0z", "M5 10a7 7 0 0 0 14 0", "M8 21h8", "M12 17v4"),
    stop: () => icon("M6 6h12v12h-12z"),
    play: () => icon("M7 4v16l13 -8z"),
    pause: () => icon("M6 5h4v14h-4z", "M14 5h4v14h-4z"),
    check: () => icon("M5 12l5 5l10 -10"),
    close: () => icon("M18 6l-12 12", "M6 6l12 12"),
    back: () => icon("M5 12h14", "M5 12l6 6", "M5 12l6 -6"),
    plus: () => icon("M12 5v14", "M5 12h14"),
    redo: () => icon("M19.95 11a8 8 0 1 0 -.5 4", "M20 4v7h-7"),
    wand: () => icon("M6 21l15 -15l-3 -3l-15 15l3 3", "M15 6l3 3", "M9 3a2 2 0 0 0 2 2a2 2 0 0 0 -2 2a2 2 0 0 0 -2 -2a2 2 0 0 0 2 -2", "M19 13a2 2 0 0 0 2 2a2 2 0 0 0 -2 2a2 2 0 0 0 -2 -2a2 2 0 0 0 2 -2"),
};

/**
 * A lab panel of [groups], each a label and its options: `{ label, options: [{ label, isOn(), onClick() }] }`. Rebuild it
 * with the returned function after a change.
 */
export function labPanel(groups) {
    const panel = el("details", { class: "lab-panel", "data-lab": true });
    const draw = () => {
        panel.replaceChildren(
            el("summary", {}, "lab"),
            ...groups.map(group => el("div", { class: "lab-row" },
                el("span", {}, group.label),
                ...group.options.map(option => el("button", {
                    "aria-pressed": String(option.isOn?.() ?? false),
                    onClick: () => {
                        option.onClick();
                        draw();
                    },
                }, option.label)),
            )),
        );
    };
    draw();
    document.body.append(panel);
    return draw;
}

/** Sets the lab's duration multiplier. */
export function setSpeed(value) {
    document.documentElement.style.setProperty("--speed", String(value));
}
