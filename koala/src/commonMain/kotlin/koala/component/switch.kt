package koala.component

import koala.modifier.*

object SwitchStyle {
    val Class = Class("switch")
    val Pill = Class("switch__pill")
    val Ghost = Class("switch__ghost")
}

// language="CSS"
val SwitchCss get() = with(SwitchStyle) { """
$Class {
    position: relative;
    display: inline-flex;
    align-items: center;
    align-self: start;
    min-width: 0;

    border-radius: calc(${KoalaVar.CurveUnit} * 2.5);

    background: color-mix(in srgb, ${KoalaVar.PrimaryButtonBg} 25%, transparent);
    /*box-shadow: 0 0 .8rem color-mix(in srgb, ${KoalaVar.PrimaryButtonBg} 35%, transparent);*/

    cursor: pointer;
    user-select: none;
    -webkit-tap-highlight-color: transparent;
}

$Pill {
    position: absolute;
    inset-block: 0;
    left: 0;
    right: 1rem;
    transition: var(--transition-transform), var(--transition-background);

    padding: ${ButtonStyle.BtnPadding};
    border: none;
    border-radius: calc(${KoalaVar.CurveUnit} * 2.5);
    background: ${KoalaVar.GrayBg};
    color: white;
    font-size: ${ButtonStyle.BtnFontSize};
    font-weight: ${ButtonStyle.BtnFontWeight};
    line-height: 1rem;
    text-transform: uppercase;
    text-shadow: ${ButtonStyle.BtnTextShadow};
    text-align: center;
    white-space: nowrap;
    text-overflow: ellipsis;
    overflow: hidden;
}

/* sizing helper: invisible text to define track width */
$Ghost {
    visibility: hidden;
    pointer-events: none;
    /* the pill's travel, inside the switch's content so flex sizing counts it */
    margin-right: 1rem;

    padding: ${ButtonStyle.BtnPadding};
    font-size: ${ButtonStyle.BtnFontSize};
    font-weight: ${ButtonStyle.BtnFontWeight};
    line-height: 1rem;
    text-transform: uppercase;
    white-space: nowrap;
}

/* ON state: slide pill to the right, full opacity */
$Class${Attribute.IsOn.to(true)} $Pill {
    background: ${KoalaVar.PrimaryButtonBg};
    transform: translateX(1rem);
    box-shadow: 0 0 .8rem ${KoalaVar.PrimaryButtonBg}, ${ButtonStyle.BtnOutline};
}

/* optional: keyboard focus.svg ring if you add tabindex */
$Class:focus-visible {
    outline: 2px solid color-mix(in srgb, ${KoalaVar.PrimaryButtonBg} 70%, white);
    outline-offset: 2px;
}
""" }