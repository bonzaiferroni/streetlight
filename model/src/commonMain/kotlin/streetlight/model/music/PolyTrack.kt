package streetlight.model.music

import kotlinx.serialization.Serializable

/** A polyphonic track played on [instrument], any number of notes sounding together, each on its own. */
@Serializable
data class PolyTrack(
    override val trackId: TrackId,
    override val musicId: MusicId,
    override val name: String,
    override val notations: List<Passage>,
    override val arrangements: List<Arrangement>,
    override val sections: Map<SectionId, NotationId>,
    override val capo: Int? = null,
    val instrument: PolyInstrument = PolyInstrument.Piano,
) : Track {
    override val trackType get() = TrackType.Poly
}

/** The instrument that sounds a poly track. */
@Serializable
enum class PolyInstrument { Piano, Guitar }

/**
 * The [notes] of a poly notation, sorted by start and then by pitch, with no two of one pitch sounding at once. Those
 * before its [downbeat] are a pickup that sounds at the end of the measure before it.
 */
@Serializable
data class Passage(
    override val notationId: NotationId,
    override val name: String?,
    val notes: List<PolyNote>,
    override val length: Beats,
    override val downbeat: Beats = Beats(0),
    override val measuresPerLine: Int = 4,
) : Notation {
    override val trackType get() = TrackType.Poly
    override val articulation get() = Articulation.Normal
    override val dynamic get() = Dynamic.MezzoForte
}

/** A note at [interval] held for [beats], [start] after its passage's first downbeat, or before it when negative. */
@Serializable
data class PolyNote(
    val start: Beats,
    val interval: Interval,
    val beats: Beats,
)
