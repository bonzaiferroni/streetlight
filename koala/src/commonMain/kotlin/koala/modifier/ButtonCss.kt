package koala.modifier

import koala.component.BtnStyle
import kotlinx.css.FontWeight
import kotlinx.css.LinearDimension
import kotlinx.css.Padding
import kotlinx.css.properties.BoxShadow
import kotlinx.css.px
import kotlinx.css.rem

object ButtonStyle {
    val BtnTextShadow = listOf(TextShadow(Black(.8), 1.px, 2.px), TextShadow(Black(.6), 0.px, 6.px)).joinToString()
    val BtnOutline = BoxShadow(Black(.2), 1.px, 1.px, 1.px)
    val BtnFontSize = .9.rem
    val BtnFontWeight = FontWeight.w500
    val BtnPadding = Padding(.72.rem, 1.rem, .78.rem).value
    val BtnBorderRadius = LinearDimension("calc(${KoalaVar.CurveUnit} * 2.5)")
}

// language="CSS"
val ButtonCss get() = with(ButtonStyle) {"""
${BtnStyle.Class} {
    display: grid;
    grid-template-rows: 1lh;
    column-gap: var(--unit);
    align-items: center;
    justify-items: center;
    padding: $BtnPadding;
    border: none;
    border-radius: $BtnBorderRadius;
    background: ${KoalaVar.PrimaryButtonBg};
    color: white;
    font-size: $BtnFontSize;
    font-weight: $BtnFontWeight;
    line-height: 1rem;
    cursor: pointer;
    transition: background 0.2s ease;
    box-shadow: var(--primary-shadow);
    text-transform: uppercase;
    text-shadow: $BtnTextShadow;
    white-space: nowrap;
    min-width: calc(var(--unit) * 16);

    &:has(> ${BtnStyle.Flair}) { grid-template-columns: auto 1fr; }
    > ${BtnStyle.Flair} { opacity: .75; }
    
    &$Editor {
        box-shadow: none;
        background: var(--system-bg);
        outline: var(--outline-mid);
        outline-offset: -2px;
    }
}

$ButtonText {
    text-transform: uppercase;
    font-weight: $BtnFontWeight;
    font-size: $BtnFontSize;
    line-height: 1rem;
    white-space: nowrap;
}

${BtnStyle.Class}$Accent {
    box-shadow: var(--accent-shadow);
    background: var(--accent-button-bg);
}

${BtnStyle.Class}$Secondary {
    box-shadow: none;
    background: var(--secondary-button-bg);
}

${BtnStyle.Class}$Zen {
    color: var(--ink-fg);
    background: var(--zen-bg);
    box-shadow: none;
    text-shadow: none;
    outline: var(--outline-mid);
    outline-offset: -2px;

    &$PrimaryBg {
        background: var(--primary-card-bg);
    }
}

$DayTheme {
    ${BtnStyle.Class} {
        box-shadow: $BtnOutline;
        background: var(--primary-button-day-bg);
    }

    ${BtnStyle.Class}$Secondary {
        box-shadow: none;
        background: var(--secondary-button-bg);
    }

    ${BtnStyle.Class}$Accent {
        box-shadow: $BtnOutline;
        background: var(--accent-button-day-bg);
    }

    ${BtnStyle.Class}$Zen {
        background: var(--zen-button-day);
    }
}

$IsBusy {
    &${BtnStyle.Class}, ${BtnStyle.Class} {
        pointer-events: none;
        opacity: .9;
    }
}

${BtnStyle.Class}$Danger {
    background: ${KoalaVar.DangerBg};
    box-shadow: ${BoxShadow(KoalaVar.DangerBg.color, blurRadius = .8.rem)}, $BtnOutline;
}

${BtnStyle.Class}$BackgroundImage {
    position: relative;
    overflow: hidden;
    z-index: 0;
    box-shadow: 0 0 .8rem rgba(var(--ink), .2);
}

${BtnStyle.Class}$BackgroundImage::before {
    content: "";
    position: absolute;
    inset: 0;
    background-image:
            linear-gradient(rgba(0, 0, 0, 0.2), rgba(0, 0, 0, 0.2)),
            var(--background-url);
    background-size: cover;
    background-position: center;
    background-repeat: no-repeat;
    filter: blur(2px);
    transform: scale(1.05);
    z-index: -1;
}

${BtnStyle.Class}[disabled] {
    background: var(--gray-bg);
    color: var(--ink-disabled);
    cursor: not-allowed;
    box-shadow: none;
}

${BtnStyle.Class}[disabled]:hover {
    animation: none;
}

${BtnStyle.Class}:hover {
    animation: glow-shadow 10s infinite linear;
}

${BtnStyle.ElementClass}, [onclick], $Clickable {
    cursor: pointer;
    transition: var(--transition-color);
}

${BtnStyle.ElementClass}:hover, [onclick]:hover, $Clickable:hover {
    color: var(--accent-fg);
}

$HoverBg {
    box-shadow: inset 0 0 80px transparent;
    transition: var(--transition-color), var(--transition-box-shadow);
}

$HoverBg:hover {
    box-shadow: inset 0 0 80px rgba(var(--ink), 0.2);
}

$Selected {
    outline: 2px solid rgb(var(--primary));
    outline-offset: -2px;
    border-radius: var(--curve-unit);
}
"""}