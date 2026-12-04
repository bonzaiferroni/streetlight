package streetlight.web.view

import koala.dom.ViewScope
import koala.dom.component.textBlock
import koala.model.HeadingLevel
import streetlight.web.dom.layout.actionCard
import streetlight.web.model.MusicEditorFocus

/** Renders the music listened to, in a card that releases the focus with [setFocus]. */
fun ViewScope.listenEditor(setFocus: (MusicEditorFocus?) -> Unit) {
    actionCard(
        label = "Listen",
        level = HeadingLevel.H3,
        onBack = { setFocus(null) },
    ) {
        textBlock("Record a clip of the music to analyze its key and tempo.")
    }
}
