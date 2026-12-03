package koala.modifier

import kotlinx.css.px

// Opacity
val OpacityHigh = Class("opacity-high")
val OpacityHalf = Class("opacity-half")
val OpacityLow = Class("opacity-low")

// Glow
val GlowShadow = Class("glow-shadow")
val AntiShadow = Class("anti-shadow")
val GlowBackground = Class("glow-background")
val SpinLoop = Class("spin-loop")
val FadeLoop = Class("fade-loop")

// Shape
val CircleShape = Class("circle-shape")

// Border Radius
val BorderDashed2Px = Class("border-dashed")
val BorderSolid2Px = Class("border-solid")
val BorderRadiusTop1 = Class("border-radius-top-1")
val BorderRadiusBottom1 = Class("border-radius-bottom-1")
val Outline = Class("outline-solid")
val OutlineLow = Class("outline-low")
val OutlineHigh = Class("outline-high")
val OutlineEditorFg = Class("outline-editor-fg")
val Chopped = Class("chopped")

// Border
val SideBorder = Class("side-border")
/** A bottom border in the color of a filigree's rule. */
val BorderBottom2Px = Class("filigree-border-bottom")

// Color
val Accent = Class("accent")
val AccentFg = Class("accent-fg")
val Primary = Class("primary")
val Editor = Class("editor")
val PrimaryFg = Class("primary-fg")
val PrimaryLightFg = Class("primary-light-fg")
/** Text in a gradient from the accent to the primary foreground, left to right. */
val AccentPrimaryGradientFg = Class("accent-primary-gradient-fg")
val WhiteFg = Class("white-fg")
val SystemFg = Class("editor-fg")
val ErrorFg = Class("error-fg")
val SeaGreenFg = Class("sea-green-fg")
val GoldFg = Class("gold-fg")
val CyanFg = Class("cyan-fg")
val MagentaFg = Class("magenta-fg")
val CautionFg = Class("caution-fg")
val ValidFg = Class("valid-fg")
val InkDimFg = Class("dim")
val ColorSchemeFg = Class("color-scheme-fg")
val ColorSchemeBg = Class("color-scheme-bg")
val PaperGradientBg = Class("paper-gradient-bg")
val CardGradientBg = Class("card-gradient-bg")
val InkGradientBg = Class("ink-gradient-bg")
val Zen = Class("zen")
val Secondary = Class("secondary")
val Danger = Class("danger")
val Selected = Class("selected")
val Valid = Class("valid")
val Required = Class("required")
val NightInk = Class("night-ink")

// Overflow
val OverflowHidden = Class("overflow-hidden")
val OverflowWrapAnywhere = Class("overflow-wrap-anywhere")
val OverflowClip = Class("overflow-clip")
val OverflowXHidden = Class("overflow-x-hidden")
val OverflowYAuto = Class("overflow-y-auto")
val OverflowYScroll = Class("overflow-y-scroll")
val OverscrollBehaviorContain = Class("overscroll-behavior-contain")
val ScrollbarWidthNone = Class("scrollbar-width-none")

// Background
val PrimaryBg = Class("primary-bg")
val PrimaryCardBg = Class("primary-card-bg")
val MagentaCardBg = Class("magenta-card-bg")
val CyanCardBg = Class("cyan-card-bg")
val GoldCardBg = Class("gold-card-bg")
val SeaGreenCardBg = Class("sea-green-card-bg")
val SystemBg = Class("system-bg")
val InkBg = Class("ink-bg")
val PaperBg = Class("paper-bg")
val ZenBg = Class("zen-card-bg")
val CardBg = Class("card-bg")
val VoidBg = Class("void-bg")
/** The night card background, in both themes. */
val CardStaticBg = Class("card-static-bg")
val HeavyCardBg = Class("heavy-card-bg")
/** Children on a zen background, divided by 2px gaps. */
val ZenGrid = Class("zen-grid")
val BackgroundImage = Class("background-image")
val HoverBg = Class("hover-bg")
val BlurBackdrop = Class("blur-backdrop")
val BlurBackdropBig = Class("blur-backdrop-big")
/** Paper lit by the page's glows, each pooling on the edge its direction from the page's center points to. */
val ShineBg = Class("shine-bg")
val LightedBg = Class("lighted-bg")
val AccentBg = Class("accent-bg")
val SchemeBg = Class("scheme-bg")

// Transform
val FlipX = Class("flip-x")

// Shadow
val MoonShadow = Class("moon-shadow")
val MoonShadowText = Class("moon-shadow-text")
val MoonDropShadow = Class("moon-drop-shadow")
val AccentHalo = Class("accent-halo")

// Button
val ButtonPadding = Class("btn-padding")
val ButtonBorderRadius = Class("btn-border-radius")

// Misc
val FadeBottom = Class("fade-bottom")
val GradientDarkBottom = Class("gradient-dark-bottom")
val VignetteOver = Class("vignette-over")
val PointerEventsAuto = Class("pointer-events-auto")
val PointerEventsNone = Class("pointer-events-none")
val AspectAuto = Class("aspect-ratio-auto")

// defined in stylesheet
val DayTheme = Class("day-theme")
val Focus = Class("focus")
val Clickable = Class("clickable")

object DisplayStyle {
    val StrongBlur = Blur(10.px)
    val StrongerBlur = Blur(18.px)
}

// language="CSS"
val DisplayCss get() = with(DisplayStyle) {"""
/* Opacity */
$OpacityHigh { opacity: var(--opacity-high); }
$OpacityHalf { opacity: var(--opacity-half); }
$OpacityLow  { opacity: var(--opacity-low); }

/* Shape */
$CircleShape {
    border-radius: 50%;
    overflow: hidden;
    aspect-ratio: 1 / 1;
    width: 100%;
}

/* Border Radius */
$BorderDashed2Px     { border:        2px dashed var(--outline-mid-fg); }
$BorderSolid2Px      { border:        var(--outline-mid); }
$BorderRadiusTop1    { border-radius: var(--curve-unit) var(--curve-unit) 0 0; }
$BorderRadiusBottom1 { border-radius: 0 0 var(--curve-unit) var(--curve-unit); }
$Outline             { outline:       var(--outline-mid); outline-offset: -2px; }
$OutlineLow          { outline:       var(--outline-low); outline-offset: -2px; }
$OutlineHigh         { outline:       var(--outline-high); outline-offset: -2px; }
$OutlineEditorFg     { outline:       2px solid var(--system-fg); outline-offset: -2px; }

$Chopped {
    --chop: var(--unit-8);
    clip-path: polygon(var(--chop) 0, 100% 0, 100% calc(100% - var(--chop)), calc(100% - var(--chop)) 100%, 0 100%, 0 var(--chop));
}

/* Border */
$SideBorder { border-left: ${KoalaVar.OutlineLow}; border-right: ${KoalaVar.OutlineLow}; }
$BorderBottom2Px { border-bottom: 2px solid color-mix(in srgb, currentColor 25%, transparent); }

/* Color */
$AccentFg        { color:            var(--accent-fg); }
$PrimaryFg       { color:            var(--primary-fg); }
$PrimaryLightFg  { color:            var(--primary-light-fg); }
$WhiteFg         { color:            white; }
$SystemFg        { color:            var(--system-fg); }
$ErrorFg         { color:            var(--error-fg); }
$CautionFg       { color:            var(--caution-fg); }
$ValidFg         { color:            var(--valid-fg); }
$SeaGreenFg      { color:            var(--sea-green-fg); }
$GoldFg          { color:            var(--gold-fg); }
$CyanFg          { color:            var(--cyan-fg); }
$MagentaFg       { color:            var(--magenta-fg); }
$InkDimFg        { color:            rgba(var(--ink), 0.6); }
$ColorSchemeFg   { color:            var(--color-scheme, currentColor); }
$ColorSchemeBg   { background-color: var(--color-scheme, currentColor); }
$PaperGradientBg { background:       ${fadeRight(Rgba(KoalaVar.Paper, .8), 0, 100)}; }
$CardGradientBg  { background:       ${fadeRight(KoalaVar.CardBg.color, 0, 100)}; }

$LightedBg       { background:       var(--gold-gradient-bg); }
$AccentBg        { background:       var(--accent-gradient-bg); }

$SchemeBg {
    background: radial-gradient(circle farthest-side,
        color-mix(in srgb, var(--color-scheme) 25%, var(--paper-bg)), 70%,
        color-mix(in srgb, var(--color-scheme) 15%, var(--paper-bg)));
}

$InkGradientBg {
    background: color-mix(in srgb, currentColor 50%, transparent);
    mask-image: ${fadeRight(Rgba(KoalaVar.Ink, .3), 0, 75)};
}

$AccentPrimaryGradientFg {
    background-image: linear-gradient(to right, var(--accent-fg), var(--primary-fg));
    background-clip: text;
    color: transparent;
}

$NightInk { color: var(--white-fg); }

/* Overflow */
$OverflowHidden            { overflow:            hidden; }
$OverflowWrapAnywhere      { overflow-wrap:       anywhere; }
$OverflowClip              { overflow:            clip; }
$OverflowXHidden           { overflow-x:          hidden; }
$OverflowYAuto             { overflow-y:          auto; }
$OverflowYScroll           { overflow-y:          scroll; }
$OverscrollBehaviorContain { overscroll-behavior: contain; }
$ScrollbarWidthNone        { scrollbar-width:     none; }

/* Background */
$PrimaryBg     { background:       var(--primary-gradient-bg); }
$PrimaryCardBg { background-color: var(--primary-card-bg); }
$MagentaCardBg { background-color: var(--magenta-card-bg); }
$CyanCardBg    { background-color: var(--cyan-card-bg); }
$GoldCardBg    { background-color: var(--gold-card-bg); }
$SeaGreenCardBg { background-color: var(--sea-green-card-bg); }
$SystemBg      { background-color: var(--system-bg); }
$InkBg         { background-color: var(--ink-bg); }
$PaperBg       { background-color: var(--paper-bg); }
$ZenBg         { background:       var(--zen-bg); }
$CardBg        { background:       var(--card-bg); }
$VoidBg        { background:       var(--void-bg); }
$CardStaticBg  { background:       rgba(var(--black), .4); }
$HeavyCardBg   { background:       rgba(var(--paper), .8); }

$ZenGrid       { gap: 2px; }
$ZenGrid > *   { background: var(--zen-bg); }

$BlurBackdrop {
    backdrop-filter: ${StrongBlur};
    -webkit-backdrop-filter: ${StrongBlur};
}

$BlurBackdropBig {
    backdrop-filter: ${StrongerBlur};
    -webkit-backdrop-filter: ${StrongerBlur};
}

/* the lights paint a layer behind the content, so the flux turns their hue alone */
$ShineBg {
    position: relative;
    isolation: isolate;
    background-color: color-mix(in srgb, var(--ink-fg) 10%, var(--paper-bg));
}

$ShineBg::before {
    content: "";
    position: absolute;
    inset: 0;
    z-index: -1;
    border-radius: inherit;
    background: ${shineGradient("rho")}, ${shineGradient("beta")}, ${shineGradient("gamma")};
    animation: var(--color-flux);
    transition-property:
        --rho-color, --rho-shine-x, --rho-shine-y, --rho-radius,
        --beta-color, --beta-shine-x, --beta-shine-y, --beta-radius,
        --gamma-color, --gamma-shine-x, --gamma-shine-y, --gamma-radius;
    transition-duration: ${KoalaTheme.ThemeTransitionSeconds}s;
    transition-timing-function: var(--magic-cubic-bounce);
}

/* Transform */
$FlipX { transform: scaleX(-1); }

/* Shadow */
$MoonShadow     { box-shadow:  var(--moon-shadow); }
$MoonShadowText { text-shadow: var(--moon-shadow-text); }
$MoonDropShadow { filter:      var(--moon-drop-shadow); }
$AccentHalo     { box-shadow:  0 0 1rem 0 color-mix(in srgb, var(--accent-fg) 10%, transparent); }

/* Button */
$ButtonPadding      { padding:       ${ButtonStyle.BtnPadding}; }
$ButtonBorderRadius { border-radius: ${ButtonStyle.BtnBorderRadius}; }

/* Misc */
$FadeBottom {
    -webkit-mask-image: linear-gradient(to bottom, black 0, black calc(100% - 1rem), transparent 100%);
    mask-image: linear-gradient(to bottom, black 0, black calc(100% - 1rem), transparent 100%);
}

$GradientDarkBottom {
    background: linear-gradient(to bottom, transparent 50%, rgba(0, 0, 0, 0.7) 100%);
}

$VignetteOver { position: relative; }

$VignetteOver::after {
    content: "";
    position: absolute;
    inset: 0;
    box-shadow: var(--vignette-shadow);
    pointer-events: none;
}

$PointerEventsAuto { pointer-events: auto; }
$PointerEventsNone { pointer-events: none; }
$AspectAuto        { aspect-ratio:   auto; }
"""}

/**
 * The gradient [light] casts on a [ShineBg], read from its glow's custom properties, as `rho`: an ellipse whose
 * radii are [KoalaTheme.ShineSpread] times the glow's radius as a percentage of the surface's width and of its height.
 */
private fun shineGradient(light: String): String {
    val radius = "calc(var(--$light-radius) * ${KoalaTheme.ShineSpread}%)"
    val color = "rgb(from var(--$light-color) r g b / calc(alpha * ${KoalaTheme.ShineIntensity}))"
    return "radial-gradient(ellipse $radius $radius at var(--$light-shine-x) var(--$light-shine-y), $color, transparent)"
}
