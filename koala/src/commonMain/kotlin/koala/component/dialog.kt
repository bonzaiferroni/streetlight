package koala.component

import koala.modifier.Class
import koala.modifier.Reveal
import koala.modifier.Units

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
    color: rgb(var(--ink));
    border: none;
    outline: none;
    width: calc(100% - var(--unit-2));
    max-width: var(--content-panel-width);
    background-color: transparent;
    scrollbar-width: none;
    
    $Card {
        border: var(--outline-mid);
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
    transition: var(--transition-opacity), var(--transition-transform);
    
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
    
    background-color: rgba(var(--ink), 0);
    transition: var(--transition-background-color);
}

$Class[open]$Reveal::backdrop {
    background-color: rgba(var(--white), .1);
    backdrop-filter: blur(8px);
    -webkit-backdrop-filter: blur(8px);
}

$Card {
    border-radius: calc(var(--curve-unit) * 2);
    background-color: var(--dialog-bg);
    padding: var(--unit-2);
    overflow-y: auto;
    max-height: 70vh;
}
""" }