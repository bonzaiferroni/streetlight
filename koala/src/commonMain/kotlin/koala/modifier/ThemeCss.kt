@file:Suppress("CssInvalidPseudoSelector", "CssInvalidHtmlTagReference", "CssInvalidPropertyValue")

package koala.modifier

// language="CSS"
val ThemeCss get() = with(Koala) { """
:root {
    --vignette-gradient: radial-gradient(ellipse at center, transparent 50%, rgba(0, 0, 0, 0.3) 100%);
    
    --primary: $primary;
    --secondary-button: var(--gray-bg);
    
    --accent: $accent;
    
    --gold-bg: radial-gradient(circle farthest-side,
        color-mix(in srgb, var(--gold-fg) 25%, var(--paper-bg)), 70%,
        color-mix(in srgb, var(--gold-fg) 15%, var(--paper-bg)));
    
    --selection-overlay: rgba(var(--purple), .2);
    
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

    --primary-button-bg: oklch(from rgb(var(--primary)) calc(l * 0.93) calc(c * 0.8) h);
    --primary-fg: color-mix(in srgb, rgb(var(--primary)) 50%, rgb(var(--ink)));
    --primary-light-fg: color-mix(in srgb, rgb(var(--primary)) 25%, rgb(var(--ink)));
    --primary-bg: radial-gradient(circle farthest-side,
        color-mix(in srgb, var(--primary-fg) 25%, var(--paper-bg)), 70%,
        color-mix(in srgb, var(--primary-fg) 15%, var(--paper-bg)));
    --primary-button-day: color-mix(in srgb, var(--primary-button-bg) 80%, black);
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
    --paper: $ink;
    --ink: ${paper * 2};
    
    /* sky */
    --sky-lightness: .82;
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