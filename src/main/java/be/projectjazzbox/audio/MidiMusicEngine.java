package be.projectjazzbox.audio;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiEvent;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.Sequence;
import javax.sound.midi.Sequencer;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.Synthesizer;
import javax.sound.midi.Track;

/**
 * A small General MIDI loop engine. It creates a four-bar arrangement in code,
 * so JazzBox does not need external sample files to make sound.
 */
public final class MidiMusicEngine implements MusicEngine {

    private static final int PPQ = 24;
    private static final int TICKS_PER_STEP = 6;
    private static final int TICKS_PER_BAR = 16 * TICKS_PER_STEP;
    private static final int BARS = 4;

    private final Sequencer sequencer;
    private final Synthesizer synthesizer;
    private final int[] selectedPatterns = {0, 0, 0, 0};
    private int tempo = 120;

    public MidiMusicEngine() throws MidiUnavailableException {
        sequencer = MidiSystem.getSequencer(false);
        synthesizer = MidiSystem.getSynthesizer();

        synthesizer.open();
        sequencer.getTransmitter().setReceiver(synthesizer.getReceiver());
        sequencer.open();

        try {
            rebuildSequence();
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
        int trackIndex = switch (instrument.toLowerCase()) {
            case "drums" -> 0;
            case "bass" -> 1;
            case "piano" -> 2;
            case "saxophone" -> 3;
            default -> throw new IllegalArgumentException("Unknown instrument: " + instrument);
        };

        int patternCount = patternCount(trackIndex);
        selectedPatterns[trackIndex] = Math.floorMod(patternIndex, patternCount);

        try {
            boolean wasRunning = sequencer.isRunning();
            rebuildSequence();
            if (wasRunning) {
                sequencer.start();
            }
        } catch (InvalidMidiDataException exception) {
            throw new IllegalStateException("Could not update the arrangement.", exception);
        }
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
        if (synthesizer.isOpen()) {
            synthesizer.close();
        }
    }

    private void rebuildSequence() throws InvalidMidiDataException {
        Sequence sequence = new Sequence(Sequence.PPQ, PPQ);
        addDrums(sequence.createTrack(), selectedPatterns[0]);
        addBass(sequence.createTrack(), selectedPatterns[1]);
        addPiano(sequence.createTrack(), selectedPatterns[2]);
        addSaxophone(sequence.createTrack(), selectedPatterns[3]);

        sequencer.setSequence(sequence);
        sequencer.setTempoInBPM(tempo);
        sequencer.setLoopStartPoint(0);
        sequencer.setLoopEndPoint(-1);
        sequencer.setLoopCount(Sequencer.LOOP_CONTINUOUSLY);
    }

    private static int patternCount(int trackIndex) {
        return switch (trackIndex) {
            case 0 -> 3;
            case 1 -> 3;
            case 2 -> 3;
            case 3 -> 3;
            default -> throw new IllegalArgumentException("Unknown track.");
        };
    }

    private static void addDrums(Track track, int pattern) throws InvalidMidiDataException {
        int[][][] grooves = {
                {{0, 36}, {4, 42}, {6, 38}, {8, 36}, {12, 42}, {14, 38}},
                {{0, 36}, {2, 42}, {4, 42}, {6, 38}, {8, 36}, {10, 42}, {12, 42}, {14, 38}},
                {{0, 36}, {3, 42}, {4, 38}, {7, 42}, {8, 36}, {11, 42}, {12, 38}, {15, 42}}
        };
        for (int bar = 0; bar < BARS; bar++) {
            for (int[] hit : grooves[pattern]) {
                int velocity = hit[1] == 42 ? 62 : 96;
                addNote(track, 9, hit[1], velocity, bar * TICKS_PER_BAR + hit[0] * TICKS_PER_STEP, 3);
            }
        }
    }

    private static void addBass(Track track, int pattern) throws InvalidMidiDataException {
        int[][][] phrases = {
                {{0, 36}, {4, 43}, {8, 41}, {12, 43}},
                {{0, 36}, {3, 38}, {6, 43}, {8, 41}, {11, 43}, {14, 45}},
                {{0, 36}, {8, 36}}
        };
        addProgram(track, 0, 33);
        for (int bar = 0; bar < BARS; bar++) {
            for (int[] note : phrases[pattern]) {
                addNote(track, 0, note[1], 88, bar * TICKS_PER_BAR + note[0] * TICKS_PER_STEP, 5);
            }
        }
    }

    private static void addPiano(Track track, int pattern) throws InvalidMidiDataException {
        int[][] chords = {
                {48, 52, 55, 59},
                {48, 51, 55, 58},
                {48, 55, 59, 64}
        };
        addProgram(track, 1, 0);
        for (int bar = 0; bar < BARS; bar++) {
            int[] chord = chords[pattern];
            int[] beats = pattern == 2 ? new int[]{0} : new int[]{0, 8};
            for (int beat : beats) {
                for (int note : chord) {
                    addNote(track, 1, note, 54, bar * TICKS_PER_BAR + beat * TICKS_PER_STEP, 10);
                }
            }
        }
    }

    private static void addSaxophone(Track track, int pattern) throws InvalidMidiDataException {
        int[][][] phrases = {
                {{2, 67}, {5, 69}, {8, 72}, {11, 74}, {14, 72}},
                {{0, 72}, {4, 74}, {7, 76}, {10, 74}, {13, 69}},
                {{3, 67}, {7, 72}, {11, 74}, {15, 76}}
        };
        addProgram(track, 2, 65);
        for (int bar = 0; bar < BARS; bar++) {
            for (int[] note : phrases[pattern]) {
                addNote(track, 2, note[1], 72, bar * TICKS_PER_BAR + note[0] * TICKS_PER_STEP, 4);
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
