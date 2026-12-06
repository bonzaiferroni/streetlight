package koala.component

import koala.modifier.*
import kotlinx.css.LinearDimension
import kotlinx.css.rem

object SwitchMenuStyle {
    val Class = Class("switch-menu")
    val Option = Class("switch-menu__option")
    val Label = Class("switch-menu__label")
    val Light = Class("switch-menu__light")
    val OptionWidth = Var<LinearDimension>("option-width")
    const val LabelTransition = "switch-menu-label"
}

// language="CSS"
val SwitchMenuCss get() = with(SwitchMenuStyle) { """
/* options on a row share its width, each at least as wide as the widest option */
$Class {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(${OptionWidth.or(8.rem)}, 100%), 1fr));
    /* the lighted option's pill fills its corner */
    border-radius: ${ButtonStyle.BtnBorderRadius};
    background: ${KoalaVar.GrayBg};
}

$Option {
    position: relative;
    isolation: isolate;
    padding: ${ButtonStyle.BtnPadding};
    border: none;
    background: none;
    color: rgb(${KoalaVar.White}, .9);
    text-shadow: ${ButtonStyle.BtnTextShadow};
    font-size: ${ButtonStyle.BtnFontSize};
    font-weight: ${ButtonStyle.BtnFontWeight};
    line-height: 1rem;
    text-transform: uppercase;
    white-space: nowrap;
    cursor: pointer;
    user-select: none;
    -webkit-tap-highlight-color: transparent;

    &[aria-checked="true"] {
        color: ${KoalaVar.WhiteFg};
        cursor: default;
    }

    &:focus-visible {
        outline: 2px solid color-mix(in srgb, ${KoalaVar.PrimaryButtonBg} 70%, white);
        outline-offset: 2px;
    }
}

/* the light behind the selected option, moved between options and paired with itself in a view transition */
$Light {
    position: absolute;
    inset: 0;
    z-index: -1;
    border-radius: ${ButtonStyle.BtnBorderRadius};
    background: ${KoalaVar.PrimaryButtonBg};
    box-shadow: ${KoalaVar.PrimaryShadow};
    view-transition-name: match-element;
}

/* labels paired with themselves, drawn over the light while it travels */
$Label {
    view-transition-name: match-element;
    view-transition-class: $LabelTransition;
}

::view-transition-group(*.$LabelTransition) { z-index: 1; }

/* the day light matches the day button: darker, without the glow */
$DayTheme $Light {
    background: ${KoalaVar.PrimaryButtonDayBg};
    box-shadow: ${ButtonStyle.BtnOutline};
}
""" }
