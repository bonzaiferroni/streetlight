// Playwright rigging for the web labs: a page on a lab, screenshots, and view transitions caught frame by frame.
import { createRequire } from "node:module";
import { existsSync, mkdirSync, readdirSync } from "node:fs";
import { homedir } from "node:os";
import { join } from "node:path";

const require = createRequire(import.meta.url);
const { chromium } = require("../promo/node_modules/playwright");

/** The newest headless shell in Playwright's cache, which may trail the version the package expects. */
function headlessShell() {
    const cache = join(homedir(), ".cache/ms-playwright");
    const dir = readdirSync(cache).filter(it => it.startsWith("chromium_headless_shell-")).sort().pop();
    return dir && join(cache, dir, "chrome-headless-shell-linux64/chrome-headless-shell");
}

/** A headless browser, by whichever shell is installed. */
export function launchBrowser() {
    const executablePath = headlessShell();
    return chromium.launch(existsSync(executablePath ?? "") ? { executablePath } : {});
}

/** A page on [url] at [width] by [height], with page errors printed, and a function that closes it. */
export async function openLab(url, { width = 1280, height = 860 } = {}) {
    const browser = await launchBrowser();
    const page = await browser.newPage({ viewport: { width, height } });
    page.on("pageerror", error => console.log("page error:", error.message));
    page.on("console", message => {
        if (message.type() === "error" || message.type() === "warning") console.log(`console ${message.type()}:`, message.text());
    });
    await page.goto(url, { waitUntil: "load" });
    return { page, close: () => browser.close() };
}

// the lab panel is hidden through the page around a shot: a screenshot's injected style, or a change to the page,
// ends a view transition under way
const setLabHidden = (page, isHidden) =>
    page.evaluate(isHidden => document.querySelectorAll("[data-lab]").forEach(it => { it.hidden = isHidden; }), isHidden);

/** Writes a screenshot of [page] to [dir]/[name].png, without the lab panel. */
export async function shot(page, dir, name) {
    mkdirSync(dir, { recursive: true });
    await setLabHidden(page, true);
    await page.screenshot({ path: join(dir, `${name}.png`) });
    await setLabHidden(page, false);
}

/**
 * Runs [action], then catches the next view transition, within [timeout], at each of [fractions] of its longest animation, writing
 * [name]-<percent>.png to [dir]. Returns the names of its groups and its animations the page styled, or none when no
 * transition started.
 */
export async function frames(page, dir, name, action, { fractions = [0, 0.2, 0.4, 0.6, 0.8, 1], timeout = 3000 } = {}) {
    await page.evaluate(() => {
        window.__vtAnimations = null;
        const start = document.startViewTransition.bind(document);
        document.startViewTransition = options => {
            const transition = start(options);
            transition.ready.then(() => {
                const animations = document.getAnimations()
                    .filter(it => it.effect?.pseudoElement?.startsWith("::view-transition") && it.playState !== "finished");
                animations.forEach(it => it.pause());
                window.__vtAnimations = animations;
            });
            document.startViewTransition = start;
            return transition;
        };
    });
    await setLabHidden(page, true);
    await action();
    const isCaught = await page.waitForFunction(() => window.__vtAnimations, null, { timeout }).then(() => true, () => false);
    if (!isCaught) {
        await setLabHidden(page, false);
        return [];
    }
    const summary = await page.evaluate(() => {
        const groups = window.__vtAnimations
            .filter(it => it.effect.pseudoElement.startsWith("::view-transition-group"))
            .map(it => it.effect.pseudoElement.slice("::view-transition-group(".length, -1));
        const custom = window.__vtAnimations
            .filter(it => !it.animationName?.startsWith("-ua-"))
            .map(it => {
                const timing = it.effect.getComputedTiming();
                return `${it.effect.pseudoElement} ${it.animationName}: ${Math.round(timing.activeDuration)}+${Math.round(timing.delay)}ms`;
            });
        return [`groups: ${groups.join(" ")}`, ...custom];
    });
    mkdirSync(dir, { recursive: true });
    for (const fraction of fractions) {
        await page.evaluate(fraction => {
            const end = Math.max(...window.__vtAnimations.map(it => it.effect.getComputedTiming().endTime));
            window.__vtAnimations.forEach(it => { it.currentTime = Math.min(fraction * end, it.effect.getComputedTiming().endTime - 0.01); });
        }, fraction);
        await page.screenshot({ path: join(dir, `${name}-${String(Math.round(fraction * 100)).padStart(3, "0")}.png`) });
    }
    await page.evaluate(() => window.__vtAnimations.forEach(it => it.finish()));
    await page.waitForTimeout(50);
    await setLabHidden(page, false);
    return summary;
}
