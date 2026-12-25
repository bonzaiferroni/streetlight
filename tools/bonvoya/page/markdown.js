// Markdown and diffs, drawn as elements.

/** The inline marks of markdown: code, bold, and links, whose address is shown as text unless it is a page of the web. */
function inline(text) {
    return String(text ?? "").split(/(`[^`]+`|\*\*.+?\*\*|(?<!\w)\*[^*\s][^*]*\*|!\[[^\]]*\]\([^)]+\)|\[[^\]]+\]\([^)]+\))/).filter(Boolean).map(part => {
        if (part.startsWith("`") && part.length > 2) return codeOf(part.slice(1, -1));
        // a picture kept beside the work, such as a walk's screenshot, from the folders this page serves
        const picture = part.match(/^!\[([^\]]*)\]\(((?:logs|data|tools)\/[^)]+)\)$/);
        if (picture) return el("a", { href: `../../${picture[2]}`, target: "_blank" }, el("img", { class: "shot", src: `../../${picture[2]}`, alt: picture[1], loading: "lazy" }));
        if (part.startsWith("**") && part.length > 4) return el("strong", {}, ...inline(part.slice(2, -2)));
        if (part.startsWith("*") && part.length > 2) return el("em", {}, ...inline(part.slice(1, -1)));
        const link = part.match(/^\[([^\]]+)\]\(([^)]+)\)$/);
        if (!link) return part;
        const href = hrefOf(link[2]);
        if (!href) return inline(link[1]);
        if (link[1] === "demo") return el("a", { class: "demo", href, target: "_blank" }, "[demo]");
        return el("a", { href, target: "_blank", rel: "noreferrer" }, ...inline(link[1]));
    });
}

/**
 * Where a link of markdown goes: a page of the web as it is, a path from the site's root to the site, a file of a
 * repository to its code on GitHub, as `web/src/foo.kt#L12-L20`, and a file of the logs to its copy here.
 */
function hrefOf(target) {
    if (/^https?:/.test(target)) return target;
    if (!charts.fleet) return null;
    if (target.startsWith("/")) return charts.fleet.site + target;
    const [path, lines] = target.split("#");
    if (/^(logs|data|tools)\//.test(path)) return `../../${target}`;
    const repo = (charts.fleet.repos ?? []).find(it => !it.path || path.startsWith(`${it.path}/`));
    if (!repo || path.startsWith(".")) return null;
    return `${repo.url}/blob/${repo.branch ?? "main"}/${repo.path ? path.slice(repo.path.length + 1) : path}${lines ? `#${lines}` : ""}`;
}

/** Code, colored as [language] when highlight.js has loaded, and plain when the page is offline. */
function codeOf(text, language = "kotlin") {
    const code = el("code", {});
    if (window.hljs?.getLanguage(language)) code.innerHTML = hljs.highlight(text, { language, ignoreIllegals: true }).value;
    else code.textContent = text;
    return code;
}

/** The blocks of a markdown document: headings, lists, tables, fenced code and paragraphs. */
function markdown(text) {
    const blocks = [];
    const lines = text.split("\n");
    const itemOf = line => line.match(/^(\s*)([*-]|\d+\.)\s+(.*)$/);
    const cellsOf = line => line.trim().replace(/^\||\|$/g, "").split(/(?<!\\)\|/).map(it => it.trim().replaceAll("\\|", "|"));
    while (lines.length) {
        const line = lines.shift();
        if (!line.trim()) continue;
        const heading = line.match(/^(#{1,6}) (.*)$/);
        if (line.startsWith("```")) {
            const code = [];
            while (lines.length && !lines[0].startsWith("```")) code.push(lines.shift());
            lines.shift();
            blocks.push(el("pre", { tabindex: 0 }, codeOf(code.join("\n"), line.slice(3).trim() || "kotlin")));
        } else if (heading) blocks.push(el(`h${Math.max(Math.min(heading[1].length + 1, 4), heading[1].length)}`, {}, ...inline(heading[2])));
        else if (line.startsWith("|")) {
            const rows = [line];
            while (lines[0]?.startsWith("|")) rows.push(lines.shift());
            const [head, , ...body] = rows.map(cellsOf);
            blocks.push(el("div", { class: "wide", tabindex: 0 }, el("table", {},
                el("thead", {}, el("tr", {}, ...head.map(it => el("th", {}, ...inline(it))))),
                el("tbody", {}, ...body.map(row => el("tr", {}, ...row.map(it => el("td", {}, ...inline(it)))))))));
        } else if (itemOf(line)) {
            const items = [itemOf(line)];
            // an item runs on through the lines indented beneath it
            while (lines.length && (itemOf(lines[0]) || /^\s+\S/.test(lines[0]))) {
                const item = itemOf(lines[0]);
                if (item) items.push(item);
                else items.at(-1)[3] += ` ${lines[0].trim()}`;
                lines.shift();
            }
            blocks.push(el(/\d/.test(items[0][2]) ? "ol" : "ul", {}, ...items.map(it => el("li", it[1] ? { class: "nested" } : {}, ...inline(it[3])))));
        } else {
            const words = [line];
            while (lines.length && lines[0].trim() && !/^(#|\||```)/.test(lines[0]) && !itemOf(lines[0])) words.push(lines.shift());
            blocks.push(el("p", {}, ...inline(words.join(" "))));
        }
    }
    return blocks;
}

/** A stash or commit as git shows it: its message, then each file folded under its name, open when it is short. */
function diff(text) {
    const [head, ...files] = text.split(/^(?=diff --git )/m);
    const [message, ...stat] = head.trim().split(/\n(?= \S+ +\| )/);
    return [
        el("p", { class: "message" }, message.replace(/\n---\s*$/, "").trim()),
        el("pre", { tabindex: 0 }, el("code", {}, stat.join("\n"))),
        ...files.map(file => {
            const lines = file.trimEnd().split("\n");
            const name = lines[0].replace(/^.* b\//, "");
            const shown = lines.slice(Math.max(lines.findIndex(it => it.startsWith("@@")), 1));
            const count = mark => shown.filter(it => it.startsWith(mark)).length;
            return el("details", shown.length <= 120 ? { open: "" } : {},
                el("summary", {}, el("code", {}, name), ` +${count("+")} −${count("-")}`),
                el("pre", { tabindex: 0 }, ...shown.map(line => el("span", { class: { "+": "added", "-": "removed", "@": "hunk" }[line[0]] ?? "" }, `${line}\n`))));
        }),
    ];
}

// --- the documents read into the page

// the text of each paper read, by its address
const papers = new Map();
const reading = new Set();

async function readPaper(url) {
    reading.add(url);
    const response = await fetch(url).catch(() => null);
    papers.set(url, response?.ok ? await response.text() : null);
    reading.delete(url);
    draw();
}

/** A document read into the page, folded unless [isOpen]. */
function docOf(doc, isOpen) {
    if (!isServed) return el("p", {}, el("a", { href: `../../${doc}` }, "Read the bounty"));
    const url = `/${doc}`;
    const text = papers.get(url);
    if (text === undefined && !reading.has(url)) readPaper(url);
    const body = text === undefined ? [el("p", {}, "Reading…")] : text === null ? [el("p", {}, "It could not be read.")] : markdown(text);
    return el("details", { class: "doc", open: isOpen ? "" : null }, el("summary", {}, "The bounty document"), el("article", { class: "paper" }, ...body));
}
