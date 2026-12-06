package koala.component

import koala.modifier.*

object CheckChipStyle {
    val Chip = Class("check-chip")
}

// language="CSS"
val CheckChipCss get() = with(CheckChipStyle) { """

/* a choice turned on or off, its check or cross in the same place, so its width holds */
$Chip {
    display: inline-flex;
    align-items: center;
    gap: calc(${KoalaVar.Unit} * 0.75);
    padding: calc(${KoalaVar.Unit} * 0.75) calc(${KoalaVar.Unit} * 1.75);
    border: ${KoalaVar.OutlineMid};
    border-radius: 9999px;
    color: ${KoalaVar.InkDim};
    cursor: pointer;

    &[aria-pressed="true"] {
        border-color: rgb(${KoalaVar.Primary});
        background: rgb(${KoalaVar.Primary}, 0.14);
        color: ${KoalaVar.InkFg};
    }

    &:disabled {
        cursor: default;
        opacity: 0.6;
    }
}
""" }
