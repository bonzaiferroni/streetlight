// Looks at the page as the navigator would, for test_page.py. Takes the page's address and the looks as JSON, each a
// `hash` to open, a text to `fill` the helm with, a passage to `select` in a roll, and the name of a button to `press`. Prints the text of the page after
// each, and what went wrong in it.
import { createRequire } from "module";

const { chromium } = createRequire(process.env.PLAYWRIGHT_FROM)("playwright");
const [, , home, looks] = process.argv;
const browser = await chromium.launch({ channel: "chrome" });
const page = await browser.newPage();
const errors = [];
page.on("pageerror", error => errors.push(error.message));
// the fonts, the map's library and the rest of the web are left out
await page.route(url => !url.href.startsWith(home) && !url.href.startsWith("data:"), route => route.abort());
const texts = [];
for (const { hash = "", fill, select, press } of JSON.parse(looks)) {
    await page.goto("about:blank");
    await page.goto(`${home}/tools/bonvoya/${hash}`);
    await page.locator("#page > *").waitFor();
    // the page is drawn once more when the map comes, here without its library, which would undo a selection
    await page.waitForFunction(() => realmMap.element.textContent.includes("The map needs"));
    if (fill) await page.locator(".helm textarea").fill(fill);
    // the last place the passage is found, so that a passage said twice is told apart
    if (select) await page.locator(".roll").evaluate((roll, passage) => {
        const walker = document.createTreeWalker(roll, NodeFilter.SHOW_TEXT);
        let found = null;
        while (walker.nextNode()) if (walker.currentNode.data.includes(passage)) found = walker.currentNode;
        const start = found.data.lastIndexOf(passage);
        getSelection().setBaseAndExtent(found, start, found, start + passage.length);
    }, select);
    if (press) {
        const taken = page.waitForResponse(it => it.request().method() === "POST");
        await page.getByRole("button", { name: press, exact: true }).first().click();
        await taken;
    }
    texts.push(await page.locator("#page").innerText());
}
await browser.close();
console.log(JSON.stringify({ texts, errors }));
