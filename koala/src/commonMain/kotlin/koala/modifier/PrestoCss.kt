@file:Suppress("CssInvalidHtmlTagReference", "CssInvalidPropertyValue")

package koala.modifier

val PrestoSelf = Class("presto-self")
val PrestoItems = Class("presto-items")
val PrestoTravel = Class("presto-travel")
val PrestoExpand = Class("presto-expand")
val PrestoUnfold = Class("presto-unfold")
val PrestoLauncher = Class("presto-launcher")

/** The view transition name of a traveler, expander, unfolder or launcher. */
val PrestoName = Var<String>("presto-name")

/** The view transition types koala's components start their changes with. */
object PrestoType {
    const val Root = "root"
    const val Items = "items"
    const val Order = "order"
    const val Tabs = "tabs"
    const val TabsForward = "tabs-forward"
    const val TabsBackward = "tabs-backward"
    const val Wizard = "wizard"
    const val WizardForward = "wizard-forward"
    const val WizardBackward = "wizard-backward"
}

/**
 * The selector of the root, or the scope element, while a view transition of any of [types] runs, so a stylesheet
 * names what moves only then.
 */
fun activeTransition(vararg types: String) = ":active-view-transition-type(${types.joinToString(", ")})"

/** The view transition classes, each paired with a name from [PrestoSelf] or `transition(key)`. */
object Presto {
    val Height = Css.ViewTransitionClass.of(PrestoKey.Height)
    val Card = Css.ViewTransitionClass.of(PrestoKey.Card)
    val Pill = Css.ViewTransitionClass.of(PrestoKey.Pill)
    val Pop = Css.ViewTransitionClass.of(PrestoKey.Pop)
    val Raised = Css.ViewTransitionClass.of(PrestoKey.Raised)
}

object PrestoKey {
    const val Height = "presto-height"
    const val Card = "presto-card"
    const val Pill = "presto-pill"
    const val Pop = "presto-pop"
    const val Raised = "presto-raised"
    const val Travel = "presto-travel"
    const val Expand = "presto-expand"
    const val Unfold = "presto-unfold"
    const val Launcher = "presto-launcher"
}

//language="CSS"
val PrestoCss get() = with(PrestoKey) { """

/* an element that survives a change, paired with itself */
$PrestoSelf { view-transition-name: match-element; }

$PrestoTravel, $PrestoExpand, $PrestoUnfold, $PrestoLauncher { view-transition-name: $PrestoName; }

/* a component's own changes carry travelers, expanders, unfolders and launchers in place, inside what holds them */
${activeTransition(PrestoType.Items, PrestoType.Order, PrestoType.Tabs)} :is($PrestoTravel, $PrestoExpand, $PrestoUnfold, $PrestoLauncher) {
    view-transition-name: none;
}

/* a traveler sized to its content, so its snapshot holds only what travels */
$PrestoTravel {
    width: fit-content;
    view-transition-class: $Travel;
}

/* a traveler shows its new state alone, scaled from box to box, and a traveler on one side only shows no motion */
::view-transition-old(*.$Travel) { display: none; }
::view-transition-new(*.$Travel) {
    animation: none;
    width: 100%;
    height: 100%;
}

$PrestoExpand { view-transition-class: $Expand; }

/* an expander's states both show at their natural size, the new over the old, clipped by the box that grows or shrinks
   between them; the old fades out with the box, so a translucent fill eases from the blend of both to its own color;
   one on one side only shows no motion */
::view-transition-group(*.$Expand) { overflow: clip; }

::view-transition-old(*.$Expand),
::view-transition-new(*.$Expand) {
    width: 100%;
    height: 100%;
    object-fit: none;
    object-position: top left;
}

::view-transition-old(*.$Expand) { animation-name: presto-fade-out; }
::view-transition-new(*.$Expand) { animation: none; }

::view-transition-old(*.$Expand):only-child { display: none; }

$PrestoUnfold { view-transition-class: $Unfold; }

/* an unfolder becomes an element of another kind, as a row its card: the box carries a fill and grows between them,
   clipping both states at their natural size, and the old gives way before the new arrives, since translucent fills
   would show both at once */
::view-transition-group(*.$Unfold) {
    animation-duration: ${MagicStyle.MagicIntervalLong};
    border-radius: ${Curves(2)};
    overflow: clip;
    background: ${KoalaVar.ZenBg};
}

::view-transition-old(*.$Unfold),
::view-transition-new(*.$Unfold) {
    width: 100%;
    height: 100%;
    object-fit: none;
    object-position: top left;
}

::view-transition-old(*.$Unfold) { animation: calc(${MagicStyle.MagicInterval} / 2) ${MagicStyle.MagicEasing} both presto-fade-out; }
::view-transition-new(*.$Unfold) { animation: ${MagicStyle.MagicInterval} ${MagicStyle.MagicEasing} calc(${MagicStyle.MagicInterval} / 2) both presto-fade-in; }

@keyframes presto-fade-out { to   { opacity: 0; } }
@keyframes presto-fade-in  { from { opacity: 0; } }

$PrestoLauncher { view-transition-class: $Launcher; }

/* a launcher is the control a larger view opens out of and folds back into: shrunk onto, it keeps its size at the
   center of the box, and the view it ends leaves quickly so its content never squeezes over it */
::view-transition-old(*.$Launcher),
::view-transition-new(*.$Launcher) {
    width: 100%;
    height: 100%;
    object-fit: none;
    object-position: center;
}

::view-transition-old(*.$Launcher) { animation: calc(${MagicStyle.MagicInterval} / 2) ${MagicStyle.MagicEasing} both presto-fade-out; }

/* each direct child that survives a change, paired with itself, so items move as their siblings change size */
$PrestoItems > * { view-transition-name: match-element; }

/* the snapshots fill the animating box, clipped by it and anchored to its top */
::view-transition-old(*.$Height),
::view-transition-new(*.$Height) {
    height: 100%;
    object-fit: none;
    object-position: top;
    overflow: clip;
}

/* the card's box animates with true corners, clipping snapshots kept at their natural size */
::view-transition-group(*.$Card) {
    border-radius: ${Curves(2)};
    overflow: clip;
}

::view-transition-old(*.$Card),
::view-transition-new(*.$Card) {
    width: 100%;
    height: 100%;
    object-fit: none;
    object-position: top left;
}

/* the pill's box animates with true ends, clipping snapshots kept at their natural size; anchored left, they ride
   the group's transform rather than a centering offset that snaps to whole pixels */
::view-transition-group(*.$Pill) {
    border-radius: 9999px;
    overflow: clip;
}

::view-transition-old(*.$Pill),
::view-transition-new(*.$Pill) {
    width: 100%;
    height: 100%;
    object-fit: none;
    object-position: left;
}

/* an element on one side of the change only, its snapshot alone in its pair, pops in or out */
::view-transition-new(*.$Pop):only-child { animation: presto-pop-in ${MagicStyle.MagicInterval} ${MagicStyle.MagicCubicBounce}; }
::view-transition-old(*.$Pop):only-child { animation: presto-pop-out ${MagicStyle.MagicInterval} ${MagicStyle.MagicEasing} forwards; }

@keyframes presto-pop-in  { from { opacity: 0; transform: scale(${MagicStyle.InitialScale}); } }
@keyframes presto-pop-out { to   { opacity: 0; transform: scale(${MagicStyle.InitialScale}); } }

/* drawn above the other named elements while they move, as a label over a light that slides beneath it */
::view-transition-group(*.$Raised) { z-index: 1; }

"""}
