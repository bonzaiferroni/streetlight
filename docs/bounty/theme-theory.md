# Theme Theory

Transcript of the navigator and Leadline, 2026-12-01, from the start of the theming talk.

## Navigator

Oh, that was not quite the right map either, now their text is dim, it should be full. I hesitate to add lower opacity versions of our entire Palette, our css vars are already a bit unruly. Is there another approach, a modifier that would only impact the opacity of the background?

## Leadline

Aye, there's a clean way, and it needs no new palette vars. CSS can't fade an element's own background directly, but a custom property can carry the share:

- Each palette background class names its color once, as `--palette-bg: var(--magenta-card-bg)`. One shared rule paints all of them with `background-color: color-mix(in srgb, var(--palette-bg) var(--bg-share), transparent)`.
- Declare `--bg-share` with `@property { syntax: '<percentage>'; inherits: false; initial-value: 100% }`. With `inherits: false`, a faded row doesn't fade any palette backgrounds nested inside it.
- A new modifier, `HalfBg { --bg-share: 50%; }`, fades only the background and leaves the text at full strength.

**Questions:**
1. **Scope**: should this cover only the four palette card backgrounds, or also `PrimaryCardBg`, so any colored card can be faded?

## Navigator

matey, that's definitely the shape it wants, or something like it. But an alternative just came to mind. What if we had a BackgroundColor modifier with two args, a ThemeColor or VarColor value type which evaluates to the base id we use, something like --magenta. And it would also take an opacity arg that defaults to 1. 

The inline style that gets applied is something like:
background-color: rgba($color, $opacity);

The reason for --magenta and not --magenta-bg is because we could introduce a similar modifier for the color css property. 

This is a scratch point if there ever was one. But ThemeCss has become downright chaotic, and I've long wanted a better solution. This approach may be able to replace our ColorBg pattern. We could still provide a set of common values for the sake of synchronicity and practicality.

It would mean defining a VarColor for all our candidates, but that's the kind of thing that adds to clarity.

I reckon koala would want its own set, and web might want one too for its app-specific colors, if there are any.

What do you think?

## Leadline

I like it, navigator. It works because our palette vars are already RGB triplets (`--magenta: 236, 46, 106`), which is why `rgba(var(--paper), .6)` works in the bleed. One modifier for `background-color` and a sibling for `color` would replace a whole column of classes and vars.

- **Shape:**
  - `value class ThemeColor(val name: String)` writes `rgba(var(--$name), $opacity)`
  - `BackgroundColor(color, opacity = 1.0)` and `TextColor(color, opacity = 1.0)` apply it as inline style
  - koala gets `object ThemeColors { Magenta, Cyan, Gold, SeaGreen, Primary, Ink, Paper }`, and web adds its own only if it has any
- **Reef, look:** the `*-card-bg` vars aren't tints but an opaque mix over `--card-bg`. `rgba(magenta, .2)` lets whatever is beneath show through, so a migrated card won't look quite the same, and translucency was half of the top-bar blink.
- **Reef, specificity:** inline style beats classes, so a `:hover` or modifier class that changes the background can't override it. Buttons with hover fills want a class, or the var route.
- **Reef, type:** only triplet vars fit. `--card-bg` is a full color, so `ThemeColor` must not wrap it, and the type's name and its KDoc should say so.

My recommendation: start small. Build the modifier and koala's set, use them on the subrows, and migrate the `*Bg` classes as they come up.

**Questions:**
1. **Name**: `ThemeColor` or `VarColor`? The first says what it's for, and the second says how it works. I lean toward `ThemeColor`.

## Navigator

aye, I think the card modifiers will want their own version of this utility, or want consideration in it. I would use those a lot more often if it didn't mean adding so much code, they look great. We have a powerful modifier framework that is just waiting to be used this way. In my less humble moments, I imagine other devs giving a nod of approval. Kotlin is what makes it shine.

We've struck many useful patterns in our css, they each want to be considered as a candidate.

Perhaps instead of a ThemeColor value, it can take a CssColor, also a value type wrapping a string. Then we can create a ColorMix and Rgba utlities that creates the CssColor, following from the shape that it is actually declared in CSS, making its usage both recognizable and typesafe. It's possible kotlin-wrappers have thought of this and have utilities that want to be considered. It's possible we've thought of his and have started similar usage somewhere.

So the Rgba utility is what would take the ThemeColor and the opacity args in your earlier example. It's usage would be something like:

BackgroundColor(Rgba(ThemeColors.Magenta, .5)) to create the modifier here.

What do ye think?

## Leadline

Aye, it's the right shape, navigator, and the kotlin-wrappers got there first: `kotlinx.css.Color` is already a `data class Color(val value: String)`, and koala already uses that package (`pct`, `LinearDimension`, `Flex`). So I'd adopt it instead of making a new `CssColor`.

- **Builders:** add our own `Rgba(color: ThemeColor, alpha)` and `ColorMix(a, share, b)`, both returning `Color`. The wrappers' `rgb()` takes only literal numbers, and they have no `color-mix` at all.
- **Card tints for free:** `ColorMix(Rgba(Magenta, .2), 50.pct, CardBg)` mirrors exactly what `ThemeCss` declares, so the card modifiers become one-liners.
- **Reef:** `Color.withAlpha`, `lighten` and `blend` parse hex and `rgb` literals and break on a `var()`, so we steer clear of them.
- **Baggage:** `Css.BackgroundColor` is a `Property<String>` today. It would become `Property<Color>`, so the type system checks every caller.

**Questions:**
1. **`ThemeColor`**: should non-triplet vars such as `--card-bg` get their own wrapper, so `ColorMix` can take them while `Rgba` can't? I think that's what makes it truly type-safe.

## Navigator

1. aye matey, I'd love for this to be able to absorb as much of our current usage as possible. It seems like we could replace a lot of ThemeCss, and with much more flexible modifiers. Although we don't need to go hog-wild all at once. We could select a certain branch of functionality and prove the shape. It might also inform us on the shape it wants to take.

We can take it one branch at a time. For now we can add the new modifiers and utilities on top, there's redundancy but with the promise of much better flexibility. We can introduce what we need to solve the problem at hand. by my reckoning, that's a Css.BackgroundColorProto = Property<Color> with the intent that it will replace its forebear, which we will do as soon as we prove the shape. And the ThemeColor, ThemeColors, and the other utilities mentioned. After it is proven, we'll methodically chip away at the parts of ThemeCss that want to be converted, and learn from each step. What do you think?

## Leadline

Aye, that's how I'd sail it: prove the shape on one branch, with the new pieces laid on top and the old ones left untouched until the shape holds. The `Proto` suffix marks the intent nicely and makes the later swap a simple rename.

For this patch I'd keep the set small:
- **`Css.BackgroundColorProto`:** a `Property<Color>`.
- **`ThemeColor`:** wraps triplet vars and feeds `Rgba`.
- **`ThemeVar`:** wraps full-color vars such as `--card-bg`, and turns into a `Color` itself.
- **`ThemeColors`:** the four palette colors plus `CardBg`, nothing more yet.
- **`Rgba` and `ColorMix`:** both return `Color`.
- **`Palette`:** gains a `color: ThemeColor`, so a track type can reach its color.

The subrow then reads `Css.BackgroundColorProto.of(ColorMix(trackType.color.color.let { Rgba(it, .2) }, 50.pct, Transparent))`: the card tint mixed half with transparent, text at full strength.

**Questions:**
1. **Tint**: should it be that half-faded card mix, or simply `Rgba(color, .1)`? They're close, but the mix keeps the card's theme-aware base.

## Navigator

aye matey, I'm excited to see what ye forge. Let's keep it to just the functionality we need for the notation rows. We discussed much more which will come next. By my reckoning we don't need the full color vars that --card-bg will want just yet. Smaller edits are much easier to parse conceptually. But if I'm missing something, go ahead and roll it in.

1. I was under the impression the rows are currently flat. Could they just use the Rgba utility?

## Leadline

The first branch is forged, navigator. Nothing compiled yet.

- **`ThemeColor.kt` (koala):** `ThemeColor`, a value class wrapping a triplet var name. `ThemeColors` holds the four palette colors, and `Rgba(color, alpha)` returns a `kotlinx.css.Color`.
- **`Css.BackgroundColorProto`:** a `Property<Color>`, with a `td:` noting it replaces `BackgroundColor` once the shape is proven.
- **`Palette`:** gains `color: ThemeColor`, so a track type can reach its color.
- **Notation rows:** `Css.BackgroundColorProto.of(Rgba(track.trackType.color.color, .1))`. They're flat, so plain `Rgba` serves, and the text stays at full strength.

The `.1` is a first guess, open to tuning by eye.

## Navigator

matey, it is brilliant, this works great. I can't wait to see how it evolves as we continue to apply.

As ye may have suspected, I lost the plot a little bit on the path we took to get the palette colors we are using. I had forgotten they use a color mix, I thought we were just using the straight Rgb values. I tweaked it up to .5 since that was what we were aiming for and it was much brighter than expected. But to be honest. it didn't look bad. I think the colors do want to be brighter here. What's not clear to me is how they should interact with paper. But let's give them their original appearance for now, and we can consider how to brighten them after. I'll need your guidance on how to make it happen, if we had just one theme to support it would be easier, but they need to look good in both day and night theme variants.

## Leadline

Aye, navigator. Here's the map.

- **Original look:** the palette tint is `color-mix(in srgb, rgba(c, .2) 50%, var(--card-bg))`, which is about 10% color laid over the theme's own card and fully opaque. Our proto would need two more pieces for it: `ColorMix`, and `ThemeVar` for `--card-bg`, the full-color var we deferred.
- **Both themes:** the mix is what keeps it right in both themes. `--card-bg` differs between day and night, so the tint always sits on the card of the current theme, never on whatever lies beneath. Plain `Rgba` is translucent, which is why `.5` came out so bright.
- **Brighter later:** raise the color's share in the mix, for example `ColorMix(Rgb(c), 25%, CardBg)`. Color looks stronger over the dark card than over the light one, so if the shares need to differ, a theme var for the share (set per theme) keeps one modifier serving both.

**Questions:**
1. **Original**: by "original", do you mean the same tint as the track's head row, or that tint faded by half as we first aimed? The second needs a further `ColorMix(…, 50%, transparent)` around it.

## Navigator

1. yeah, what we were going for when we realized that dimming the entire row wasn't going to work. It should take the track color as applied to the track row and be half the opacity of that. It's possible it doesnt' even want an opacity change, maybe it wants to be opaque. Our new utilities will give us the flexibility. But the opacity is fine for now, it will just be a difference of args.

## Leadline

The subrows now take the head row's tint at half strength, navigator. Nothing compiled yet.

- **New utilities in `ThemeColor.kt`:**
  - `ColorMix(color, share, other)` writes `color-mix(in srgb, …)` and returns a `Color`
  - `ThemeVar` wraps full-color vars, and `ThemeVars.CardBg` is the first of them
- **Subrows:** a small `halfTintOf(palette)` in `musicEditor.kt` mixes the track's card tint, `Rgba(c, .2)` taken 50% over `CardBg`, half with transparent. Making them opaque later is just a change of arguments.

## Navigator

great, matey. This is exactly what I was going for for the background, and now the text is fixed. We're back to where we intended to be. Let's work on getting them looking nice here which will inform the utilities. Then we'll start tackling the scratch point. 

Alright, I need your take on this, and maybe it will come to bear on the utilities. There's no obligation to keep doing things the same way we are doing them. We have the two theme variants, but we want colors that are percieved as bright here. That's been difficult to achieve with the current set of ideas we are using, and the biggest reason is the text. In day mode it is black, in night mode it is white. We've solved this problem for buttons, they do have a different appearance that is balanced for the variant, but the text remains white. It's the non-button context that has been a challenge. I believe we do have some modifiers that set the text to invariant-white for a container, if so, part of the problem is we've just never really focused on solving this problem. It might be a container modifier is actually what we want. And there's no guarantee that invariant white is the right solution here. I believe when I've tried it before I ran up against some issue, because our current coloring system is not very flexible.

So first let's figure out, what's the best way to make backgrounds look both bright and balanced in both variants. We have the softer colors for the backgrounds. Brighter content is exactly what we want, to provide some distinction. 

It's our overview colors and our track colors here we are looking at. Where would you start?

## Leadline

I'd stop letting the theme choose the text on colored surfaces, and let the surface choose it. A bright fill reads as bright because it looks the same in both themes, the way our buttons mostly do. Its text should then follow the fill's own lightness: cyan, gold and sea green are light hues that want dark text, while magenta can carry white. White on bright cyan or gold will never pass contrast, which may be the issue you ran into before.

- **Container modifier:** something like `Surface(palette)` sets the fill and also redefines `--ink` for its subtree to the surface's own ink. That's the part a white-text modifier misses. Our CSS draws so much from `rgb(var(--ink))`, including staff lines, rests, outlines and `OpacityLow` text, that a local `--ink` brings everything inside along, not just the text.
- **Kotlin does the math:** `Palette.rgb` holds literal colors, so each entry's ink can be computed once from its luminance (`Palette.ink`), with no hand-tuned table.
- **Per theme:** the same fill in both themes, perhaps a touch deeper in day mode so it holds against paper. If it needs that, it's one theme var for the share.
- **Where I'd start:** one overview cell, filled with `Rgba(color, 1.0)` plus the local `--ink`. Compare day and night side by side, then tune the share and the ink before spreading it to the track rows.

The utilities stay as they are: `Surface` would be the first container-level modifier built from them.

**Questions:**
1. **Prototype**: shall I rig that single overview cell so you can judge it in both themes?

## Navigator

1. aye, let's see what you have in mind. We're on the same page.

## Leadline

The surface is rigged on the overview's notation cells, navigator, ready for you to judge in both themes. Nothing compiled yet.

- **`surfaceOf(palette)`:** a prototype marked `td:` in `musicOverview.kt`. It fills the cell with the palette color at full strength, the same in both themes, and sets `--ink`, `--ink-fg` and `color` locally.
- **Ink:** chosen in Kotlin from the fill's relative luminance. A fill above 0.18 gets the day ink (`Koala.paper * 2`), and a darker one gets the night ink.
- **Reef:** derived vars such as `--ink-fg` and `--outline-*` resolve their `--ink` at `:root`, so a local `--ink` alone doesn't move them. That's why `--ink-fg` is set again. Anything inside that uses the other derived vars won't follow until those are redeclared too, which may be what tripped earlier attempts.

By the numbers, all four palette colors come out light enough for dark ink, magenta just barely.

## Navigator

aye matey, interesting. So you are using the concept of a Surface, which so far we haven't touched in koala/Streetlight, but I've used it and found it helpful in other theming frameworks. What's your understanding of a surface, is it a combination of properties like background and foreground, or is it something else?

## Leadline

A surface is a context, not just a background and foreground pair. It's a region that sets its fill and redefines the color roles for everything inside: the ink, dim ink, outlines, icons, and even disabled text. Content inside then needs no idea where it sits. A component asks for "the ink" and gets the surface's ink. Material's "surface" and "on-surface" roles work the same way, with surfaces able to nest.

The difference from a bg+fg class is scope. A pair colors one element, while a surface re-points the tokens its whole subtree reads. In our CSS, that means redeclaring the ink family (`--ink` and everything derived from it) on the container. That's where the prototype is still thin: it covers `--ink` and `--ink-fg` but not the outlines and the rest.

## Navigator

aye, very helpful. and I notice you have a few different foreground properties, SurfaceInk, SurfaceInkFg, and SurfaceColor, what does each contribute?

## Leadline

- **`SurfaceInk` (`--ink`):** the surface's ink as an RGB triplet. Anything inside that writes `rgb(var(--ink))` or `rgba(var(--ink), a)` reads it directly, such as the staff, bars and ledgers in `MeasureCss`.
- **`SurfaceInkFg` (`--ink-fg`):** `rgb(var(--ink))` declared again. The root resolved `--ink-fg` against the root's `--ink`, and children inherit that resolved color, so classes such as `NightInk` and the zen button's `color: var(--ink-fg)` would keep the theme's ink without it.
- **`SurfaceColor` (`color`):** the text itself. `color` is also inherited as a resolved value, from the body's theme ink, so the surface has to set it to make its own text and `currentColor` follow.

The two redeclarations make up for the same CSS rule: a variable resolves where it's declared, not where it's used. A koala `Surface` would bundle them, together with the outline vars and the rest of the ink family.

## Navigator

So -Ink sets the Rgb, -InkFg sets how it is applied... resolved with the root value? And then I'm not extra clear on how that is different from -Color. What would we lose if we only had one of these?

## Leadline

Close. `--ink-fg` is a named color that classes refer to. At the root it's declared as `rgb(var(--ink))`, and it gets resolved there, once, using the root's ink. `color` is the property that actually paints text. It doesn't read `--ink-fg` unless a rule tells it to, and it inherits whatever color the body resolved.

With only one of them:
- **Only `--ink`:** the staff and outlines that use `rgb(var(--ink))` follow the surface, but the text and every `var(--ink-fg)` user keep the theme's ink.
- **Only `--ink-fg`:** classes that use it follow, but the plain text and the staff lines don't.
- **Only `color`:** the text and `currentColor` follow, but everything drawn from the vars stays on the theme's ink.

There's a simpler shape: declare the ink family (`--ink-fg`, the outlines, `color: var(--ink-fg)`) on `:root, .surface` rather than on `:root` alone. A surface's inline style then sets only `--ink` and the fill, and everything derived re-resolves under it, because the `.surface` class declares it again right there.

## Navigator

Interesting, matey. The intuitive part is not yet jumping out at me, but sometimes it has a delay. Let me try to work through it, and if I end up settling on a similar idea in different terms don't hold it against me, that's just how I come around sometimes. 

I'll talk out the start of what I was envisioning.

At the moment we using a few different ideas. We have ink and paper, which account for the majority of content. It could theoretically be assigned any color, but the default Ink is near-white at night, near-black at day. So at the moment, ink refers to a specific color, that appears to be one difference in the approach. In the surface approach you've shown, ink refers to the foreground property. Do I have that right?

Likewise with paper. In koala's current theming framework, it refers to a specific color. We kept the property name background, although I recognize theming frameworks like Material like to call the property paper. 

The reason for this divergence is two-fold. First, if paper and ink become the properties, what do we actually call the default colors? I could never figure that out. I'd like to know what Material does, what does it call its most widely used foreground for text? 

And do I have my understanding of Material correct? I recognize the distinction I've made is a bit thorny, even in koala it is a property in the sense that it can be set. But it is a property of the theme, a specific color, not a property of the surface, which will change depending on the surface.

## Leadline

You have it right. Today koala's `ink` names one theme color, near-white at night and near-black by day. In the surface approach, `ink` names a role: the foreground of whatever surface you're standing on, which changes with the surface.

On Material:
- **Main text color:** **on-surface**, with **on-surface-variant** for secondary text. Every fill role has an "on-" partner: `primary`/`on-primary`, `primary-container`/`on-primary-container`, and a `surface-container` ladder from lowest to highest.
- **"Paper"** is MUI, the React library, which uses `palette.background.paper` and `text.primary`. It isn't Material itself.
- **Your naming knot:** Material solves it with two layers.
  - **Reference tokens** name specific colors by palette and tone, such as `neutral10` or `neutral90`. These are your "default colors".
  - **System tokens** name roles (`surface`, `on-surface`), and each theme maps them to reference tokens. In the light theme `on-surface` is `neutral10`, and in the dark theme `neutral90`.

So your distinction is the very one Material draws. In those terms, koala's `ink` is already halfway a role, since it flips with the theme, but it's a role of the theme rather than of a surface. The specific colors underneath it have no names of their own yet, which is what makes naming them so hard.

## Navigator

Aye, very helpful matey. And that's the other reason I settled on this shape. Material imagines everything in the UI is paper and ink, and that does have a certain intuitive appeal. But I also think it leads to boring UIs, which Material has been criticized for. I personally hate it, ye probably noticed we don't even import it. Don't get me wrong, I think it made huge strides in evolving our concept of a design language, and I've obviously borrowed many of its ideas. But not wholesale.

I like to think of my UI as paper and ink *and other stuff*. I wanted my buttons to feel like buttons on the control panel of a nuclear reactor or rocket control center, glowing with a backlight (at least at night). Not just another color of paper. Likewise with these other surfaces. I'm not sure what they would be, but I want a rich idea space to draw from. 

The naming issue for the default color is real too. It is more evocative for me to think of drawing in ink than drawing in neutral. For the different colors like accent/primary, I think of drawing in light, text like you might find on a magic scroll, at least at night. Tempered in presentation of course, it is very easy to go overboard on flashy ideas that compromise clarity. Clarity is still a higher concern than glamour.

So that's a lot of discussion for a relatively basic decision, what do we call the properties. I think we'll stick with foreground and background. That would probably seem to a Material designer boring. But the generic names there give us room to define our surfaces with concepts other than paper (while still retaining it as a member).

## Leadline

That holds well, navigator, and it untangles the knot. **Foreground** and **background** are the roles a surface sets. **Ink**, **paper** and **light** stay as specific colors, the names you draw with. A surface is then whatever pairs a background with a foreground: paper with ink, a backlit panel with light, and whatever comes later. Paper isn't the only option, just one of them.

This changes the prototype: what it overrides is a role, so it would set `--fg` and `--bg`, not `--ink`. That means our CSS would read the role where it now reads ink directly, for example `rgb(var(--fg))` in the staff lines, so the colors keep their names and the surfaces do the choosing.

## Navigator

Great matey, that's a big part to have out of the way. And all of this discussion has been helpful for me to bring back to the surface (no pun intended) all the ideas that went into theming so far, they were added over a certain period of time. And I reckon this could inform the beginning of a document that describes the theming ideas.

I think if we adopt the concept of a surface we'll call it a Material, it reminds me of Unity, which provides a very rich conceptual space for the same ideas. But let's hold off on adopting it until it solves an actual problem that we have, which may come to bear soon enough.

One thing is clear, now that the color utilities are moving from CSS to Kotlin, we do want data structures that make them easy. A few have already shown up, like Palette. Our final set should be simple and not redundant with other structures, so it is possible Palette will become Material, or Material may draw from it.

So we have at least two materials already, Card (which is a combination of paper/ink) and Button. They don't have a formal declaration, but the concepts are all there in our theming. We've started to explore the concept of different flavors of card, like a PrimaryCard. There's also another concept that we've used, colorScheme. It alters the foreground when it is set. I reckon this would want to be another property on Material, if we adopt it.

And we don't need to define every applicatin of foreground/background in terms of Material. For example, the headings of forms take the system color, a color we reserve to communicate certain ideas we want to remain fixed across user themes to make them recognizable in the context of any theme. Users can set primary/accent, but system remains fixed.

Other color ideas:
-primary: the most common color in the UI that's a provides distinction from ink.
-accent: a color we reserve for special use, most often to communicate some kind of permanent change, or to guide users forward in a process.
-secondary: usually used to go back in a process, not well fleshed out. I'm not a fan of "secondary", perhaps it could be changed to "revert".
-valid: communicates an "all signals clear" idea, a green light to go forward
-caution: a not-yet-valid state
-error: an invalid state
-danger: communicates something may be lost or irreversible

And there are a few others less fleshed out which ye can see in ThemeCss. 

So, let's take this in baby steps and see if we arrive at a situation where we want a Material. 

Back to the problem at hand, here we are trying to figure out what these things in the music table are, and whether they want a material. UIs that I have admired use a wide set of colors in a situation that needs a wide set of distinction, often to represent different types. That's what we are doing here. We've already done this in one form to show different types of entities, our feedSection provides the richest example. But that is app-specific, I wanted a generic way to do the same thing, which is what inspired Palette. And it only has four colors now, but that was always intended to grow.

So perhaps the material here could be Paint, at least in concept, and maybe eventually with a formal type. It has a few different requirements: 

1. Look bright (with balance) in both the day and night theme variants.
2. Hold text with clarity.

And it's role is simple: Communicate type.

We use colors different colors somewhat sparingly, 95% of it is accent/primary. But here is where we diverge, two colors are not enough distinction for many different types.

So on to practical matters, what's the best way to create the colors from our palette? We are currently using color-mix, and that might be the best way to start. We need to mix some color with our type color, probably paper, but I'm open to ideas. I'm hoping your rich access to knowledge about color theory will be a source of inspiration. 

I'm looking at the ColorMix utility ye already forged, certainly an overload we will want to keep. But it seems like here we need to mix a ThemeColor with a Theme color, is that your reckoning?

And I'm also wondering about the share property, I see it is a LinearDimension. That's typically our percentage, aye? That can be other dimensions?

## Leadline

Aye, navigator. Your questions first:

- **ThemeColor with ThemeColor:** no new overload needed. `Rgba` already turns a ThemeColor into a `Color`, so `ColorMix(Rgba(Magenta), 60.pct, Rgba(Paper))` works today, as long as paper is held as an RGB triplet.
- **Share:** that's a reef. `LinearDimension` also takes `px`, `em` and the like, but `color-mix` only accepts a percentage. A plain `Int` for the percent would be the more honest type.

Where I'd start with Paint is lightness, not mixing. `oklch(from rgb(var(--magenta)) L c h)` keeps each color's hue and sets one perceived lightness for all of them. Every Paint then reads equally bright, a single ink holds text on all of them, and the luminance switch goes. Each theme sets its own `L`.

If you'd rather keep mixing, do it in `oklch`, not `srgb`. Mixes in `srgb` turn muddy.


**Questions:** 1. **`Paint`**: try fixed-lightness oklch on the overview cells?
