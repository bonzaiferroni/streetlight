// Small pieces of the page: elements, buttons, fields, and what is typed in them.

const SVG = "http://www.w3.org/2000/svg";

function svg(tag, attributes = {}, ...children) {
    const element = document.createElementNS(SVG, tag);
    for (const [name, value] of Object.entries(attributes)) element.setAttribute(name, value);
    element.append(...children);
    return element;
}

function el(tag, attributes = {}, ...children) {
    const element = document.createElement(tag);
    for (const [name, value] of Object.entries(attributes)) if (value != null && value !== false) element.setAttribute(name, value);
    element.append(...children.flat().filter(it => it != null));
    return element;
}

function button(label, onPress, attributes = {}) {
    const element = el("button", { type: "button", ...attributes }, label);
    element.addEventListener("click", onPress);
    return element;
}

const plural = (count, noun) => `${count} ${noun}${count === 1 ? "" : "s"}`;

// --- what the page sends, and what is typed but not sent, kept through a redraw

const isServed = location.protocol !== "file:";
const drafts = new Map();

/** Sends [body] to the server at [path]. Returns whether it was taken. */
async function post(path, body) {
    const response = await fetch(path, { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(body) }).catch(() => null);
    return Boolean(response?.ok);
}

/** A field that sends what is typed with [send], keeping it when it could not be sent. */
function replyForm(id, label, action, send, beside = null) {
    // a form without a label reads as the helm, whose purpose is plain where it stands
    const field = el("textarea", { id, rows: 2, maxlength: 4000, required: "", "aria-label": label ?? "Yer word", placeholder: label });
    field.value = drafts.get(id) ?? "";
    field.addEventListener("input", () => drafts.set(id, field.value));
    const problem = el("p", { class: "problem", role: "alert" });
    const form = el("form", { class: "reply" }, field, el("div", { class: "form-row" }, el("button", {}, action), beside), problem);
    form.addEventListener("submit", async event => {
        event.preventDefault();
        const text = field.value.trim();
        if (!text) return;
        drafts.delete(id);
        if (await send(text)) return;
        drafts.set(id, text);
        problem.textContent = "Not sent. Is bonvoya still being served?";
    });
    return form;
}

/** Runs [redraw], then puts the cursor back in the field it was in. */
function keepingFocus(redraw) {
    const { id, selectionStart, selectionEnd } = document.activeElement ?? {};
    redraw();
    const field = id && document.getElementById(id);
    if (!field || field === document.activeElement || !page.contains(field)) return;
    field.focus({ preventScroll: true });
    if (selectionStart != null) field.setSelectionRange(selectionStart, selectionEnd);
}

// --- parts of a page, each under its heading

function groupOf(title, list) {
    if (!list.length) return null;
    return el("section", { class: "group" }, el("h2", {}, title), el("ul", {}, ...list.map(({ href, name, gist, meta }) =>
        el("li", {}, el("div", { class: "group-head" }, el("a", { href }, name), meta ? el("span", {}, meta) : null), gist ? el("p", { class: "gist" }, gist) : null))));
}

/** A part of an item in a container of its own, under its heading and a count. */
function part(title, kind, count, ...children) {
    return el("section", { class: `part ${kind}` },
        el("header", {}, el("h3", {}, title), el("span", { class: "count" }, String(count))),
        ...children);
}

/** What was said, oldest first, as a chat: each of [lines] a text, its time, and whom it is `from`. */
function chatOf(lines) {
    return el("ol", { class: "exchange", "aria-label": "Our exchange" }, ...lines.sort((a, b) => a.at < b.at ? -1 : 1)
        .map(it => el("li", { class: `from-${it.from}` }, el("div", {}, ...inline(it.text)))));
}
