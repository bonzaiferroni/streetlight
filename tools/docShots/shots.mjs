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

/** Starts a song in the Music Studio, which keeps it in the browser, and opens it. */
async function writeSong(page) {
    const songs = page.locator("section", { has: page.getByRole("heading", { name: "Songs" }) }).last();
    await songs.locator("button").first().click();
    const title = page.getByPlaceholder("title").last();
    await title.fill("Every Third Drink");
    await title.press("Enter");
    await page.locator(".bleed").waitFor();
}

/**
 * The screenshots, each from the top of the page for `height` pixels. A `path` may use what the guest posted. A
 * `headerType` shows the page with that header, whatever it is set to. A
 * `still` is taken from the promo rig's last capture instead, for what no page of the dev site shows, with the part of its
 * height to keep.
 */
export const shots = [
    // Page Intro
    { name: "intro-card", path: "/galaxies", height: 700, isPublished: true },
    { name: "intro-hero", path: "/l/fizzbuzz-bar-grill-denver", headerType: "Hero", height: 800, isPublished: true },
    { name: "intro-cutout", path: "/music-studio", height: 500, act: writeSong, isPublished: true },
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
