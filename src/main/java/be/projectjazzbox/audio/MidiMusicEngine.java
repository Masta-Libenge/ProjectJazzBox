package be.projectjazzbox.audio;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiChannel;
import javax.sound.midi.MidiEvent;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.Sequence;
import javax.sound.midi.Sequencer;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.Synthesizer;
import javax.sound.midi.Track;

/** Generates and plays a four-bar General MIDI jazz-funk arrangement. */
public final class MidiMusicEngine implements MusicEngine {

    private static final int PPQ = 24;
    private static final int TICKS_PER_STEP = 6;
    private static final int TICKS_PER_BAR = 16 * TICKS_PER_STEP;
    private static final int BARS = 4;
    private static final int PATTERN_COUNT = 4;
    private static final int TRACK_COUNT = 9;

    private final Sequencer sequencer;
    private final Synthesizer synthesizer;
    private final int[] selectedPatterns = new int[TRACK_COUNT];
    private final int[] volumes = {127, 127, 127, 127, 127, 127, 127, 127, 127};
    private final boolean[] muted = new boolean[TRACK_COUNT];
    private int soloTrack = -1;
    private int tempo = 120;

    public MidiMusicEngine() throws MidiUnavailableException {
        sequencer = MidiSystem.getSequencer(false);
        synthesizer = MidiSystem.getSynthesizer();
        synthesizer.open();
        // Lead instruments and extra percussion are optional until added by the user.
        for (int i = 3; i < TRACK_COUNT; i++) muted[i] = true;
        sequencer.getTransmitter().setReceiver(synthesizer.getReceiver());
        sequencer.open();
        try {
            rebuildSequence();
            applyAllTrackVolumes();
        } catch (InvalidMidiDataException exception) {
            close();
            throw new IllegalStateException("Could not create the starter arrangement.", exception);
        }
    }

    @Override
    public synchronized void setTempo(int beatsPerMinute) {
        tempo = Math.max(60, Math.min(200, beatsPerMinute));
        sequencer.setTempoInBPM(tempo);
    }

    @Override
    public synchronized void setPattern(String instrument, int patternIndex) {
        int index = trackIndex(instrument);
        selectedPatterns[index] = Math.floorMod(patternIndex, PATTERN_COUNT);
        try {
            boolean wasRunning = sequencer.isRunning();
            rebuildSequence();
            applyAllTrackVolumes();
            if (wasRunning) sequencer.start();
        } catch (InvalidMidiDataException exception) {
            throw new IllegalStateException("Could not update the arrangement.", exception);
        }
    }

    @Override
    public synchronized void setMuted(String instrument, boolean isMuted) {
        int index = trackIndex(instrument);
        muted[index] = isMuted;
        applyTrackVolume(index);
    }

    @Override
    public synchronized void setSolo(String instrument, boolean solo) {
        int index = trackIndex(instrument);
        soloTrack = solo ? index : (soloTrack == index ? -1 : soloTrack);
        applyAllTrackVolumes();
    }

    @Override
    public synchronized void setVolume(String instrument, int volume) {
        int index = trackIndex(instrument);
        volumes[index] = Math.max(0, Math.min(100, volume)) * 127 / 100;
        applyTrackVolume(index);
    }

    @Override
    public synchronized void play() {
        if (!sequencer.isRunning()) {
            sequencer.setTempoInBPM(tempo);
            sequencer.setLoopStartPoint(0);
            sequencer.setLoopEndPoint(-1);
            sequencer.setLoopCount(Sequencer.LOOP_CONTINUOUSLY);
            sequencer.start();
        }
    }

    @Override
    public synchronized void stop() {
        sequencer.stop();
        sequencer.setTickPosition(0);
    }

    @Override
    public synchronized void close() {
        if (sequencer.isOpen()) {
            sequencer.stop();
            sequencer.close();
        }
        if (synthesizer.isOpen()) synthesizer.close();
    }

    private void applyAllTrackVolumes() {
        for (int i = 0; i < volumes.length; i++) applyTrackVolume(i);
    }

    private void applyTrackVolume(int index) {
        int channelIndex = index == 0 ? 9 : index - 1;
        boolean excludedBySolo = soloTrack != -1 && soloTrack != index;
        int level = muted[index] || excludedBySolo ? 0 : volumes[index];
        MidiChannel[] channels = synthesizer.getChannels();
        if (channelIndex < channels.length && channels[channelIndex] != null) {
            channels[channelIndex].controlChange(7, level);
        }
    }

    private static int trackIndex(String instrument) {
        return switch (instrument.toLowerCase()) {
            case "drums" -> 0;
            case "bass" -> 1;
            case "piano" -> 2;
            case "saxophone" -> 3;
            case "electric guitar" -> 4;
            case "trombone" -> 5;
            case "djembe" -> 6;
            case "african drums" -> 7;
            case "trumpet" -> 8;
            default -> throw new IllegalArgumentException("Unknown instrument: " + instrument);
        };
    }

    private void rebuildSequence() throws InvalidMidiDataException {
        Sequence sequence = new Sequence(Sequence.PPQ, PPQ);
        addDrums(sequence.createTrack(), selectedPatterns[0]);
        addBass(sequence.createTrack(), selectedPatterns[1]);
        addPiano(sequence.createTrack(), selectedPatterns[2]);
        addSaxophone(sequence.createTrack(), selectedPatterns[3]);
        addElectricGuitar(sequence.createTrack(), selectedPatterns[4]);
        addTrombone(sequence.createTrack(), selectedPatterns[5]);
        addDjembe(sequence.createTrack(), selectedPatterns[6]);
        addAfricanDrums(sequence.createTrack(), selectedPatterns[7]);
        addTrumpet(sequence.createTrack(), selectedPatterns[8]);
        sequencer.setSequence(sequence);
        sequencer.setTempoInBPM(tempo);
        sequencer.setLoopStartPoint(0);
        sequencer.setLoopEndPoint(-1);
        sequencer.setLoopCount(Sequencer.LOOP_CONTINUOUSLY);
    }

    /*
     * Every instrument has four distinct arrangements. The parts use a shared
     * C-minor/blues vocabulary, with F and G dominant colours in the later bars.
     * The fourth bar gets small fills/turnarounds so the loop has a sense of shape.
     */

    private static void addDrums(Track track, int pattern) throws InvalidMidiDataException {
        // Each hit: sixteenth-note step, GM drum note, velocity, duration.
        int[][][] grooves = {
            // Tight funk pocket
            {{0,36,112,3},{4,42,58,2},{6,38,100,3},{8,36,92,3},
             {10,42,54,2},{12,42,68,2},{14,38,104,3}},
            // Broken-beat accents
            {{0,36,110,3},{2,42,52,2},{3,38,92,3},{6,42,62,2},
             {7,36,84,3},{8,42,55,2},{11,38,106,3},{14,42,66,2}},
            // Half-time stomp with busy hats
            {{0,36,115,3},{2,42,55,2},{4,42,62,2},{6,42,56,2},
             {8,38,112,3},{10,42,58,2},{12,36,96,3},{14,42,68,2}},
            // Driving syncopated fusion groove
            {{0,36,116,3},{2,42,60,2},{4,38,102,3},{5,42,52,2},
             {7,36,88,3},{8,42,66,2},{10,38,110,3},{12,36,96,3},{15,42,74,2}}
        };
        for (int bar = 0; bar < BARS; bar++) {
            for (int[] hit : grooves[pattern]) {
                addNote(track, 9, hit[1], hit[2],
                        bar * TICKS_PER_BAR + hit[0] * TICKS_PER_STEP, hit[3]);
            }
            // A short tom/snare pickup at the end of the phrase.
            if (bar == 3) {
                addNote(track, 9, pattern == 2 ? 45 :  tomFor(pattern), 82,
                        bar * TICKS_PER_BAR + 14 * TICKS_PER_STEP, 3);
            }
        }
    }

    private static int tomFor(int pattern) {
        return pattern == 1 ? 47 : 50;
    }

    private static void addBass(Track track, int pattern) throws InvalidMidiDataException {
        // step, semitone offset from the current bar root, note length in steps
        int[][][] lines = {
            // Repeating, punchy funk line
            {{0,0,3},{3,0,2},{6,7,2},{8,3,3},{12,5,2},{14,7,2}},
            // Walking motion with chromatic approach notes
            {{0,0,3},{3,4,2},{4,7,2},{7,10,2},{8,3,3},{11,5,2},{12,7,2},{15,11,1}},
            // Spacious octave groove
            {{0,0,5},{6,12,2},{8,3,4},{14,7,2}},
            // Busy syncopated fusion bass
            {{0,0,2},{2,7,2},{4,10,2},{6,12,2},{7,11,1},
             {8,3,2},{10,7,2},{12,5,2},{14,10,2}}
        };
        int[] roots = {36, 41, 43, 38}; // C, F, G, D
        addProgram(track, 0, 33); // Fingered electric bass
        for (int bar = 0; bar < BARS; bar++) {
            int root = roots[bar];
            for (int[] note : lines[pattern]) {
                int pitch = root + note[1];
                addNote(track, 0, pitch, note[1] == 0 ? 104 : 84,
                        bar * TICKS_PER_BAR + note[0] * TICKS_PER_STEP,
                        note[2] * TICKS_PER_STEP - 1);
            }
        }
    }

    private static void addPiano(Track track, int pattern) throws InvalidMidiDataException {
        // Compact dominant/minor voicings: Cm7, F7, G7 and Dm7b5.
        int[][] chords = {
            {48,51,55,58}, {53,57,60,63}, {55,59,62,65}, {50,53,56,60}
        };
        int[][][] rhythms = {
            // Offbeat chord stabs
            {{2,3},{6,2},{10,3},{14,2}},
            // Loose, conversational comping
            {{0,4},{5,2},{8,3},{13,2}},
            // Sparse sustained colour
            {{0,12},{8,6}},
            // Dense syncopated punches
            {{1,2},{4,2},{7,3},{9,2},{12,2},{15,1}}
        };
        addProgram(track, 1, 4); // Electric piano 1
        for (int bar = 0; bar < BARS; bar++) {
            int[] chord = chords[bar];
            for (int[] hit : rhythms[pattern]) {
                for (int note : chord) {
                    addNote(track, 1, note, pattern == 2 ? 48 : 70,
                            bar * TICKS_PER_BAR + hit[0] * TICKS_PER_STEP,
                            hit[1] * TICKS_PER_STEP - 1);
                }
            }
        }
    }

    private static void addSaxophone(Track track, int pattern) throws InvalidMidiDataException {
        // step, pitch, duration. Each bar is a different melodic response.
        int[][][] phrases = {
            // Short, memorable blue-note hooks
            {{2,67,2},{5,70,2},{8,72,3},{12,75,2},{14,72,2}},
            // Rising then falling phrase
            {{0,60,3},{4,63,2},{7,65,2},{9,67,3},{13,70,2}},
            // Call and response: leave room between statements
            {{1,72,3},{5,75,2},{11,70,3},{14,67,2}},
            // More urgent fusion line
            {{0,67,2},{2,70,2},{4,72,2},{7,75,2},{8,77,2},{10,75,2},{12,72,2},{15,70,1}}
        };
        int[][] barPitches = {
            {0,2,3,2}, {0,3,5,3}, {0,2,0,-2}, {0,3,5,7}
        };
        addProgram(track, 2, 65); // Alto sax
        for (int bar = 0; bar < BARS; bar++) {
            for (int[] note : phrases[pattern]) {
                int pitch = note[1] + barPitches[pattern][bar];
                addNote(track, 2, pitch, 78,
                        bar * TICKS_PER_BAR + note[0] * TICKS_PER_STEP,
                        note[2] * TICKS_PER_STEP - 1);
            }
        }
    }

    private static void addElectricGuitar(Track track, int pattern) throws InvalidMidiDataException {
        int[][][] riffs = {
            // Muted-sounding clipped funk stabs
            {{0,60,2},{3,63,2},{6,67,2},{8,70,2},{11,67,2},{14,63,2}},
            // Climbing syncopated riff
            {{0,60,2},{2,63,2},{5,67,2},{7,70,2},{8,72,2},{11,70,2},{14,67,2}},
            // Sparse octave punctuation
            {{0,60,4},{8,72,3},{12,67,3}},
            // Busier blues-fusion run
            {{0,60,2},{2,63,1},{3,65,2},{6,67,2},{7,70,1},
             {8,72,2},{10,70,2},{12,67,2},{14,63,2}}
        };
        addProgram(track, 3, 29); // Overdriven electric guitar
        for (int bar = 0; bar < BARS; bar++) {
            int transposition = new int[]{0,5,7,3}[bar];
            for (int[] note : riffs[pattern]) {
                addNote(track, 3, note[1] + transposition, 74,
                        bar * TICKS_PER_BAR + note[0] * TICKS_PER_STEP,
                        note[2] * TICKS_PER_STEP - 1);
            }
        }
    }


    private static void addTrombone(Track track, int pattern) throws InvalidMidiDataException {
        int[][][] phrases = {
            {{0,48,3},{4,51,2},{7,55,3},{11,58,2},{14,55,2}},
            {{2,55,3},{6,58,2},{8,60,3},{13,58,2}},
            {{0,60,4},{8,55,4},{12,53,3}},
            {{0,48,2},{2,51,2},{4,55,2},{7,58,2},{8,60,2},{10,63,2},{12,60,2},{15,58,1}}
        };
        int[][] barOffsets = {{0,2,3,2},{0,3,5,3},{0,2,0,-2},{0,3,5,7}};
        addProgram(track, 4, 57); // GM trombone
        for (int bar = 0; bar < BARS; bar++) {
            for (int[] note : phrases[pattern]) {
                addNote(track, 4, note[1] + barOffsets[pattern][bar], 82,
                        bar * TICKS_PER_BAR + note[0] * TICKS_PER_STEP,
                        note[2] * TICKS_PER_STEP - 1);
            }
        }
    }

    private static void addDjembe(Track track, int pattern) throws InvalidMidiDataException {
        // GM has no dedicated djembe patch; Taiko Drum is used as a practical
        // built-in hand-drum approximation so no external sound pack is needed.
        int[][][] rhythms = {
            {{0,48,112,3},{3,50,78,2},{6,53,94,2},{8,48,104,3},{11,50,82,2},{14,53,96,2}},
            {{0,48,112,3},{2,53,70,2},{4,50,88,2},{7,53,78,2},{8,48,106,3},{10,50,82,2},{13,53,90,2},{15,50,76,1}},
            {{0,48,116,4},{6,50,76,2},{8,53,100,3},{12,50,84,2}},
            {{0,48,112,2},{2,50,82,2},{3,53,74,2},{5,50,86,2},{7,53,78,2},{8,48,108,2},{10,50,88,2},{12,53,98,2},{14,50,86,2}}
        };
        addProgram(track, 5, 116); // GM Taiko Drum
        for (int bar = 0; bar < BARS; bar++) {
            for (int[] hit : rhythms[pattern]) {
                addNote(track, 5, hit[1], hit[2],
                        bar * TICKS_PER_BAR + hit[0] * TICKS_PER_STEP, hit[3]);
            }
        }
    }

    private static void addAfricanDrums(Track track, int pattern) throws InvalidMidiDataException {
        // A second built-in percussion colour: melodic toms with interlocking
        // low/high calls. It is intentionally a separate part from the main kit.
        int[][][] rhythms = {
            {{0,45,110,3},{4,50,78,2},{6,47,92,2},{8,45,102,3},{12,50,82,2},{14,47,96,2}},
            {{0,45,112,3},{3,47,82,2},{5,50,88,2},{7,47,78,2},{8,45,104,3},{11,50,94,2},{14,47,90,2}},
            {{0,45,116,4},{4,47,78,2},{8,50,104,3},{12,47,86,2}},
            {{0,45,112,2},{2,47,84,2},{4,50,92,2},{6,47,80,2},{8,45,106,2},{10,50,92,2},{12,47,96,2},{15,50,78,1}}
        };
        addProgram(track, 6, 117); // GM melodic tom
        for (int bar = 0; bar < BARS; bar++) {
            for (int[] hit : rhythms[pattern]) {
                addNote(track, 6, hit[1], hit[2],
                        bar * TICKS_PER_BAR + hit[0] * TICKS_PER_STEP, hit[3]);
            }
        }
    }

    private static void addTrumpet(Track track, int pattern) throws InvalidMidiDataException {
        int[][][] phrases = {
            {{1,67,2},{4,70,2},{7,72,3},{11,75,2},{14,77,2}},
            {{0,72,3},{4,75,2},{6,77,2},{9,79,3},{13,75,2}},
            {{2,75,4},{8,72,3},{13,70,2}},
            {{0,67,2},{2,70,2},{4,72,2},{6,75,2},{8,79,2},{10,77,2},{12,75,2},{15,72,1}}
        };
        int[][] barOffsets = {{0,2,3,2},{0,3,5,3},{0,2,0,-2},{0,3,5,7}};
        addProgram(track, 7, 56); // GM trumpet
        for (int bar = 0; bar < BARS; bar++) {
            for (int[] note : phrases[pattern]) {
                addNote(track, 7, note[1] + barOffsets[pattern][bar], 82,
                        bar * TICKS_PER_BAR + note[0] * TICKS_PER_STEP,
                        note[2] * TICKS_PER_STEP - 1);
            }
        }
    }

    private static void addProgram(Track track, int channel, int program) throws InvalidMidiDataException {
        ShortMessage message = new ShortMessage();
        message.setMessage(ShortMessage.PROGRAM_CHANGE, channel, program, 0);
        track.add(new MidiEvent(message, 0));
    }

    private static void addNote(Track track, int channel, int note, int velocity, long start, long length)
            throws InvalidMidiDataException {
        ShortMessage on = new ShortMessage();
        on.setMessage(ShortMessage.NOTE_ON, channel, note, velocity);
        track.add(new MidiEvent(on, start));
        ShortMessage off = new ShortMessage();
        off.setMessage(ShortMessage.NOTE_OFF, channel, note, 0);
        track.add(new MidiEvent(off, start + length));
    }
}
