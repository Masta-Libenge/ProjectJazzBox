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

/** Generates a layered, four-bar percussion arrangement using General MIDI. */
public final class MidiMusicEngine implements MusicEngine {
    private static final int PPQ = 24;
    private static final int TICKS_PER_STEP = 6;
    private static final int TICKS_PER_BAR = 16 * TICKS_PER_STEP;
    private static final int BARS = 4;
    private static final int PATTERN_COUNT = 4;
    private static final String[] NAMES = {
            "drums", "congas", "bongos", "timbales", "cowbell & agogo",
            "shaker & tambourine", "taiko", "toms", "claves & woodblock"
    };
    // Main kit uses MIDI channel 10 (index 9). Other parts use separate
    // melodic-percussion patches/channels so each layer has independent mixing.
    private static final int[] CHANNELS = {9, 0, 1, 2, 3, 4, 5, 6, 7};
    private static final int[] PROGRAMS = {-1, 114, 115, 116, 113, 112, 116, 117, 115};

    private final Sequencer sequencer;
    private final Synthesizer synthesizer;
    private final int[] selectedPatterns = new int[NAMES.length];
    private final int[] volumes = {127,127,127,127,127,127,127,127,127};
    private final boolean[] muted = new boolean[NAMES.length];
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
            throw new IllegalStateException("Could not create the starter drum arrangement.", exception);
        }
    }

    @Override public synchronized void setTempo(int bpm) {
        tempo = Math.max(60, Math.min(200, bpm));
        sequencer.setTempoInBPM(tempo);
    }

    @Override public synchronized void setPattern(String instrument, int patternIndex) {
        int index = trackIndex(instrument);
        selectedPatterns[index] = Math.floorMod(patternIndex, PATTERN_COUNT);
        try {
            boolean running = sequencer.isRunning();
            rebuildSequence();
            applyAllTrackVolumes();
            if (running) sequencer.start();
        } catch (InvalidMidiDataException exception) {
            throw new IllegalStateException("Could not update the drum arrangement.", exception);
        }
    }

    @Override public synchronized void setMuted(String instrument, boolean value) {
        int index = trackIndex(instrument);
        muted[index] = value;
        applyTrackVolume(index);
    }

    @Override public synchronized void setSolo(String instrument, boolean solo) {
        int index = trackIndex(instrument);
        soloTrack = solo ? index : (soloTrack == index ? -1 : soloTrack);
        applyAllTrackVolumes();
    }

    @Override public synchronized void setVolume(String instrument, int volume) {
        int index = trackIndex(instrument);
        volumes[index] = Math.max(0, Math.min(100, volume)) * 127 / 100;
        applyTrackVolume(index);
    }

    @Override public synchronized void play() {
        if (!sequencer.isRunning()) {
            sequencer.setTempoInBPM(tempo);
            sequencer.setLoopStartPoint(0);
            sequencer.setLoopEndPoint(-1);
            sequencer.setLoopCount(Sequencer.LOOP_CONTINUOUSLY);
            sequencer.start();
        }
    }

    @Override public synchronized void stop() {
        sequencer.stop();
        sequencer.setTickPosition(0);
    }

    @Override public synchronized void close() {
        if (sequencer.isOpen()) { sequencer.stop(); sequencer.close(); }
        if (synthesizer.isOpen()) synthesizer.close();
    }

    private static int trackIndex(String name) {
        for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equals(name.toLowerCase())) return i;
        throw new IllegalArgumentException("Unknown percussion part: " + name);
    }

    private void applyAllTrackVolumes() {
        for (int i = 0; i < NAMES.length; i++) applyTrackVolume(i);
    }

    private void applyTrackVolume(int index) {
        int channel = CHANNELS[index];
        boolean excluded = soloTrack != -1 && soloTrack != index;
        int level = muted[index] || excluded ? 0 : volumes[index];
        MidiChannel[] channels = synthesizer.getChannels();
        if (channels[channel] != null) channels[channel].controlChange(7, level);
    }

    private void rebuildSequence() throws InvalidMidiDataException {
        Sequence sequence = new Sequence(Sequence.PPQ, PPQ);
        for (int i = 0; i < NAMES.length; i++) {
            Track track = sequence.createTrack();
            if (i == 0) addKit(track, selectedPatterns[i]);
            else addPercussionPart(track, i, selectedPatterns[i]);
        }
        sequencer.setSequence(sequence);
        sequencer.setTempoInBPM(tempo);
        sequencer.setLoopStartPoint(0);
        sequencer.setLoopEndPoint(-1);
        sequencer.setLoopCount(Sequencer.LOOP_CONTINUOUSLY);
    }

    private static void addKit(Track track, int pattern) throws InvalidMidiDataException {
        // GM drum notes: kick 36, snare 38/40, closed hat 42, open hat 46,
        // low/mid/high toms 45/47/50, crash 49, ride 51.
        int[][][] grooves = {
            {{0,36,112},{2,42,52},{4,42,62},{6,38,100},{8,36,94},{10,42,55},{12,42,68},{14,38,105}},
            {{0,36,110},{2,42,54},{3,38,92},{6,46,68},{7,36,84},{8,42,58},{11,38,106},{14,42,66}},
            {{0,36,115},{2,42,56},{4,42,64},{6,42,58},{8,38,112},{10,42,60},{12,36,96},{14,42,70}},
            {{0,36,116},{2,51,58},{4,38,102},{5,42,52},{7,36,88},{8,46,66},{10,38,110},{12,36,96},{15,42,76}}
        };
        for (int bar = 0; bar < BARS; bar++) {
            for (int[] hit : grooves[pattern]) addNote(track, 9, hit[1], hit[2],
                    bar * TICKS_PER_BAR + hit[0] * TICKS_PER_STEP, 2);
            if (bar == 3) {
                addNote(track, 9, pattern == 2 ? 45 : 50, 84,
                        bar * TICKS_PER_BAR + 14 * TICKS_PER_STEP, 3);
                addNote(track, 9, 49, 88, bar * TICKS_PER_BAR + 15 * TICKS_PER_STEP, 2);
            }
        }
    }

    private static void addPercussionPart(Track track, int part, int pattern) throws InvalidMidiDataException {
        int channel = CHANNELS[part];
        addProgram(track, channel, PROGRAMS[part]);
        // Four rhythmic cells per part. Values are step, MIDI pitch, velocity, duration.
        int[][][][] parts = {
            {}, // kit is handled separately
            { // Congas: GM steel-drum patch used as a tonal hand-percussion colour
                {{0,48,105,3},{3,55,72,2},{6,52,88,2},{8,48,98,3},{11,55,78,2},{14,52,90,2}},
                {{0,48,108,3},{2,52,78,2},{4,55,86,2},{7,52,76,2},{8,48,100,3},{12,55,86,2},{15,52,72,1}},
                {{0,48,112,4},{6,55,78,2},{8,52,96,3},{12,55,84,2}},
                {{0,48,108,2},{2,55,82,2},{3,52,74,2},{5,55,86,2},{7,52,78,2},{8,48,104,2},{10,55,88,2},{12,52,96,2},{14,55,86,2}}
            },
            { // Bongos: woodblock patch approximation
                {{0,76,92,2},{2,79,68,2},{4,76,82,2},{6,81,72,2},{8,76,90,2},{10,79,70,2},{12,76,84,2},{14,81,76,2}},
                {{0,76,100,2},{3,81,74,2},{5,79,78,2},{7,81,70,2},{8,76,94,2},{11,79,80,2},{14,81,86,2}},
                {{0,76,108,3},{6,79,74,2},{8,81,96,2},{12,76,82,2}},
                {{0,76,100,2},{2,79,80,2},{4,81,84,2},{6,79,76,2},{8,76,96,2},{10,81,84,2},{12,79,90,2},{15,81,70,1}}
            },
            { // Timbales: taiko patch approximation
                {{0,45,104,3},{4,50,78,2},{6,47,92,2},{8,45,100,3},{12,50,82,2},{14,47,96,2}},
                {{0,45,108,3},{3,47,82,2},{5,50,88,2},{7,47,78,2},{8,45,102,3},{11,50,94,2},{14,47,90,2}},
                {{0,45,112,4},{4,47,78,2},{8,50,102,3},{12,47,86,2}},
                {{0,45,108,2},{2,47,84,2},{4,50,92,2},{6,47,80,2},{8,45,104,2},{10,50,92,2},{12,47,96,2},{15,50,78,1}}
            },
            { // Cowbell and agogo: agogo patch
                {{0,67,92,2},{4,67,78,2},{8,69,96,2},{12,67,82,2}},
                {{0,67,92,2},{3,69,72,2},{6,67,82,2},{9,69,76,2},{12,67,90,2},{15,69,72,1}},
                {{0,67,100,2},{8,69,88,2}},
                {{0,67,92,2},{2,69,72,2},{4,67,84,2},{6,69,76,2},{8,67,96,2},{10,69,82,2},{12,67,90,2},{14,69,78,2}}
            },
            { // Shaker/tambourine: tinkle-bell patch approximation
                {{0,84,54,1},{2,84,48,1},{4,84,58,1},{6,84,48,1},{8,84,56,1},{10,84,48,1},{12,84,60,1},{14,84,50,1}},
                {{0,84,55,1},{1,84,42,1},{3,84,48,1},{4,84,58,1},{6,84,44,1},{7,84,50,1},{8,84,56,1},{10,84,46,1},{12,84,60,1},{14,84,48,1}},
                {{0,84,60,1},{4,84,46,1},{8,84,58,1},{12,84,48,1}},
                {{0,84,54,1},{1,84,44,1},{2,84,52,1},{3,84,44,1},{4,84,60,1},{5,84,46,1},{6,84,54,1},{7,84,46,1},{8,84,58,1},{9,84,46,1},{10,84,54,1},{11,84,46,1},{12,84,62,1},{13,84,48,1},{14,84,56,1},{15,84,48,1}}
            },
            { // Taiko: large, accented tom-like hits
                {{0,48,116,4},{4,45,74,2},{8,48,108,4},{12,45,82,2}},
                {{0,48,116,3},{3,45,82,2},{6,50,92,2},{8,48,108,3},{11,45,88,2},{14,50,96,2}},
                {{0,48,120,5},{8,50,104,4}},
                {{0,48,116,2},{2,50,82,2},{4,45,92,2},{6,50,84,2},{8,48,112,2},{10,50,94,2},{12,45,100,2},{14,50,90,2}}
            },
            { // Toms: melodic tom patch
                {{0,45,100,3},{4,47,70,2},{8,50,92,3},{12,47,78,2}},
                {{0,50,100,2},{3,47,76,2},{6,45,84,2},{8,50,96,2},{11,47,82,2},{14,45,90,2}},
                {{0,45,108,4},{8,50,98,4}},
                {{0,50,104,2},{2,47,80,2},{4,45,88,2},{6,47,82,2},{8,50,100,2},{10,47,86,2},{12,45,94,2},{15,50,76,1}}
            },
            { // Claves/woodblock: woodblock patch
                {{0,76,92,2},{4,76,72,2},{6,76,82,2},{10,76,74,2},{12,76,88,2}},
                {{0,76,94,2},{3,76,72,2},{6,76,84,2},{8,76,90,2},{11,76,76,2},{14,76,86,2}},
                {{0,76,100,2},{8,76,88,2}},
                {{0,76,96,2},{2,76,72,2},{4,76,86,2},{7,76,76,2},{8,76,92,2},{10,76,78,2},{12,76,90,2},{15,76,72,1}}
            }
        };
        for (int bar = 0; bar < BARS; bar++) {
            for (int[] hit : parts[part][pattern]) {
                addNote(track, channel, hit[1], hit[2],
                        bar * TICKS_PER_BAR + hit[0] * TICKS_PER_STEP,
                        hit[3] * TICKS_PER_STEP - 1);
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
