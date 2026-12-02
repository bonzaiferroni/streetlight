@file:Suppress("CssInvalidPseudoSelector", "CssInvalidHtmlTagReference", "CssInvalidPropertyValue")

package koala.modifier

// language="CSS"
val ThemeCss get() = with(Koala) { """
:root {
    ${KoalaVar.Paper.set(Koala.paper)}
    ${KoalaVar.Ink.set(Koala.ink)}
    ${KoalaVar.White.set(Koala.ink)}
    ${KoalaVar.Black.set(Koala.paper)}
    ${KoalaVar.WhiteFg.set(KoalaVar.White)}
    ${KoalaVar.BlackBg.set(KoalaVar.Black)}
    ${KoalaVar.InkFg.set(KoalaVar.Ink)}
    ${KoalaVar.PaperBg.set(KoalaVar.Paper)}
    
    /* color-mix(in srgb, var(--paper-bg) 95%, var(--ink-fg)); */
    ${KoalaVar.BodyBg.set(KoalaVar.PaperBg)}
    ${KoalaVar.CardBg.set(KoalaVar.Paper, .4)}
    ${KoalaVar.InkBg.set(KoalaVar.Ink, .05)}
    ${KoalaVar.DialogBg.set(KoalaVar.Paper, .8)}
    ${KoalaVar.ZenBg.set(KoalaVar.Paper, .25)}
    ${KoalaVar.TabsBg.set(KoalaVar.Paper, .5)}
    ${KoalaVar.InkDim.set(KoalaVar.Ink, .8)}
    ${KoalaVar.InkDisabled.set(ColorMix(KoalaVar.InkFg, 50, KoalaVar.PaperBg))}
    
    --outline-low-fg: rgba(var(--ink), .1);
    --outline-mid-fg: rgba(var(--ink), .2);
    --outline-high-fg: rgba(var(--ink), .5);
    --outline-low: 2px solid var(--outline-low-fg);
    --outline-mid: 2px solid var(--outline-mid-fg);
    --outline-high: 2px solid var(--outline-high-fg);
    
    /* sky */
    --sky-lightness: .48;
    --sky-chroma: .07;
    
    --gray: $gray;
    --gray-fg: rgb(var(--gray));
    --gray-bg: color-mix(in srgb, var(--gray-fg) 50%, var(--paper-bg));
    
    --void-bg: color-mix(in srgb, var(--paper-bg) 89%, var(--ink-fg));
    --void-border: color-mix(in srgb, var(--void-bg) 90%, var(--ink-fg));
    
    --ink-shadow: 0 1px 2px rgba(var(--paper), 0.8), 0 0 6px rgba(var(--paper), 0.6);
    --moon-shadow: 0 0 4px 4px rgba(0, 0, 0, 0.05), 0 0 12px 12px rgba(0, 0, 0, 0.05);
    --moon-shadow-inset: 0 0 4px 4px rgba(0, 0, 0, 0.05) inset, 0 0 8px 8px rgba(0, 0, 0, 0.02) inset;
    --moon-shadow-text: 0px 2px 4px var(--paper-bg), 0px 2px 8px var(--paper-bg);
    --moon-drop-shadow: drop-shadow(0px 4px 4px var(--paper-bg));
    --text-shadow: 0 1px 2px var(--paper-bg), 0 0 4px var(--paper-bg);
    --btn-text-shadow: 0 1px 2px rgba(0, 0, 0, 0.8), 0 0 6px rgba(0, 0, 0, 0.6);
    --zen-button-shadow: 0 0 20px 5px rgba(0, 0, 0, 0.1) inset;
    --vignette-shadow: 0 0 100px rgba(0, 0, 0, 0.4) inset;
    --input-shadow: 0 1px 2px rgba(0, 0, 0, 0.4), 0 0 6px rgba(0, 0, 0, 0.3);
    --neumo-shadow: 6px 6px 12px 0 rgba(0, 0, 0, 0.15), 2px 2px 4px 0 rgba(0, 0, 0, 0.1), 
        -6px -6px 12px 0 rgba(255, 255, 255, 0.7), -2px -2px 4px 0 rgba(255, 255, 255, 0.5);
            
    --vignette-gradient: radial-gradient(ellipse at center, transparent 50%, rgba(0, 0, 0, 0.3) 100%);
    
    --primary: $primary;
    --secondary-button: var(--gray-bg);
    
    --accent: $accent;
    
    --red: $red;
    --red-fg: color-mix(in srgb, rgb(var(--red)) 75%, rgb(var(--ink)));
    --danger-fg: color-mix(in srgb, rgb(var(--red)) 75%, rgb(var(--ink)));
    --danger-bg: color-mix(in srgb, rgb(var(--red)) 75%, rgb(var(--paper)));
    --error-bg: color-mix(in srgb, rgb(var(--red)) 25%, rgb(var(--paper)));
    --error-fg: color-mix(in srgb, rgb(var(--red)) 75%, rgb(var(--ink)));
    
    --sea-green: $seaGreen;
    --sea-green-fg: color-mix(in srgb, rgb(var(--sea-green)) 50%, rgb(var(--ink)));
    --sea-green-card-bg: color-mix(in srgb, rgba(var(--sea-green), .2) 50%, var(--card-bg));

    --green: $green;
    --green-fg: color-mix(in srgb, rgb(var(--green)) 25%, rgb(var(--ink)));
    --valid-bg: color-mix(in srgb, rgb(var(--green)) 33%, rgb(var(--paper)));
    --valid-fg: color-mix(in srgb, rgb(var(--green)) 75%, rgb(var(--ink)));
    --success-bg : color-mix(in srgb, rgb(var(--green)) 25%, rgb(var(--paper)));
    
    --yellow: $yellow;
    --yellow-fg: color-mix(in srgb, rgb(var(--yellow)) 25%, rgb(var(--ink)));
    --required-bg: color-mix(in srgb, rgb(var(--yellow)) 33%, rgb(var(--paper)));
    --caution-fg: color-mix(in srgb, rgb(var(--yellow)) 75%, rgb(var(--ink)));
    
    --gold: $gold;
    --gold-fg: color-mix(in srgb, rgb(var(--gold)) 75%, rgb(var(--ink)));
    --gold-bg: radial-gradient(circle farthest-side,
        color-mix(in srgb, var(--gold-fg) 25%, var(--paper-bg)), 70%,
        color-mix(in srgb, var(--gold-fg) 15%, var(--paper-bg)));
    --gold-card-bg: color-mix(in srgb, rgba(var(--gold), .2) 50%, var(--card-bg));
    --lamp-fg: color-mix(in srgb, rgb(var(--gold)) 75%, rgb(var(--ink)));
    --lamp-bg: color-mix(in srgb, rgb(var(--gold)) 50%, rgb(var(--paper)));
    
    --cyan: $cyan;
    --cyan-fg: color-mix(in srgb, rgb(var(--cyan)) 75%, rgb(var(--ink)));
    --cyan-card-bg: color-mix(in srgb, rgba(var(--cyan), .2) 50%, var(--card-bg));

    --magenta: $magenta;
    --magenta-fg: color-mix(in srgb, rgb(var(--magenta)) 75%, rgb(var(--ink)));
    --magenta-card-bg: color-mix(in srgb, rgba(var(--magenta), .2) 50%, var(--card-bg));

    --purple: $purple;
    --selection-overlay: rgba(var(--purple), .2);
    --system-bg: color-mix(in srgb, rgb(var(--purple)) 50%, var(--void-bg));
    --system-fg: color-mix(in srgb, rgb(var(--purple)) 50%, rgb(var(--ink)));
    
    --paper-gradient2-bg: linear-gradient(to right, var(--card-bg) 50%, transparent 95%);
    --paper-gradient-bg: linear-gradient(to right, rgba(var(--paper), .8) 0%, transparent 100%);
    --card-gradient-bg: linear-gradient(to right, var(--card-bg) 0%, transparent 100%);
    --ink-gradient-bg: linear-gradient(to right, rgba(var(--ink), .3) 0%, transparent 75%);

    --unit: 0.5rem;
    
    --strong-blur: blur(10px);
    --stronger-blur: blur(18px);
    --ghost-border: 2px solid rgba(var(--ink), .1);
    --color-scheme: var(--ink-fg);

    --rho-rgb: ${rho.color};
    --beta-rgb: ${beta.color};
    --gamma-rgb: ${gamma.color};
    --rho-color: ${rho.rgba()};
    --beta-color: ${beta.rgba()};
    --gamma-color: ${gamma.rgba()};
    --rho-x: ${rho.position.x}%;
    --beta-x: ${beta.position.x}%;
    --gamma-x: ${gamma.position.x}%;
    --rho-y: ${rho.position.y}%;
    --beta-y: ${beta.position.y}%;
    --gamma-y: ${gamma.position.y}%;
    --rho-radius: ${rho.position.radius};
    --beta-radius: ${beta.position.radius};
    --gamma-radius: ${gamma.position.radius};
    --rho-focus: ${rho.focus}%;
    --beta-focus: ${beta.focus}%;
    --gamma-focus: ${gamma.focus}%;
    --rho-shine-x: ${rho.position.shineAnchor().first}%;
    --beta-shine-x: ${beta.position.shineAnchor().first}%;
    --gamma-shine-x: ${gamma.position.shineAnchor().first}%;
    --rho-shine-y: ${rho.position.shineAnchor().second}%;
    --beta-shine-y: ${beta.position.shineAnchor().second}%;
    --gamma-shine-y: ${gamma.position.shineAnchor().second}%;
    --color-flux: hueSpin 30s linear infinite;
    
    --opacity-ghost: 0.125;
    --opacity-low: 0.25;
    --opacity-half: 0.5;
    --opacity-high: 0.85;
}

@property --rho-color { syntax: '<color>'; inherits: true; initial-value: ${rho.rgba()}; }
@property --beta-color { syntax: '<color>'; inherits: true; initial-value: ${beta.rgba()}; }
@property --gamma-color { syntax: '<color>'; inherits: true; initial-value: ${gamma.rgba()}; }
@property --rho-x { syntax: '<percentage>'; inherits: true; initial-value: ${rho.position.x}%; }
@property --beta-x { syntax: '<percentage>'; inherits: true; initial-value: ${beta.position.x}%; }
@property --gamma-x { syntax: '<percentage>'; inherits: true; initial-value: ${gamma.position.x}%; }
@property --rho-y { syntax: '<percentage>'; inherits: true; initial-value: ${rho.position.y}%; }
@property --beta-y { syntax: '<percentage>'; inherits: true; initial-value: ${beta.position.y}%; }
@property --gamma-y { syntax: '<percentage>'; inherits: true; initial-value: ${gamma.position.y}%; }
@property --rho-radius { syntax: '<number>'; inherits: true; initial-value: ${rho.position.radius}; }
@property --beta-radius { syntax: '<number>'; inherits: true; initial-value: ${beta.position.radius}; }
@property --gamma-radius { syntax: '<number>'; inherits: true; initial-value: ${gamma.position.radius}; }
@property --rho-focus { syntax: '<percentage>'; inherits: true; initial-value: ${rho.focus}%; }
@property --beta-focus { syntax: '<percentage>'; inherits: true; initial-value: ${beta.focus}%; }
@property --gamma-focus { syntax: '<percentage>'; inherits: true; initial-value: ${gamma.focus}%; }
@property --rho-shine-x { syntax: '<percentage>'; inherits: true; initial-value: ${rho.position.shineAnchor().first}%; }
@property --beta-shine-x { syntax: '<percentage>'; inherits: true; initial-value: ${beta.position.shineAnchor().first}%; }
@property --gamma-shine-x { syntax: '<percentage>'; inherits: true; initial-value: ${gamma.position.shineAnchor().first}%; }
@property --rho-shine-y { syntax: '<percentage>'; inherits: true; initial-value: ${rho.position.shineAnchor().second}%; }
@property --beta-shine-y { syntax: '<percentage>'; inherits: true; initial-value: ${beta.position.shineAnchor().second}%; }
@property --gamma-shine-y { syntax: '<percentage>'; inherits: true; initial-value: ${gamma.position.shineAnchor().second}%; }
@property --curve { syntax: '<number>'; inherits: true; initial-value: 1; }

:root {
    scrollbar-color: var(--ink-fg) var(--void-bg);
    scrollbar-width: thin;
}

body {
    background-color: var(--body-bg);

    /* declared on body, where --curve is set, so it reads the page's curve */
    --curve-unit: calc(var(--unit) * var(--curve));
    transition: --curve ${KoalaTheme.ThemeTransitionSeconds}s var(--magic-cubic-bounce),
        var(--transition-background-color), var(--transition-color);

    --primary-button: oklch(from rgb(var(--primary)) calc(l * 0.93) calc(c * 0.8) h);
    --primary-fg: color-mix(in srgb, rgb(var(--primary)) 50%, rgb(var(--ink)));
    --primary-light-fg: color-mix(in srgb, rgb(var(--primary)) 25%, rgb(var(--ink)));
    --primary-bg: radial-gradient(circle farthest-side,
        color-mix(in srgb, var(--primary-fg) 25%, var(--paper-bg)), 70%,
        color-mix(in srgb, var(--primary-fg) 15%, var(--paper-bg)));
    --primary-button-day: color-mix(in srgb, var(--primary-button) 80%, black);
    --primary-card-bg: color-mix(in srgb, rgba(var(--primary), .2) 50%, var(--card-bg));
    
    --accent-button: oklch(from rgb(var(--accent)) calc(l * 0.93) calc(c * 0.8) h);
    --accent-fg: color-mix(in srgb, rgb(var(--accent)) 50%, rgb(var(--ink)));
    --accent-bg: radial-gradient(circle farthest-side,
        color-mix(in srgb, var(--accent-fg) 25%, var(--paper-bg)), 70%,
        color-mix(in srgb, var(--accent-fg) 15%, var(--paper-bg)));
    --accent-button-day: color-mix(in srgb, var(--accent-button) 80%, black);
    
    --rho-bg: rgb(var(--rho-rgb));
    --beta-bg: rgb(var(--beta-rgb));
    --gamma-bg: rgb(var(--gamma-rgb));
}

:root$DayTheme {
    ${KoalaVar.Paper.set(ink)}
    ${KoalaVar.Ink.set(paper * 2)}
    
    /* sky */
    ${KoalaVar.SkyLightness.set(.82)}
}

body::before {
    content: "";
    position: fixed;
    inset: 0;
    pointer-events: none;
    z-index: ${AppLayer.Backdrop.zIndex};
    background:
    radial-gradient(circle calc(hypot(100vw, 100vh) * var(--rho-radius) / 100) at var(--rho-x) var(--rho-y),
        var(--rho-color) var(--rho-focus),
        color-mix(in oklab, var(--rho-color), transparent 45%) calc(var(--rho-focus) + (100% - var(--rho-focus)) * 0.30),
        color-mix(in oklab, var(--rho-color), transparent 72%) calc(var(--rho-focus) + (100% - var(--rho-focus)) * 0.55),
        color-mix(in oklab, var(--rho-color), transparent 88%) calc(var(--rho-focus) + (100% - var(--rho-focus)) * 0.75),
        color-mix(in oklab, var(--rho-color), transparent 96%) calc(var(--rho-focus) + (100% - var(--rho-focus)) * 0.90),
        transparent 100%),
    radial-gradient(circle calc(hypot(100vw, 100vh) * var(--beta-radius) / 100) at var(--beta-x) var(--beta-y),
        var(--beta-color) var(--beta-focus),
        color-mix(in oklab, var(--beta-color), transparent 45%) calc(var(--beta-focus) + (100% - var(--beta-focus)) * 0.30),
        color-mix(in oklab, var(--beta-color), transparent 72%) calc(var(--beta-focus) + (100% - var(--beta-focus)) * 0.55),
        color-mix(in oklab, var(--beta-color), transparent 88%) calc(var(--beta-focus) + (100% - var(--beta-focus)) * 0.75),
        color-mix(in oklab, var(--beta-color), transparent 96%) calc(var(--beta-focus) + (100% - var(--beta-focus)) * 0.90),
        transparent 100%),
    radial-gradient(circle calc(hypot(100vw, 100vh) * var(--gamma-radius) / 100) at var(--gamma-x) var(--gamma-y),
        var(--gamma-color) var(--gamma-focus),
        color-mix(in oklab, var(--gamma-color), transparent 45%) calc(var(--gamma-focus) + (100% - var(--gamma-focus)) * 0.30),
        color-mix(in oklab, var(--gamma-color), transparent 72%) calc(var(--gamma-focus) + (100% - var(--gamma-focus)) * 0.55),
        color-mix(in oklab, var(--gamma-color), transparent 88%) calc(var(--gamma-focus) + (100% - var(--gamma-focus)) * 0.75),
        color-mix(in oklab, var(--gamma-color), transparent 96%) calc(var(--gamma-focus) + (100% - var(--gamma-focus)) * 0.90),
        transparent 100%);
    animation: var(--color-flux);
    will-change: filter;
    filter: hue-rotate(0deg);

    transition-property:
        --accent, --primary,
        --rho-color, --rho-x, --rho-y, --rho-radius, --rho-focus,
        --beta-color, --beta-x, --beta-y, --beta-radius, --beta-focus,
        --gamma-color, --gamma-x, --gamma-y, --gamma-radius, --gamma-focus;
    transition-duration: ${KoalaTheme.ThemeTransitionSeconds}s;
    transition-timing-function: var(--magic-cubic-bounce);
}
""" }