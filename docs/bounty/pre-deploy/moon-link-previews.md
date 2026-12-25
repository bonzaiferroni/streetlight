# Link Previews

Give each page the tags that other sites, search engines and crawlers read. Today a Streetlight link shared in a message or on social media shows a bare address, and a search engine is told nothing but the title.

## At Hand

- `appHead` (koala, `koala.page`) writes a title and a viewport. No page has a description, a canonical address, an Open Graph tag or structured data.
- `appPage` (web, `streetlight.web.page`) is the one way to an app page, called by each `renderFoo` in `servePages.kt` with the content already in hand.
- The site serves no `robots.txt` and no sitemap: `/robots.txt` answers 404.
- Our crawler reads JSON-LD from other sites and prefers it to everything else. We publish none ourselves.

It matters most for events. They are what people will share, and a shared event with its image, date and place is the site's best advertisement.

## Shape

A value on `appPage`, built by each `renderFoo` from its content, and `null` where a page has nothing to say:

```kotlin
/** What a page tells other sites about itself. */
data class PageMeta(
    val description: String?,
    val image: Image?,
    val route: WebRoute,
)
```

`appHead` writes from it:

| Tag | Value |
|---|---|
| `description`, `og:description` | The entity's `body` as plain text, cut at about 160 characters |
| `og:title` | The title without " \| Streetlight" |
| `og:image` | The `large` variant, as an absolute address, or the site's own image |
| `og:url`, `rel=canonical` | `hostAddress` and the route's path, without its query |
| `og:site_name` | Streetlight |
| `twitter:card` | `summary_large_image` with an image, `summary` without |

Then for events alone, a JSON-LD `Event`: `name`, `startDate` and `endDate` with their offset, `location` with its name, address and geo, `image`, `url`, and `offers` when there is a cost.

## Steps

1. `PageMeta`, `appHead` and `appPage`.
2. Events, locations and galaxies. Then media, stars, cities and offerings.
3. `robots.txt`: everything open but `/api`, the dash and the token pages.
4. JSON-LD for events.
5. A sitemap of upcoming events, locations, galaxies and cities. It can follow the launch.

## Reefs

- A title or description written by a user goes inside an attribute, and inside a script element for JSON-LD. `kotlinx.html` escapes attributes. JSON-LD is written raw, so `<` must be escaped as `\u003c`, or a title holding `</script>` ends the element and runs as markup.
- The crawler's events carry a notice in their description. The preview wants the text without it.
- WebP images are accepted by the large previewers. Check one link in each place that matters before settling.

## Questions

1. Should a crawled event's JSON-LD be published as ours? Recommendation: yes, with `url` ours and `sameAs` the source, so credit goes where it belongs.
2. Should search engines index guests' pages? Recommendation: no, `noindex` on a guest's page, since guests chose to share little.

## Check

Paste an event's address into a chat app, and into a structured data validator.
