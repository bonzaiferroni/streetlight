// The phrases the lab plays. A note is { beat, beats, midis, strike, instrument }, its instrument the one under the ear
// when it names none.

const LETTERS = { C: 0, D: 2, E: 4, F: 5, G: 7, A: 9, B: 11 };

/** The MIDI number of [name], as "Db5" or "F#3". */
export function midiOf(name) {
    const [, letter, mark, octave] = /^([A-G])([b#]?)(\d)$/.exec(name);
    return LETTERS[letter] + (mark === "#" ? 1 : mark === "b" ? -1 : 0) + (Number(octave) + 1) * 12;
}

/** The notes of [text] from [beat]: each a name or names joined by `+`, then its beats, `z` a rest, as "C4+E4 2 z 1". */
function line(text, { beat = 0, strike = 0.6, instrument } = {}) {
    const tokens = text.trim().split(/\s+/);
    const notes = [];
    for (let i = 0; i < tokens.length; i += 2) {
        const beats = Number(tokens[i + 1]);
        if (tokens[i] !== "z") notes.push({ beat, beats, midis: tokens[i].split("+").map(midiOf), strike, instrument });
        beat += beats;
    }
    return notes;
}

const CHIME = "z 1 Db5+Db6 1 z 1 Db5+Db6 1 ";
const WEATHER_CHORDS = "Db3+F3+Ab3+Db4 4 Gb3+Bb3+Db4 4 F3+Ab3+Db4 4 Eb3+Ab3+C4 4";

const STRUMS = ["C3+E3+G3+C4+E4", "G2+B2+D3+G3+B3+G4", "A2+E3+A3+C4+E4", "F2+C3+F3+A3+C4+F4"];

export const PHRASES = [
    { name: "The Weather, chime", note: "The octave on 2 and 4", bpm: 92, beats: 16, notes: line(CHIME.repeat(4), { strike: 0.45 }) },
    {
        name: "The Weather, together",
        note: "Keyboard chime over guitar chords, whichever instrument is chosen",
        bpm: 92,
        beats: 16,
        notes: [
            ...line(CHIME.repeat(4), { strike: 0.35, instrument: "keyboard" }),
            ...line(WEATHER_CHORDS, { strike: 0.6, instrument: "guitar" }),
        ],
    },
    {
        name: "Strummed chords",
        note: "C, G, Am, F",
        bpm: 100,
        beats: 16,
        notes: STRUMS.flatMap((chord, bar) => [
            ...line(`${chord} 1.5`, { beat: bar * 4, strike: 0.8 }),
            ...line(`${chord} 0.5 ${chord} 1 ${chord} 1`, { beat: bar * 4 + 1.5, strike: 0.5 }),
        ]),
    },
    {
        name: "Picked chords",
        note: "One string at a time, each left ringing",
        bpm: 96,
        beats: 16,
        notes: STRUMS.flatMap((chord, bar) => {
            const strings = chord.split("+");
            const last = strings.length - 1;
            return [0, 2, 3, last, 3, 2, last, 2].map((string, i) => ({
                beat: bar * 4 + i / 2,
                // a string rings until it is picked again or the chord changes
                beats: 4 - i / 2,
                midis: [midiOf(strings[string])],
                strike: i === 0 ? 0.75 : 0.5,
            }));
        }),
    },
    {
        name: "Minuet in G",
        note: "Two hands, eight measures",
        bpm: 120,
        beats: 24,
        notes: [
            ...line(`D5 1 G4 .5 A4 .5 B4 .5 C5 .5 D5 1 G4 1 G4 1 E5 1 C5 .5 D5 .5 E5 .5 F#5 .5 G5 1 G4 1 G4 1
                C5 1 D5 .5 C5 .5 B4 .5 A4 .5 B4 1 C5 .5 B4 .5 A4 .5 G4 .5 F#4 1 G4 .5 A4 .5 B4 .5 G4 .5 A4 3`),
            ...line("G3+B3+D4 2 A3 1 B3 3 C4 3 B3 3 A3 3 G3 3 D4 1 B3 1 G3 1 D4 1 D3 .5 C4 .5 B3 .5 A3 .5", { strike: 0.45 }),
        ],
    },
    {
        name: "Low to high",
        note: "Every octave, to find where a sound stops fitting",
        bpm: 80,
        beats: 12,
        notes: line("E2 1 B2 1 E3 1 B3 1 E4 1 B4 1 E5 1 B5 1 E6 1 E2+E3 3"),
    },
    {
        name: "Soft to hard",
        note: "The same note, struck harder each time",
        bpm: 80,
        beats: 8,
        notes: [0.1, 0.25, 0.4, 0.55, 0.7, 0.85, 1].flatMap((strike, beat) => line("A3 1", { beat, strike })),
    },
];
