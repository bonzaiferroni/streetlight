package streetlight.web.view

import kampfire.model.Tap
import kampfire.model.combine
import kampfire.model.storeOf
import kampfire.model.tapOf
import koala.SvgFile
import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.flowModifier
import koala.dom.launchEffect
import koala.dom.layout.flowBlock
import koala.modifier.*
import koala.page.Id
import streetlight.web.model.AudioMic
import streetlight.web.model.AudioMicPhase
import streetlight.web.utility.toDurationText

/**
 * Renders [model] as a card on one line: the button that records, the button that plays the recording once there is
 * one, a screen that shows it, and a gear that opens the popover [configId] when given. The screen shows [hint] before
 * the first recording and [statusState] in its corner, and the card glows in the accent while a recording is made.
 */
context(model: AudioMic)
fun ViewScope.audioMic(hint: String, configId: Id? = null, statusState: Tap<String>? = null) {
    val level = storeOf(0f)
    val isRecordingState = model.phaseState.tapOf { it == AudioMicPhase.Recording }
    card(modify(AudioMicStyle.Card, FlexDirectionRow, AlignItemsCenter, Gap(1), Padding(1), Outline, IconSize(5))) {
        flowBlock(model.phaseState) { phase ->
            when (phase) {
                AudioMicPhase.Recording -> orbButton(SvgFile.PlayerStop.filled, "Stop", model::stop, OrbSize.Small, level)
                AudioMicPhase.Busy -> orbButton(SvgFile.Microphone.large, "Record", null, OrbSize.Small)
                else -> orbButton(SvgFile.Microphone.large, "Record", model::record, OrbSize.Small)
            }
        }
        playButton()
        micScreen(hint, statusState) { level.set(it) }
        configId?.let { id ->
            button(SvgFile.Gear.large, "Settings") { setPopoverTarget(id, true) }
        }
    }
        .flowModifier(isRecordingState, AccentBg, contentScope)
        .flowModifier(isRecordingState.tapOf { !it }, PrimaryBg, contentScope)
}

/** The button that plays the recording or stops it, shown while there is one to play. */
context(model: AudioMic)
private fun ViewScope.playButton() {
    val phaseState = model.phaseState.combine(model.waveState) { phase, wave -> phase.takeIf { wave != null } }
    flowBlock(phaseState, AudioMicStyle.Play) { phase ->
        when (phase) {
            AudioMicPhase.Idle -> button(SvgFile.PlayerPlay.filled, "Play", { model.play() })
            AudioMicPhase.Playing -> button(SvgFile.PlayerStop.filled, "Stop", model::stop)
            else -> Unit
        }
    }
}

/**
 * The screen of the mic: the recording as it is made, telling [onLevel] its loudness, or the latest, or [hint], with
 * [statusState] in the corner.
 */
context(model: AudioMic)
private fun ViewScope.micScreen(hint: String, statusState: Tap<String>?, onLevel: (Float) -> Unit) {
    // playback moves over the recording already drawn
    val screenState = model.phaseState.tapOf { if (it == AudioMicPhase.Playing) AudioMicPhase.Idle else it }
    flowBlock(screenState, modify(AudioMicStyle.Screen, OutlineLow)) { phase ->
        when (phase) {
            AudioMicPhase.Recording -> {
                val seconds = storeOf(0.0)
                liveWave(model::livePeaks, onLevel, { seconds.set(it) })
                val time = textBlock(0.0.toDurationText(), AudioMicStyle.Time)
                launchEffect("audioMic > time") { seconds.flow.collect { time.textContent = it.toDurationText() } }
            }
            AudioMicPhase.Busy -> Unit
            else -> flowBlock(model.waveState) { wave ->
                if (wave == null) textBlock(hint, AudioMicStyle.Hint)
                else {
                    recordedWave(wave, model::playheadSeconds, { model.play(it) })
                    textBlock(wave.durationSeconds.toDurationText(), AudioMicStyle.Time)
                }
            }
        }
        statusState?.let { state -> flowBlock(state, AudioMicStyle.Status) { textBlock(it) } }
    }.flowModifier(screenState.tapOf { it != AudioMicPhase.Idle }, AudioMicStyle.Live, contentScope)
}
