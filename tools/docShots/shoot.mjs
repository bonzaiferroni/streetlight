// Takes the screenshots of the Interface Guidelines from the dev site, each in the list of shots.mjs, so that a change of
// design is one run away from new pictures. The pages that need an account are shown to a guest, who joins the dev site
// for the run and is deleted at its end, with what they posted. Each shot goes to logs/docShots, and a published one to
// www/img/docs as well, where the docs show it.
//
//   node tools/docShots/shoot.mjs [name…]
import { createRequire } from "node:module";
import { mkdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { launchBrowser } from "../webLab/shoot.mjs";
import { decodeCbor, feedOf } from "./cbor.mjs";
import { events, guestPosts, shots, toComing } from "./shots.mjs";

const sharp = createRequire(import.meta.url)("../promo/node_modules/sharp");
const SITE = "http://localhost:8080";
const API = `${SITE}/api/v1`;
const here = dirname(fileURLToPath(import.meta.url));
const out = join(here, "../../logs/docShots");
const docImages = join(here, "../../www/img/docs");
// around an element shown alone
const MARGIN = 16;
// wider than the content, to show how it sits in the page
const viewport = { width: 1400, height: 900 };

// the menu that floats at the foot of every page, and what is of no concern to a still
const HIDDEN = "#route-dock, #toaster { display: none !important; } html { scrollbar-width: none; }";

/** Posts [data] to the API's [path], for the data of the outcome. */
async function post(context, path, data) {
    const response = await context.request.post(API + path, { data });
    const body = await response.body();
    if (!response.ok()) throw new Error(`${path} answered ${response.status()} ${body.toString().slice(0, 200)}`);
    const outcome = decodeCbor(body);
    if (!("data" in outcome)) throw new Error(`${path} was refused: ${JSON.stringify(outcome)}`);
    return outcome.data;
}

/**
 * Opens [path] with its content changed by [change]. Only this browser sees it: the answer of the API is changed on its
 * way in, so the page is reached by a link, which draws it from that answer.
 */
async function openChanged(page, path, change) {
    await page.route(/\/api\/v1\/\w+\/read-/, async route => {
        const response = await route.fetch();
        await route.fulfill({ response, body: change(await response.body()) });
    });
    await page.goto(`${SITE}/galaxies`, { waitUntil: "load" });
    await page.waitForTimeout(1500);
    await page.evaluate(href => {
        const link = Object.assign(document.createElement("a"), { href });
        document.querySelector(".main-column").append(link);
        link.click();
    }, path);
    await page.waitForURL(`**${path}`);
    await page.waitForTimeout(1500);
}

/** Shows our own events in the feed of [page], as if [search] had found them, or as the feed's own without one. */
async function showEvents(page, search = "") {
    const body = feedOf(await Promise.all(events.map(readEvent)));
    await page.route("**/api/v1/feeds/read", route => route.fulfill({ contentType: "application/cbor", body }));
    const field = page.locator(".feed-search").first();
    for (const text of ["fizz", search]) {
        await field.fill(text);
        await page.waitForTimeout(1200);
    }
    await field.blur();
}

/** The answer of the API to a read of our event at [slug], its times moved to the coming weeks. */
async function readEvent(slug) {
    const response = await fetch(`${API}/events/read-slug/${slug}`);
    return toComing(Buffer.from(await response.arrayBuffer()));
}

/** What a shot [of] an element takes: the element, or [part] of its height, with a [margin]. */
async function clipOf(page, of, part, margin = MARGIN) {
    const found = of(page);
    const element = typeof found === "string" ? page.locator(found).first() : found;
    await element.scrollIntoViewIfNeeded();
    const { x, y, width, height } = await element.boundingBox();
    return { x: x - margin, y: Math.max(0, y - margin), width: width + 2 * margin, height: (part ?? height) + 2 * margin };
}

/**
 * Writes logs/docShots/[name].png: [height] of the page from its top, or the element the shot is [of], once [act] has
 * brought it to what it should show.
 */
async function take(context, { name, path, change, feedMode, height, of, margin, search, act }) {
    const page = await context.newPage();
    page.setDefaultTimeout(8000);
    try {
        const address = typeof path === "function" ? path(context.made) : path;
        if (change) await openChanged(page, address, change);
        else await page.goto(SITE + address, { waitUntil: "load" });
        await page.addStyleTag({ content: HIDDEN });
        await page.locator(".main-column").first().waitFor();
        if (search !== undefined) await showEvents(page, search);
        await act?.(page);
        await page.mouse.move(0, 0);
        if (feedMode) await page.evaluate(mode => document.documentElement.setAttribute("data-feed-mode", mode), feedMode);
        await page.evaluate(() => document.fonts.ready);
        // the images fade in
        await page.waitForTimeout(2500);
        await page.screenshot({
            path: join(out, `${name}.png`),
            clip: of ? await clipOf(page, of, height, margin) : { x: 0, y: 0, width: viewport.width, height },
        });
        console.log("took", name);
    } catch (error) {
        console.log("missed", name, "-", error.message.split("\n")[0]);
    } finally {
        await page.close();
    }
}

/** Writes logs/docShots/[name].png from the top of the promo rig's [still], [height] of it. */
async function keepStill({ name, still, height }) {
    const image = sharp(join(here, "../promo/frames", `${still}.png`));
    const size = await image.metadata();
    await image.extract({ left: 0, top: 0, width: size.width, height: Math.round(size.height * height) }).toFile(join(out, `${name}.png`));
    console.log("kept", name);
}

/** Runs [block] with a guest signed in to [context], then deletes the guest. */
async function asGuest(context, block) {
    const username = `quiet-lantern-${Date.now() % 1000}`;
    await post(context, "/user/create", {
        username, password: null, email: null, accountType: "Guest", stayLoggedIn: false,
    });
    try {
        context.made = { username };
        for (const [key, { path, data }] of Object.entries(guestPosts)) {
            context.made[key] = await post(context, path, data).catch(error => console.log("not made:", key, "-", error.message));
        }
        await block();
    } finally {
        await post(context, "/account-action/delete-account", { passwordNow: null });
        console.log("guest deleted");
    }
}

/** Writes the taken shot of [name] to www/img/docs, at the size a doc shows it on a dense screen. */
const publish = ({ name }) => sharp(join(out, `${name}.png`)).resize({ width: 1600 }).webp({ quality: 82 }).toFile(join(docImages, `${name}.webp`));

mkdirSync(out, { recursive: true });
mkdirSync(docImages, { recursive: true });
const names = process.argv.slice(2);
const wanted = shots.filter(it => !names.length || names.includes(it.name));
await Promise.all(wanted.filter(it => it.still).map(keepStill));
const browser = await launchBrowser();
try {
    const contextOf = () => browser.newContext({ viewport, deviceScaleFactor: 2 });
    const visitor = await contextOf();
    await Promise.all(wanted.filter(it => !it.isGuest && !it.still).map(it => take(visitor, it)));
    const guestShots = wanted.filter(it => it.isGuest);
    if (guestShots.length) {
        const guest = await contextOf();
        await asGuest(guest, () => Promise.all(guestShots.map(it => take(guest, it))));
    }
} finally {
    await browser.close();
}
await Promise.all(wanted.filter(it => it.isPublished).map(publish));
