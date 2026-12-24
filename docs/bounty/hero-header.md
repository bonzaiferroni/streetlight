# Hero Header

A second layout for a page's entity header, `heroHeader`, taking the arguments of `pageHeader`. A `HeaderBlock` carries a `HeaderType` that picks the layout. FizzBuzz gets a page whose header is `HeaderType.Hero`.

## Name

`heroHeader` is accurate: a hero is the full-width image and title that open a page. Kept.

## Current Shape

| Part | Today |
|---|---|
| `HeaderBlock` | Was an `object`; `renderLayout` places the page's header with `renderHeader(content)` |
| `renderHeader` | `headerOf(location)`, `headerOf(star)`, … which call `entityHeader`, which calls `pageHeader` with the entity's properties |
| `pageHeader` | A card: image beside the title panel above `ContainerMdRow`, image above it below, then `cellGrid`, then `entityBody` |
| Stored designs | No location, star, galaxy or media in the dev DB has a stored layout. FizzBuzz's design holds only a theme |
| JSON | Designs are polymorphic with the default `type` discriminator; `jsonbConfig` ignores unknown keys |

## Shape

### Model

- `HeaderBlock(headerType: HeaderType = HeaderType.Card)`, a data class.
- `HeaderType`: `Card`, `Hero`.

### Web

- `heroHeader(...)` in `streetlight.web.layout`, beside `pageHeader`, with its stylesheet `HeroHeaderCss`.
- `entityHeader` takes the `HeaderType` and calls `pageHeader` or `heroHeader`.
- `renderHeader(block, content)` passes `block.headerType` down through `headerOf`.

### Data

- FizzBuzz's design gains `DefaultLayout.location` with `HeaderBlock(HeaderType.Hero)`, by SQL.

## Design

### Subject

A venue's own page: a bar, a gallery, a music hall, on a night-dark page lit by the page theme's three glows (`--rho-color`, `--beta-color`, `--gamma-color`). The header's job is to say "this is the place" in one look: its photo, its name, where it is, and what it is.

### Tokens

Nothing new. The hero is built from the theme already on the page:

| Token | Role |
|---|---|
| `bg` `#090D0D` | The night the image dissolves into |
| `paper` `#121A1A` | The band under the title, where the cells sit |
| `--rho-color` | The light the title is lit by |
| `--accent`, `--primary` | Unchanged roles: links and cells |
| Fira, the site's face | The title at a larger step than `heading2`, tight leading, left aligned |

### Layout Ideas

**A. Seam** (recommended). The image runs flush to the top and across the body's width, and its lower third dissolves into the page's background through a mask, not a dark overlay. The title sits on the seam, half over the dissolving photo, half on the night, lit from behind by the theme's `rho` glow as a soft text shadow, like a sign under a streetlight. Everything below is quiet: subtitle and descriptor, then the cells as one flat strip, then the description and links.

```
┌──────────────────────────────────────┐
│                                      │
│              photograph              │
│                                      │
│░░░░░░░░░░░ dissolves ░░░░░░░░░░░░░░░░│
│ FizzBuzz Bar & Grill                 │  title on the seam, rho glow
│ at                                   │  descriptor
│ Bar and grill on Colfax              │  subtitle
├──────────────────────────────────────┤
│ ▢ bar    ▢ Denver    ▢ 5 events      │  cellGrid, one strip
├──────────────────────────────────────┤
│ description            links         │  entityBody
└──────────────────────────────────────┘
```

**B. Sign first.** The title comes first, large, above the image, as a storefront sign does; the image runs full width below it, and the cells sit on a frosted strip across the image's bottom edge.

```
 FizzBuzz Bar & Grill
 at Denver
┌──────────────────────────────────────┐
│              photograph              │
│▓▓▓ ▢ bar ▓▓ ▢ Denver ▓▓ ▢ 5 events ▓▓│  cells on BlurBackdrop
└──────────────────────────────────────┘
 description            links
```

**C. Backdrop.** The image is the backdrop of the whole header, darkened, with every part set over it. The boldest, and the hardest to keep legible for a photo the venue chose.

```
┌──────────────────────────────────────┐
│▒▒▒▒▒▒▒▒▒▒▒ photograph, dim ▒▒▒▒▒▒▒▒▒▒│
│▒ FizzBuzz Bar & Grill ▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒│
│▒ ▢ bar  ▢ Denver  ▢ 5 events ▒▒▒▒▒▒▒▒│
│▒ description ▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒│
└──────────────────────────────────────┘
```

### Answers to the Brief, under A

| Question | Answer |
|---|---|
| Flush with the top | Yes. In the LocationApp nothing sits above it, so the photo is the first thing seen. In the base app it sits under `appHeader` as the card does |
| Title first | No. The photo opens; the title sits on the seam, so it still reads in the first view without a scroll |
| Image height | An aspect ratio by container width: about 4:3 on a phone, about 21:9 wide, so a wide screen still shows the title in the first view |
| No image | The header opens with the title and the page's glows alone, with the seam's space kept so the page does not jump |
| Cells | `cellGrid` as it is, one strip on `paper`, no card around the header |
| Description and links | `entityBody` as it is |
| Motion | One moment: the image's existing `FocusInSlow` as it loads. Nothing else moves |
| Alignment | Left aligned, the title's left edge on the body's padding, unlike the card's centered title |

### Choices Made Against the Defaults

- No dark gradient overlay with white text over the photo, the usual hero; the photo dissolves into the page instead, so the venue's own theme does the work.
- No eyebrow label over the title; the descriptor stays under it, as the card has it.
- No card, border or shadow around the hero; it belongs to the page, not to a box on it.

## Steps

1. 🍻 `HeaderBlock` a data class with `HeaderType`; `DefaultLayout`, `blockMenu`, `blockBuilder`, `renderLayout` updated.
2. 🍻 `heroHeader` and `HeroHeaderCss`, layout A.
3. 🍻 `entityHeader`, `headerOf`, `renderHeader` pass the `HeaderType`.
4. 🍻 FizzBuzz's design gains the layout with a hero header, by SQL.
5. 🍻 Compile, dev webpack.
6. 🍻 Documentation: `streetlight.web.layout.md` (Entity Header).
7. Editor switch of `HeaderType`: the next part.

## Decisions

- The field is `headerType`, not `type`: a property named `type` collides with the JSON class discriminator of `LayoutBlock`.
- `headerType` defaults to `Card`, so a stored `HeaderBlock` written as an `object` reads back as a card header.

## Answered

1. Layout A, the seam.
2. The body's width first. The viewport breakout is for a later pass, since it needs the page bodies to give the hero room.
3. The editor switch is the next part.

## Progress

1. `HeaderBlock` and `HeaderType` written.
2. `renderHeader(block, content)` passes `headerType` to `headerOf` for a location, star and galaxy; a medium keeps its own header. `entityHeader` takes `headerType` and calls `pageHeader` or `heroHeader` with the same arguments.

3. `heroHeader`: a column, `container-type: inline-size`. The image is 4:3, 21:9 from 640px, its `img` masked from 55% to transparent. The title column follows with `margin-top: calc(var(--unit) * -10)` when it follows the image, `position: relative` so it paints over it; its `h1` is `clamp(2.5rem, 10cqi, var(--heading-1-size))` at line height 1, with `0 0 32px var(--rho-color)` before the site's `--text-shadow`. Left aligned. `cellGrid` and `entityBody` follow as they are.
4. FizzBuzz's design gains `layout`: `HeaderBlock` with `headerType: Hero`, then the default location tabs, written as the polymorphic JSON of `PageLayout` with jsonb_set, keeping its theme.
5. `web` (js, `locationApp`, test, dev webpack) and `server` compile.

## Reefs

- The JSON written for FizzBuzz uses each block's qualified name as its `type`, which `LayoutBlock` reads without `@SerialName`. Not yet read back by a running server.
- The descriptor of a location is "at", which reads oddly as a line of its own under a large title. Its card shows it the same way, centered in a filigree.
