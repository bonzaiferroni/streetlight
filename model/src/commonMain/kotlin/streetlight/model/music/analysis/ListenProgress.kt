package streetlight.model.music.analysis

import kotlinx.serialization.Serializable

/** The steps of a [ListenAnalysis], in the order the analysis takes them. */
enum class ListenStep { Key, Tempo, Sections, Chords, Bass, Melody, Drums }

/** The [step] of a listen analysis just ended, and the [analysis] found so far. */
@Serializable
data class ListenProgress(val step: ListenStep, val analysis: ListenAnalysis)
