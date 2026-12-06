package koala.layout

import koala.modifier.*

object WizardStyle {
    val Card = Class("wizard")
    val Head = Card.withBemElement("head")
    val Title = Card.withBemElement("title")
    val Untitled = Title.withBemModifier("untitled")
    val Rail = Card.withBemElement("rail")
    val Step = Card.withBemElement("step")
    val StepDone = Step.withBemModifier("done")
    val StepCurrent = Step.withBemModifier("current")
    val Dot = Card.withBemElement("dot")
    val Marker = Card.withBemElement("marker")
    val StepLabel = Card.withBemElement("step-label")
    val Stage = Card.withBemElement("stage")
    val Foot = Card.withBemElement("foot")
    val Next = Card.withBemElement("next")
    val Spinner = Card.withBemElement("spinner")
    val Ask = Card.withBemElement("ask")
    val Question = Card.withBemElement("question")
    val Hint = Card.withBemElement("hint")
    val Answer = Card.withBemElement("answer")
}

// language="CSS"
val WizardCss get() = with(WizardStyle) { """

$Card {
    display: flex;
    flex-direction: column;
    gap: calc(${KoalaVar.Unit} * 3);
    padding: calc(${KoalaVar.Unit} * 3) calc(${KoalaVar.Unit} * 4);
    border: ${KoalaVar.OutlineLow};
    border-radius: ${Curves(2)};
    background: ${KoalaVar.CardBg};
}

$Head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: calc(${KoalaVar.Unit} * 2);
}

/* a title travels from the answer that named it, so it holds the name only once it has one */
$Title     { font-size: 1.5rem; font-weight: 500; view-transition-name: wizard-title; }
$Untitled  { font-weight: 300; color: ${KoalaVar.InkDisabled}; view-transition-name: none; }
$Card:has($Answer) $Title { view-transition-name: none; }

/* each stage opens with the question it asks, and a line of hint beneath it */
$Question { margin: 0; font-size: 2rem; font-weight: 300; }
$Hint     { margin: ${KoalaVar.Unit} 0 0; max-width: 34rem; color: ${KoalaVar.InkDim}; }

/* a short answer typed large on a line, as a name */
$Answer {
    width: 100%;
    padding: ${KoalaVar.Unit} 0;
    border: none;
    border-block-end: 2px solid rgb(${KoalaVar.Primary});
    border-radius: 0;
    background: none;
    box-shadow: none;
    font-size: 1.75rem;
    view-transition-name: wizard-title;
}

/* the answer keeps its size as it rises into the title, the old fading under the new */
::view-transition-old(wizard-title),
::view-transition-new(wizard-title) {
    height: 100%;
    object-fit: none;
    object-position: left center;
}

/* the stages as numbered dots on a line, filled up to the current one */
$Rail { --dot: calc(${KoalaVar.Unit} * 3.5); }

$Step {
    position: relative;
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: calc(${KoalaVar.Unit} * 0.75);
}

/* the line from each stage back to the one before it */
$Step + $Step::before {
    content: "";
    position: absolute;
    inset-block-start: calc(var(--dot) / 2 - 1px);
    inset-inline: calc(-50% + var(--dot) / 2 + ${KoalaVar.Unit} / 2) calc(50% + var(--dot) / 2 + ${KoalaVar.Unit} / 2);
    height: 2px;
    background: ${KoalaVar.OutlineMidFg};
}

$StepDone + $Step::before { background: rgb(${KoalaVar.Primary}); }

$Dot {
    display: grid;
    place-items: center;
    width: var(--dot);
    height: var(--dot);
    border: ${KoalaVar.OutlineMid};
    border-radius: 50%;
    background: ${KoalaVar.PaperBg};
    color: ${KoalaVar.InkDisabled};
    font-size: 0.85rem;
    font-weight: 600;
}

$StepDone $Dot { border-color: rgb(${KoalaVar.Primary}); color: rgb(${KoalaVar.Primary}); }
$StepCurrent $Dot { border-color: transparent; color: ${KoalaVar.InkFg}; }

/* the ring on the current stage, which glides to the next */
$Marker {
    position: absolute;
    inset-block-start: calc(${KoalaVar.Unit} / -2);
    width: calc(var(--dot) + ${KoalaVar.Unit});
    height: calc(var(--dot) + ${KoalaVar.Unit});
    border: 2px solid rgb(${KoalaVar.Primary});
    border-radius: 50%;
    box-shadow: 0 0 12px rgb(${KoalaVar.Primary}, 0.5);
    pointer-events: none;
    view-transition-name: wizard-marker;
}

$StepLabel {
    font-size: 0.8rem;
    letter-spacing: 0.06em;
    text-transform: uppercase;
    color: ${KoalaVar.InkDisabled};
}

$StepCurrent $StepLabel { color: ${KoalaVar.InkFg}; }

$Stage {
    display: flex;
    flex-direction: column;
    gap: calc(${KoalaVar.Unit} * 3);
    view-transition-name: wizard-stage;
}

/* the way on stays in reach while a long stage scrolls under it */
$Foot {
    position: sticky;
    inset-block-end: 0;
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin: 0 calc(${KoalaVar.Unit} * -4) calc(${KoalaVar.Unit} * -3);
    padding: calc(${KoalaVar.Unit} * 2) calc(${KoalaVar.Unit} * 4);
    border-block-start: ${KoalaVar.OutlineLow};
    border-radius: 0 0 ${Curves(2)} ${Curves(2)};
    background: ${KoalaVar.DialogBg};
    backdrop-filter: blur(8px);
    view-transition-name: wizard-foot;
}

$Next { view-transition-name: wizard-next; }

$Spinner {
    width: 1em;
    height: 1em;
    border: 2px solid currentColor;
    border-inline-end-color: transparent;
    border-radius: 50%;
    animation: wizard-spin calc(${MagicStyle.MagicInterval} * 4) linear infinite;
}

@keyframes wizard-spin { to { transform: rotate(1turn); } }

/* the marker leads a change of stage, so it moves first and a little longer */
::view-transition-group(wizard-marker) { animation-duration: ${MagicStyle.MagicIntervalLong}; }

/* the stage slides within its box, the way the wizard goes, as the box grows or shrinks to fit the new one */
${activeTransition(PrestoType.Wizard)} $Stage { view-transition-class: wizard-stage; }
::view-transition-group(*.wizard-stage) { overflow: clip; }

${activeTransition(PrestoType.WizardForward)} $Stage  { view-transition-class: wizard-stage wizard-forward;  }
${activeTransition(PrestoType.WizardBackward)} $Stage { view-transition-class: wizard-stage wizard-backward; }

::view-transition-old(*.wizard-forward)  { animation: ${MagicStyle.MagicInterval} ease-in both wizard-out-left; }
::view-transition-new(*.wizard-forward)  { animation: calc(${MagicStyle.MagicInterval} * 1.5) ease-out calc(${MagicStyle.MagicInterval} / 2) both wizard-in-right; }
::view-transition-old(*.wizard-backward) { animation: ${MagicStyle.MagicInterval} ease-in both wizard-out-right; }
::view-transition-new(*.wizard-backward) { animation: calc(${MagicStyle.MagicInterval} * 1.5) ease-out calc(${MagicStyle.MagicInterval} / 2) both wizard-in-left; }

@keyframes wizard-out-left  { to   { opacity: 0; transform: translateX(calc(${KoalaVar.Unit} * -6)); } }
@keyframes wizard-in-right  { from { opacity: 0; transform: translateX(calc(${KoalaVar.Unit} * 6));  } }
@keyframes wizard-out-right { to   { opacity: 0; transform: translateX(calc(${KoalaVar.Unit} * 6));  } }
@keyframes wizard-in-left   { from { opacity: 0; transform: translateX(calc(${KoalaVar.Unit} * -6)); } }

/* the primary action's label gives way before the next arrives, so two never read at once */
::view-transition-old(wizard-next),
::view-transition-new(wizard-next) {
    height: 100%;
    object-fit: none;
}

::view-transition-old(wizard-next) { animation: calc(${MagicStyle.MagicInterval} / 2) both presto-fade-out; }
::view-transition-new(wizard-next) { animation: ${MagicStyle.MagicInterval} ease-out calc(${MagicStyle.MagicInterval} / 2) both presto-fade-in; }

@media (max-width: 40rem) {
    $Card { padding: calc(${KoalaVar.Unit} * 2); }
    $Foot {
        margin: 0 calc(${KoalaVar.Unit} * -2) calc(${KoalaVar.Unit} * -2);
        padding: calc(${KoalaVar.Unit} * 1.5) calc(${KoalaVar.Unit} * 2);
    }
}
""" }
