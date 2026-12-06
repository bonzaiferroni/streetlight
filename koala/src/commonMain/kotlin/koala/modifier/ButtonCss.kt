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
    val BtnBorderRadius = Curves(2.5)
}

// language="CSS"
val ButtonCss get() = with(ButtonStyle) {"""
${BtnStyle.Class} {
    display: grid;
    grid-template-rows: 1lh;
    column-gap: ${KoalaVar.Unit};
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
    box-shadow: ${KoalaVar.PrimaryShadow};
    text-transform: uppercase;
    text-shadow: $BtnTextShadow;
    white-space: nowrap;
    min-width: calc(${KoalaVar.Unit} * 16);

    &:has(> ${BtnStyle.Flair}) { grid-template-columns: auto 1fr; }
    > ${BtnStyle.Flair} { opacity: .75; }
    
    &$Editor {
        box-shadow: none;
        background: ${KoalaVar.SystemBg};
        outline: ${KoalaVar.OutlineMid};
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
    box-shadow: ${KoalaVar.AccentShadow};
    background: ${KoalaVar.AccentButtonBg};
}

/* gold marks the action that opens a wizard */
${BtnStyle.Class}$Gold {
    box-shadow: ${KoalaVar.GoldShadow};
    background: ${KoalaVar.GoldButtonBg};
}

${BtnStyle.Class}$Secondary {
    box-shadow: none;
    background: ${KoalaVar.SecondaryButtonBg};
}

${BtnStyle.Class}$Zen {
    color: ${KoalaVar.InkFg};
    background: ${KoalaVar.ZenBg};
    box-shadow: none;
    text-shadow: none;
    outline: ${KoalaVar.OutlineMid};
    outline-offset: -2px;

    &$PrimaryBg {
        background: ${KoalaVar.PrimaryCardBg};
    }
}

$DayTheme {
    ${BtnStyle.Class} {
        box-shadow: $BtnOutline;
        background: ${KoalaVar.PrimaryButtonDayBg};
    }

    ${BtnStyle.Class}$Secondary {
        box-shadow: none;
        background: ${KoalaVar.SecondaryButtonBg};
    }

    ${BtnStyle.Class}$Accent {
        box-shadow: $BtnOutline;
        background: ${KoalaVar.AccentButtonDayBg};
    }

    ${BtnStyle.Class}$Zen {
        background: ${KoalaVar.ZenButtonDay};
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
    box-shadow: 0 0 .8rem rgba(${KoalaVar.Ink}, .2);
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
    background: ${KoalaVar.GrayBg};
    color: ${KoalaVar.InkDisabled};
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
    transition: ${MagicStyle.Transition.Color};
}

${BtnStyle.ElementClass}:hover, [onclick]:hover, $Clickable:hover {
    color: ${KoalaVar.AccentFg};
}

$HoverBg {
    box-shadow: inset 0 0 80px transparent;
    transition: ${MagicStyle.Transition.Color}, ${MagicStyle.Transition.BoxShadow};
}

$HoverBg:hover {
    box-shadow: inset 0 0 80px rgba(${KoalaVar.Ink}, 0.2);
}

$Selected {
    outline: 2px solid rgb(${KoalaVar.Primary});
    outline-offset: -2px;
    border-radius: ${KoalaVar.CurveUnit};
}
"""}