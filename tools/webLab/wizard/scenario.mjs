// Walks the wizard from the studio to the built music, writing screenshots and transition frames to [out].
import { frames, openLab, shot } from "../shoot.mjs";

const out = process.argv[2] ?? "/tmp/wizard-shots";
const only = process.argv[3];
const url = "http://127.0.0.1:8765/tools/webLab/wizard/";
const { page, close } = await openLab(url);
const log = (name, summary) => console.log(name, summary.length ? `\n  ${summary.join("\n  ")}` : "(no transition)");
const step = async (name, action, options) => {
    if (only && !name.startsWith(only)) return action();
    log(name, await frames(page, out, name, action, options));
};

await shot(page, out, "00-studio");
await step("01-popover", () => page.click("[aria-label=New]"));
await step("02-open", () => page.click(".wizard-button"));
await page.fill("#song-name", "At the Bottom of Everything");
await step("03-name", () => page.keyboard.press("Enter"));
await page.click(".chip:has-text('Drums')");
await step("04-record", () => page.click(".orb"));
await page.waitForTimeout(2500);
await shot(page, out, "05-recording");
await step("06-stop", () => page.click(".orb.is-live"));
await step("07-hear", () => page.click(".button.primary"));
await page.waitForTimeout(1600);
await shot(page, out, "08-hearing");
await step("09-heard", () => {}, { timeout: 10000 });
await shot(page, out, "09-review");
await page.click(".guess-card .chip");
await page.click(".section-block >> nth=1");
await shot(page, out, "10-picked");
await step("11b-back", () => page.click(".wizard-foot .ghost"));
await step("11c-review", () => page.click(".button.primary"));
await step("12-build", () => page.click(".button.primary"));
await shot(page, out, "13-music");
await step("14-close", () => page.click(".music-foot .button"));
await close();
