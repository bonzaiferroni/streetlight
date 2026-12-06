package koala.component

import koala.modifier.*

object OrbStyle {
    val Orb = Class("orb")
    val Large = Orb.withBemModifier("large")
    val Small = Orb.withBemModifier("small")
    val Tiny = Orb.withBemModifier("tiny")
    val Live = Orb.withBemModifier("live")

    /** The level a live orb follows, from 0 to 1. */
    const val LevelVar = "--orb-level"
}

// language="CSS"
val OrbCss get() = with(OrbStyle) { """

/* a round button around an icon, in the primary color, or the accent while it follows a live level */
$Orb {
    --orb-hue: ${KoalaVar.Primary};
    display: grid;
    place-items: center;
    flex: none;
    border: 2px solid rgb(var(--orb-hue));
    border-radius: 50%;
    background: radial-gradient(circle at 50% 35%, rgb(var(--orb-hue), 0.35), rgb(var(--orb-hue), 0.08) 70%);
    color: ${KoalaVar.InkFg};
    cursor: pointer;

    &:hover:not(:disabled) {
        background: radial-gradient(circle at 50% 35%, rgb(var(--orb-hue), 0.5), rgb(var(--orb-hue), 0.12) 70%);
    }

    &:disabled {
        cursor: default;
        opacity: 0.4;
    }

    > * { width: 40%; height: 40%; }
}

$Large { width: calc(${KoalaVar.Unit} * 14); height: calc(${KoalaVar.Unit} * 14); }
$Small { width: calc(${KoalaVar.Unit} * 8);  height: calc(${KoalaVar.Unit} * 8);  }
$Tiny  { width: calc(${KoalaVar.Unit} * 4);  height: calc(${KoalaVar.Unit} * 4); border-width: 1.5px; }

/* a large orb waiting to be pressed breathes, an invitation */
$Large:not($Live):not(:disabled) {
    animation: orb-invite calc(${MagicStyle.MagicInterval} * 11) ease-in-out infinite;
}

@keyframes orb-invite {
    50% { box-shadow: 0 0 0 calc(${KoalaVar.Unit} * 1.25) rgb(var(--orb-hue), 0.12); }
}

/* a live orb's ring follows its level */
$Live {
    --orb-hue: ${KoalaVar.Accent};
    box-shadow: 0 0 0 calc(var($LevelVar, 0) * ${KoalaVar.Unit} * 2.5) rgb(var(--orb-hue), 0.25);
}

@media (prefers-reduced-motion: reduce) {
    $Large { animation: none; }
}
""" }
