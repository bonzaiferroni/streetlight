package streetlight.model.music.sound

/**
 * An instrument that sounds notes as its [sound], named in a MIDI file by its General MIDI [program], counted from 0. The
 * notes of a chord start [strumSeconds] apart, the lowest first on a stroke down and last on a stroke up.
 */
enum class SynthInstrument(
    val program: Int,
    val sound: NoteSound,
    val strumSeconds: Double = 0.0,
) {
    Guitar(
        program = 25,
        sound = StringSound(
            sustainSeconds = 5.0,
            highsSeconds = 0.6,
            pickHertz = 3000.0,
            pickPlace = 0.18,
            pickNoise = 0.25,
            body = 1.2,
            releaseSeconds = 0.12,
        ),
        strumSeconds = 0.008,
    ),
    BrushedGuitar(
        program = 25,
        sound = StringSound(
            sustainSeconds = 5.0,
            highsSeconds = 0.6,
            pickHertz = 1600.0,
            pickPlace = 0.25,
            pickNoise = 0.05,
            body = 0.4,
            releaseSeconds = 0.12,
            bloomSeconds = 0.012,
        ),
        strumSeconds = 0.008,
    ),
    Keyboard(
        program = 4,
        sound = HammerSound(
            sustainSeconds = 9.0,
            highsFade = 0.4,
            hammerHertz = 2000.0,
            bloomSeconds = 0.004,
            knock = 1.2,
            detuneCents = 1.2,
            stiffness = 1.0,
            releaseSeconds = 0.15,
        ),
    ),
    Piano(
        program = 0,
        sound = HammerSound(
            sustainSeconds = 5.0,
            highsFade = 0.5,
            hammerHertz = 2300.0,
            bloomSeconds = 0.005,
            knock = 4.7,
            detuneCents = 3.3,
            stiffness = 1.9,
            releaseSeconds = 0.15,
            softHammer = 0.12,
            softSustain = 4.0,
            softDetune = 0.25,
        ),
    ),
    Bass(
        program = 33,
        sound = StringSound(
            sustainSeconds = 5.0,
            highsSeconds = 0.25,
            pickHertz = 900.0,
            pickPlace = 0.25,
            pickNoise = 0.15,
            body = 0.0,
            releaseSeconds = 0.08,
        ),
    ),
    Voice(
        program = 53,
        sound = ToneSound,
    ),
}

/** This instrument with its strings brushed rather than plucked, itself where it has no such sound. */
val SynthInstrument.brushed get() = if (this == SynthInstrument.Guitar) SynthInstrument.BrushedGuitar else this
