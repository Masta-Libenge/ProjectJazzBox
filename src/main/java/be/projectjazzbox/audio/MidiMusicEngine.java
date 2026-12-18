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

/** Generates and plays a four-bar General MIDI jazz-funk loop. */
public final class MidiMusicEngine implements MusicEngine {

    private static final int PPQ = 24;
    private static final int TICKS_PER_STEP = 6;
    private static final int TICKS_PER_BAR = 16 * TICKS_PER_STEP;
    private static final int BARS = 4;
    private static final int TRACK_COUNT = 5;

    private final Sequencer sequencer;
    private final Synthesizer synthesizer;
    private final int[] selectedPatterns = new int[TRACK_COUNT];
    private final int[] volumes = {127, 127, 127, 127, 127};
    private final boolean[] muted = new boolean[TRACK_COUNT];
    private int soloTrack = -1;
    private int tempo = 120;

    public MidiMusicEngine() throws MidiUnavailableException {
        sequencer = MidiSystem.getSequencer(false);
        synthesizer = MidiSystem.getSynthesizer();
        synthesizer.open();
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
        selectedPatterns[index] = Math.floorMod(patternIndex, 3);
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
        sequencer.setSequence(sequence);
        sequencer.setTempoInBPM(tempo);
        sequencer.setLoopStartPoint(0);
        sequencer.setLoopEndPoint(-1);
        sequencer.setLoopCount(Sequencer.LOOP_CONTINUOUSLY);
    }

    private static void addDrums(Track track, int pattern) throws InvalidMidiDataException {
        int[][][] grooves = {
            {{0,36},{4,42},{6,38},{8,36},{12,42},{14,38}},
            {{0,36},{2,42},{4,42},{6,38},{8,36},{10,42},{12,42},{14,38}},
            {{0,36},{3,42},{4,38},{7,42},{8,36},{11,42},{12,38},{15,42}}
        };
        for (int bar = 0; bar < BARS; bar++)
            for (int[] hit : grooves[pattern])
                addNote(track, 9, hit[1], hit[1] == 42 ? 62 : 96,
                        bar * TICKS_PER_BAR + hit[0] * TICKS_PER_STEP, 3);
    }

    private static void addBass(Track track, int pattern) throws InvalidMidiDataException {
        int[][][] phrases = {
            {{0,36},{4,43},{8,41},{12,43}},
            {{0,36},{3,38},{6,43},{8,41},{11,43},{14,45}},
            {{0,36},{8,36}}
        };
        addProgram(track, 0, 33);
        for (int bar = 0; bar < BARS; bar++)
            for (int[] note : phrases[pattern])
                addNote(track, 0, note[1], 88, bar * TICKS_PER_BAR + note[0] * TICKS_PER_STEP, 5);
    }

    private static void addPiano(Track track, int pattern) throws InvalidMidiDataException {
        int[][] chords = {{48,52,55,59},{48,51,55,58},{48,55,59,64}};
        addProgram(track, 1, 0);
        for (int bar = 0; bar < BARS; bar++) {
            int[] beats = pattern == 2 ? new int[]{0} : new int[]{0,8};
            for (int beat : beats)
                for (int note : chords[pattern])
                    addNote(track, 1, note, 54, bar * TICKS_PER_BAR + beat * TICKS_PER_STEP, 10);
        }
    }

    private static void addSaxophone(Track track, int pattern) throws InvalidMidiDataException {
        int[][][] phrases = {
            {{2,67},{5,69},{8,72},{11,74},{14,72}},
            {{0,72},{4,74},{7,76},{10,74},{13,69}},
            {{3,67},{7,72},{11,74},{15,76}}
        };
        addProgram(track, 2, 65);
        for (int bar = 0; bar < BARS; bar++)
            for (int[] note : phrases[pattern])
                addNote(track, 2, note[1], 72, bar * TICKS_PER_BAR + note[0] * TICKS_PER_STEP, 4);
    }

    private static void addElectricGuitar(Track track, int pattern) throws InvalidMidiDataException {
        int[][][] riffs = {
            {{0,60},{3,63},{6,67},{8,70},{11,67},{14,63}},
            {{0,60},{2,67},{4,70},{7,72},{8,70},{10,67},{12,63},{15,67}},
            {{0,60},{8,63},{12,67},{14,70}}
        };
        // General MIDI program 29 (zero-based): overdriven electric guitar.
        addProgram(track, 3, 29);
        for (int bar = 0; bar < BARS; bar++) {
            for (int[] note : riffs[pattern]) {
                addNote(track, 3, note[1], 82,
                        bar * TICKS_PER_BAR + note[0] * TICKS_PER_STEP, 3);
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
