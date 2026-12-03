package koala.component

import koala.modifier.Class
import koala.modifier.Reveal
import koala.modifier.Units
import koala.modifier.KoalaVar
import koala.modifier.MagicStyle
import koala.modifier.Curves
import koala.modifier.CONTENT_PANEL_WIDTH_PX

object DialogStyle {
    val Class = Class("dialog")
    val Card = Class("dialog-card")
    val Content = Class("dialog-content")
}

// language="CSS"
val DialogCss get() = with(DialogStyle) { """
$Class {
    position: fixed;
    inset: 0;

    margin: ${Units(8)} auto;
    color: rgb(${KoalaVar.Ink});
    border: none;
    outline: none;
    width: calc(100% - var(--unit-2));
    max-width: ${CONTENT_PANEL_WIDTH_PX}px;
    background-color: transparent;
    scrollbar-width: none;
    
    $Card {
        border: ${KoalaVar.OutlineMid};
        outline-offset: -2px;
    }
}

$Content, $Content > * {
    max-height: 80vh;
}

$Class[open] {
    display: flex;
    align-items: center;
    justify-content: center;
    
    opacity: 0;
    transform: translateY(10px);
    transition: ${MagicStyle.Transition.Opacity}, ${MagicStyle.Transition.Transform};
    
    &$Reveal {
        opacity: 1;
        transform: translateY(0);
    }
}

/* the page holds still under an open dialog */
:root:has($Class[open]) { overflow: hidden; }

$Class::backdrop {
    backdrop-filter: blur(0px);
    -webkit-backdrop-filter: blur(0px);
}

$Class[open]::backdrop {
    backdrop-filter: blur(0px);
    -webkit-backdrop-filter: blur(0px);
    
    background-color: rgba(${KoalaVar.Ink}, 0);
    transition: ${MagicStyle.Transition.BackgroundColor};
}

$Class[open]$Reveal::backdrop {
    background-color: rgba(${KoalaVar.White}, .1);
    backdrop-filter: blur(8px);
    -webkit-backdrop-filter: blur(8px);
}

$Card {
    border-radius: ${Curves(2)};
    background-color: ${KoalaVar.DialogBg};
    padding: var(--unit-2);
    overflow-y: auto;
    max-height: 70vh;
}
""" }