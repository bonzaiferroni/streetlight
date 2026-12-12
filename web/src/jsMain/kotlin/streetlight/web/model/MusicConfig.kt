package streetlight.web.model

import kotlinx.coroutines.CoroutineScope
import streetlight.model.music.text.NotationStyle
import streetlight.model.music.text.PitchSnap
import streetlight.model.music.text.TimeSnap
import streetlight.web.utility.localStoreOf

class MusicConfig(
    private val scope: CoroutineScope,
) {
    val notationStyleState = localStoreOf(scope, NOTATION_STYLE_KEY, NotationStyle.Letters)
    val notationViewState = localStoreOf(scope, NOTATION_VIEW_KEY, NotationView.Both)
    val isLyricsShownState = localStoreOf(scope, LYRICS_SHOWN_KEY, true)
    val isClickOnState = localStoreOf(scope, CLICK_ON_KEY, true)
    val pitchSnapState = localStoreOf(scope, PITCH_SNAP_KEY, PitchSnap.Scale)
    val timeSnapState = localStoreOf(scope, TIME_SNAP_KEY, TimeSnap.Sixteenth)
}

private const val NOTATION_STYLE_KEY = "streetlight.notation-style"
private const val NOTATION_VIEW_KEY = "streetlight.notation-view"
private const val LYRICS_SHOWN_KEY = "streetlight.lyrics-shown"
private const val CLICK_ON_KEY = "streetlight.click-on"
private const val PITCH_SNAP_KEY = "streetlight.pitch-snap"
private const val TIME_SNAP_KEY = "streetlight.time-snap"