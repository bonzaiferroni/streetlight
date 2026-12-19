package streetlight.web.view

import koala.dom.ViewScope
import koala.dom.component.button
import koala.dom.component.column
import koala.dom.component.row
import koala.dom.component.textBlock
import koala.dom.component.textField
import koala.dom.layout.flowBlock
import koala.modifier.*
import koala.page.Id
import streetlight.model.data.Star
import streetlight.web.dom.component.confirmPopover
import streetlight.web.model.MusicHost
import streetlight.web.model.MusicShare
import streetlight.web.model.MusicShareStage
import streetlight.web.model.getMusicShare
import kotlin.uuid.Uuid

/** Renders how the music of [host] is shared, with what the signed-in star can do about it. */
context(host: MusicHost)
fun ViewScope.musicShareTab() = starGate { shareContent() }

context(star: Star, host: MusicHost)
private fun ViewScope.shareContent() {
    val model = app.getMusicShare(contentScope, host, star.username)
    column(Padding(2)) {
        flowBlock(model.isArtistMissingState) { isMissing ->
            if (isMissing) textField(model.artistState, "artist")
        }
        flowBlock(model.stageState) { stage ->
            context(model) {
                when (stage) {
                    null -> Unit
                    MusicShareStage.Unshared -> {
                        textBlock("Share this music with the Streetlight community?")
                        button("Share", model::share, Accent)
                    }
                    MusicShareStage.Changed -> {
                        textBlock("The music has changed since it was shared.")
                        row {
                            button("Sync", model::share, Accent)
                            stopSharingButton()
                        }
                    }
                    MusicShareStage.Current -> {
                        textBlock("Shared and up to date.")
                        stopSharingButton()
                    }
                    MusicShareStage.NotOwned -> textBlock("This music is shared by another streetlighter.")
                }
            }
        }
        textBlock("Sharing performances is coming soon.", modify(TextAlignCenter, Italic, TextSmall, OpacityHigh))
    }
}

/** A button that stops sharing the music once the star confirms it. */
context(model: MusicShare)
private fun ViewScope.stopSharingButton() {
    val popoverId = Id(Uuid.random().toString())
    confirmPopover(
        id = popoverId,
        text = "Remove the notation from Streetlight? Copies on other shelves remain.",
        confirmText = "Stop sharing",
        onConfirm = model::stopSharing,
    )
    button("Stop sharing") { setPopoverTarget(popoverId, true) }
}
