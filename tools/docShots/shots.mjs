import { movedBy, withHeader } from "./cbor.mjs";

/** The events the listings show, all at our own FizzBuzz. */
export const events = ["the-binary-blues", "hello-world-open-mic", "cocktails-and-code"];

const DENVER = "/city/denver-colorado";
const FEED = "section[data-feed-source]";
const WEEK = 7 * 24 * 3600 * 1000;

/** [bytes], an event of [events] from the API, on its day of the first weeks after today that hold them all. */
export const toComing = bytes => movedBy(bytes, Math.ceil((Date.now() - Date.parse("2026-10-27T00:00:00Z")) / WEEK));

// The picture of our own FizzBuzz, already stored. The dev server keeps uploads in the hosted storage, so nothing is
// uploaded, and FizzBuzz's use of the picture keeps it there when the guest is deleted.
const fizzBuzz = {
    imageId: "daa7001d-95d5-4488-a378-e1e58a2761b5",
    url: "https://fast-shoal.s3.us-east-va.io.cloud.ovh.us/daa7001d-95d5-4488-a378-e1e58a2761b5-lg.webp",
};

/**
 * What the guest posts before their shots, by the name a shot's `path` finds it under. Their `path` is under the API, and
 * all of it goes when the guest is deleted.
 */
export const guestPosts = {
    post: {
        path: "/media/create-media",
        data: {
            mediaType: "Image",
            title: "Every third drink is a Fizz",
            text: "Met the regulars at FizzBuzz last night. They really do count.",
            image: fizzBuzz,
        },
    },
    offering: {
        path: "/offerings/create",
        data: {
            title: "Cocktail lessons",
            description: "An hour a week, starting with the Fizz.",
            image: fizzBuzz,
            priceCents: 4000,
            currency: "usd",
        },
    },
};

/** Starts a song named [name] in the Music Studio, which keeps it in the browser, and opens it. */
async function writeSong(page, name = "Every Third Drink") {
    const songs = page.locator("section", { has: page.getByRole("heading", { name: "Songs" }) }).last();
    await songs.locator("button").first().click();
    const title = page.getByPlaceholder("title").last();
    await title.fill(name);
    await title.press("Enter");
    await page.locator(".bleed").waitFor();
}

/** Starts a song with a track of three notations, and opens the track. */
async function writeTrack(page) {
    await writeSong(page);
    const tracks = page.locator("section", { has: page.getByRole("heading", { name: "Tracks" }) }).last();
    await tracks.getByRole("button", { name: "New" }).first().click();
    // the new track opens by itself, and leaving a notation returns to the song, with the track first in its list
    await page.getByRole("button", { name: "Melody" }).last().click();
    for (let i = 0; i < 3; i++) {
        await notationsOf(page).getByRole("button", { name: "New" }).first().click();
        await page.waitForTimeout(900);
        await page.getByRole("button", { name: "Back" }).last().click();
        await tracks.getByRole("heading", { name: "Melody" }).first().click();
        await page.waitForTimeout(700);
    }
}

const notationsOf = page => page.locator("section", { has: page.getByRole("heading", { name: "Notations" }) }).last();

/**
 * The screenshots, each from the top of the page for `height` pixels. A `path` may use what the guest posted. A
 * shot `of` an element shows it alone, with a margin, and one with a `feedMode` shows its feeds in that mode. A `change`
 * alters the content of the page on its way to the browser. A `search` shows our own events in the feed, with that text
 * in its search field. A
 * `still` is taken from the promo rig's last capture instead, for what no page of the dev site shows, with the part of its
 * height to keep.
 */
export const shots = [
    // Page Intro
    { name: "intro-card", path: "/galaxies", height: 700, isPublished: true },
    { name: "intro-hero", path: "/l/fizzbuzz-bar-grill-denver", change: bytes => withHeader(bytes, "Hero"), height: 800, isPublished: true },
    { name: "intro-cutout", path: "/music-studio", height: 500, act: writeSong, isPublished: true },
    // Listings
    { name: "listing-cells", path: DENVER, search: "", feedMode: "Row", of: () => "#feed-layout .feed-row", margin: 0, isPublished: true },
    { name: "listing-action-row", path: "/music-studio", act: writeTrack, of: notationsOf, isPublished: true },
    ...["Minimal", "Row", "Grid"].map(feedMode => ({
        name: `listing-feed-${feedMode.toLowerCase()}`, path: DENVER, search: "", feedMode, of: () => "#feed-layout", margin: 4, isPublished: true,
    })),
    { name: "listing-heading", path: DENVER, search: "", feedMode: "Row", of: () => FEED, height: 250, isPublished: true },
    { name: "listing-search", path: DENVER, search: "fizzbuzz", feedMode: "Row", of: () => FEED, height: 250, isPublished: true },
    { name: "listing-empty", path: "/l/fizzbuzz-bar-grill-denver", of: () => FEED, isPublished: true },
    // the other ways a page opens today, from the census of 2026-12-27
    { name: "header-marquee", still: "layout-showcase-full-stills/0000", height: 0.92 },
    { name: "header-intro", path: "/galaxy-foundry", height: 400 },
    { name: "header-message", path: "/verify-email/none", height: 400 },
    { name: "header-pitch", path: "/connect", height: 550 },
    { name: "header-linked-title", path: "/profile-config", height: 400, isGuest: true },
    { name: "header-post", path: ({ post }) => `/m/${post.slug}`, height: 510, isGuest: true },
    { name: "header-offering", path: ({ offering }) => `/o/${offering.offeringId}`, height: 340, isGuest: true },
    { name: "header-none", path: "/media-forge", height: 400, isGuest: true },
];
