package be.projectjazzbox.audio;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Receiver;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.Sequence;
import javax.sound.midi.Sequencer;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.Synthesizer;
import javax.sound.midi.Track;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Drum-only engine. Every sound is sent through General MIDI percussion
 * channel 10, so no pitched instrument patches (such as piano) can be selected.
 */
public final class MidiMusicEngine implements MusicEngine {
    private static final int PPQ = 24, TICKS_PER_STEP = 6, TICKS_PER_BAR = 96;
    private static final int BARS = 4, DRUM_CHANNEL = 9;
    private static final String[] NAMES = {
            "drums", "congas", "bongos", "timbales", "cowbell & agogo",
            "shaker & tambourine", "taiko", "toms", "claves & woodblock"
    };

    private final Sequencer sequencer;
    private final Synthesizer synthesizer;
    private final Receiver previewReceiver;
    private final ScheduledExecutorService previewScheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "DrumBox-preview");
        thread.setDaemon(true);
        return thread;
    });
    private final int[] selectedPatterns = new int[NAMES.length];
    private final List<int[][]> customDrumPatterns = new ArrayList<>();
    private final int[] volumes = {100,100,100,100,100,100,100,100,100};
    private final boolean[] muted = new boolean[NAMES.length];
    private int soloTrack = -1;
    private int tempo = 120;

    public MidiMusicEngine() throws MidiUnavailableException {
        sequencer = MidiSystem.getSequencer(false);
        synthesizer = MidiSystem.getSynthesizer();
        synthesizer.open();
        sequencer.getTransmitter().setReceiver(synthesizer.getReceiver());
        previewReceiver = synthesizer.getReceiver();
        sequencer.open();
        // Only the main drum kit is active when the app launches.
        for (int i = 1; i < muted.length; i++) muted[i] = true;
        try {
            rebuildSequence();
        } catch (InvalidMidiDataException exception) {
            close();
            throw new IllegalStateException("Could not create the starter drum arrangement.", exception);
        }
    }

    @Override public synchronized void setTempo(int bpm) {
        tempo = Math.max(60, Math.min(220, bpm));
        sequencer.setTempoInBPM(tempo);
    }

    @Override public synchronized void setPattern(String instrument, int patternIndex) {
        int index = trackIndex(instrument);
        selectedPatterns[index] = Math.floorMod(patternIndex, patternCount(index));
        rebuildOrThrow();
    }

    @Override public synchronized int addCustomPattern(String instrument, int[][] hits) {
        int index = trackIndex(instrument);
        if (index != 0) throw new IllegalArgumentException("Custom step patterns are currently supported for the main drum kit.");
        if (hits == null) throw new IllegalArgumentException("Pattern hits cannot be null.");
        int[][] copy = new int[hits.length][];
        for (int i = 0; i < hits.length; i++) {
            if (hits[i] == null || hits[i].length != 4) throw new IllegalArgumentException("Each hit must contain step, note, velocity and duration.");
            copy[i] = hits[i].clone();
            if (copy[i][0] < 0 || copy[i][0] > 63 || copy[i][1] < 35 || copy[i][1] > 81 || copy[i][2] < 1 || copy[i][2] > 127 || copy[i][3] < 1 || copy[i][3] > 4)
                throw new IllegalArgumentException("A custom drum hit is outside the supported range.");
        }
        customDrumPatterns.add(copy);
        return 10 + customDrumPatterns.size() - 1;
    }

    @Override public synchronized void removeCustomPattern(int customPatternIndex) {
        if (customPatternIndex < 0 || customPatternIndex >= customDrumPatterns.size())
            throw new IllegalArgumentException("Unknown custom pattern.");
        int engineIndex = basePatternCount(0) + customPatternIndex;
        customDrumPatterns.remove(customPatternIndex);
        if (selectedPatterns[0] == engineIndex) selectedPatterns[0] = 0;
        else if (selectedPatterns[0] > engineIndex) selectedPatterns[0]--;
        rebuildOrThrow();
    }

    @Override public synchronized void previewDrum(int midiNote, int velocity) {
        if (midiNote < 35 || midiNote > 81) return;
        try {
            ShortMessage message = new ShortMessage();
            message.setMessage(ShortMessage.NOTE_ON, DRUM_CHANNEL, midiNote,
                    Math.max(1, Math.min(127, velocity)));
            previewReceiver.send(message, -1);
            previewScheduler.schedule(() -> {
                try {
                    ShortMessage off = new ShortMessage();
                    off.setMessage(ShortMessage.NOTE_OFF, DRUM_CHANNEL, midiNote, 0);
                    previewReceiver.send(off, -1);
                } catch (InvalidMidiDataException ignored) { }
            }, 140, TimeUnit.MILLISECONDS);
        } catch (InvalidMidiDataException exception) {
            throw new IllegalStateException("Could not preview drum sound.", exception);
        }
    }

    @Override public synchronized void setMuted(String instrument, boolean value) {
        muted[trackIndex(instrument)] = value;
        rebuildOrThrow();
    }

    @Override public synchronized void setSolo(String instrument, boolean solo) {
        int index = trackIndex(instrument);
        soloTrack = solo ? index : (soloTrack == index ? -1 : soloTrack);
        rebuildOrThrow();
    }

    @Override public synchronized void setVolume(String instrument, int volume) {
        volumes[trackIndex(instrument)] = Math.max(0, Math.min(100, volume));
        rebuildOrThrow();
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

    @Override public synchronized void pause() {
        sequencer.stop();
    }

    @Override public synchronized void stop() {
        sequencer.stop();
        sequencer.setTickPosition(0);
    }

    @Override public synchronized void close() {
        previewScheduler.shutdownNow();
        if (sequencer.isOpen()) { sequencer.stop(); sequencer.close(); }
        if (synthesizer.isOpen()) synthesizer.close();
    }

    private static int trackIndex(String name) {
        for (int i = 0; i < NAMES.length; i++)
            if (NAMES[i].equals(name.toLowerCase())) return i;
        throw new IllegalArgumentException("Unknown percussion part: " + name);
    }

    private void rebuildOrThrow() {
        try {
            boolean wasRunning = sequencer.isRunning();
            rebuildSequence();
            if (wasRunning) sequencer.start();
        } catch (InvalidMidiDataException exception) {
            throw new IllegalStateException("Could not update the drum arrangement.", exception);
        }
    }

    private void rebuildSequence() throws InvalidMidiDataException {
        Sequence sequence = new Sequence(Sequence.PPQ, PPQ);
        for (int part = 0; part < NAMES.length; part++) {
            if (muted[part] || (soloTrack != -1 && soloTrack != part)) continue;
            Track track = sequence.createTrack();
            boolean custom = selectedPatterns[part] >= basePatternCount(part);
            int[][] pattern = custom
                    ? customDrumPatterns.get(selectedPatterns[part] - basePatternCount(part))
                    : patternsFor(part, selectedPatterns[part]);
            int volume = volumes[part];
            if (custom) {
                // User-recorded takes span the complete four-bar loop.
                for (int[] hit : pattern) {
                    int velocity = Math.max(1, hit[2] * volume / 100);
                    addHit(track, hit[1], velocity, hit[0] * TICKS_PER_STEP, hit[3]);
                }
            } else {
                for (int bar = 0; bar < BARS; bar++) {
                    for (int[] hit : pattern) {
                        int velocity = Math.max(1, hit[2] * volume / 100);
                        addHit(track, hit[1], velocity,
                                bar * TICKS_PER_BAR + hit[0] * TICKS_PER_STEP, hit[3]);
                    }
                    // A little kit fill at the end of the last bar.
                    if (part == 0 && bar == 3) {
                        addHit(track, selectedPatterns[part] == 2 ? 45 : 50, 82,
                                bar * TICKS_PER_BAR + 14 * TICKS_PER_STEP, 3);
                        addHit(track, 49, 88, bar * TICKS_PER_BAR + 15 * TICKS_PER_STEP, 2);
                    }
                }
            }
        }
        // Keep a valid empty sequence if every layer is muted.
        if (sequence.getTracks().length == 0) sequence.createTrack();
        sequencer.setSequence(sequence);
        sequencer.setTempoInBPM(tempo);
        sequencer.setLoopStartPoint(0);
        sequencer.setLoopEndPoint(-1);
        sequencer.setLoopCount(Sequencer.LOOP_CONTINUOUSLY);
    }

    private int patternCount(int part) { return basePatternCount(part) + (part == 0 ? customDrumPatterns.size() : 0); }

    private static int basePatternCount(int part) { return part == 0 ? 10 : 4; }

    // Each entry is [sixteenth-note step, GM percussion note, velocity, duration in steps].
    private static int[][] patternsFor(int part, int pattern) {
        int[][][] kit = {
            {{0,36,112,2},{2,42,52,2},{4,42,62,2},{6,38,100,2},{8,36,94,2},{10,42,55,2},{12,42,68,2},{14,38,105,2}},
            {{0,36,110,2},{2,42,54,2},{3,38,92,2},{6,46,68,2},{7,36,84,2},{8,42,58,2},{11,38,106,2},{14,42,66,2}},
            {{0,36,115,2},{2,42,56,2},{4,42,64,2},{6,42,58,2},{8,38,112,2},{10,42,60,2},{12,36,96,2},{14,42,70,2}},
            {{0,36,116,2},{2,51,58,2},{4,38,102,2},{5,42,52,2},{7,36,88,2},{8,46,66,2},{10,38,110,2},{12,36,96,2},{15,42,76,1}},
            // Breakcore: fast kick/snare cuts, dense hats and displaced accents.
            {{0,36,118,1},{1,42,52,1},{2,38,112,1},{3,42,48,1},{4,36,105,1},{5,42,56,1},{6,38,118,1},{7,46,62,1},{8,36,116,1},{9,42,50,1},{10,38,110,1},{11,42,58,1},{12,36,120,1},{13,42,54,1},{14,38,116,1},{15,46,72,1}},
            {{0,36,120,1},{1,36,78,1},{2,42,48,1},{3,38,118,1},{4,42,52,1},{5,36,104,1},{6,38,112,1},{7,42,56,1},{8,36,120,1},{9,38,86,1},{10,42,48,1},{11,36,108,1},{12,38,120,1},{13,42,56,1},{14,36,112,1},{15,38,122,1}},
            {{0,36,118,1},{2,42,50,1},{3,42,58,1},{4,38,116,1},{5,42,48,1},{6,36,112,1},{7,38,82,1},{8,36,120,1},{9,42,52,1},{10,38,118,1},{11,42,60,1},{12,36,110,1},{13,38,90,1},{14,42,54,1},{15,49,120,1}},
            // Chaotic jazz: broken accents, tom conversations and explosive fills.
            {{0,36,112,2},{2,42,48,1},{3,50,78,1},{5,38,108,2},{6,42,52,1},{7,47,82,1},{8,36,102,2},{10,51,74,1},{11,38,112,1},{13,45,86,1},{14,42,56,1},{15,49,116,1}},
            {{0,36,116,2},{1,42,44,1},{3,38,106,1},{4,50,82,1},{6,42,50,1},{7,38,90,1},{8,36,108,1},{9,47,84,1},{10,42,52,1},{12,38,116,1},{13,45,92,1},{15,51,100,1}},
            {{0,36,114,1},{2,38,108,1},{3,42,50,1},{5,49,112,1},{6,36,96,1},{7,50,84,1},{8,38,118,1},{10,42,54,1},{11,47,88,1},{12,36,110,1},{14,38,120,1},{15,45,94,1}}
        };
        int[][][] congas = {
            {{0,63,105,3},{3,64,72,2},{6,62,88,2},{8,63,98,3},{11,64,78,2},{14,62,90,2}},
            {{0,63,108,3},{2,62,78,2},{4,64,86,2},{7,62,76,2},{8,63,100,3},{12,64,86,2},{15,62,72,1}},
            {{0,63,112,4},{6,64,78,2},{8,62,96,3},{12,64,84,2}},
            {{0,63,108,2},{2,64,82,2},{3,62,74,2},{5,64,86,2},{7,62,78,2},{8,63,104,2},{10,64,88,2},{12,62,96,2},{14,64,86,2}}
        };
        int[][][] bongos = {
            {{0,60,92,2},{2,61,68,2},{4,60,82,2},{6,61,72,2},{8,60,90,2},{10,61,70,2},{12,60,84,2},{14,61,76,2}},
            {{0,60,100,2},{3,61,74,2},{5,60,78,2},{7,61,70,2},{8,60,94,2},{11,61,80,2},{14,60,86,2}},
            {{0,60,108,3},{6,61,74,2},{8,60,96,2},{12,61,82,2}},
            {{0,60,100,2},{2,61,80,2},{4,60,84,2},{6,61,76,2},{8,60,96,2},{10,61,84,2},{12,60,90,2},{15,61,70,1}}
        };
        int[][][] timbales = {
            {{0,65,104,3},{4,66,78,2},{6,65,92,2},{8,65,100,3},{12,66,82,2},{14,65,96,2}},
            {{0,65,108,3},{3,66,82,2},{5,65,88,2},{7,66,78,2},{8,65,102,3},{11,66,94,2},{14,65,90,2}},
            {{0,65,112,4},{4,66,78,2},{8,65,102,3},{12,66,86,2}},
            {{0,65,108,2},{2,66,84,2},{4,65,92,2},{6,66,80,2},{8,65,104,2},{10,66,92,2},{12,65,96,2},{15,66,78,1}}
        };
        int[][][] bells = {
            {{0,56,92,2},{4,56,78,2},{8,67,96,2},{12,56,82,2}},
            {{0,56,92,2},{3,67,72,2},{6,56,82,2},{9,67,76,2},{12,56,90,2},{15,67,72,1}},
            {{0,56,100,2},{8,67,88,2}},
            {{0,56,92,2},{2,67,72,2},{4,56,84,2},{6,67,76,2},{8,56,96,2},{10,67,82,2},{12,56,90,2},{14,67,78,2}}
        };
        int[][][] shaker = {
            {{0,70,54,1},{2,70,48,1},{4,70,58,1},{6,70,48,1},{8,70,56,1},{10,70,48,1},{12,54,60,1},{14,70,50,1}},
            {{0,70,55,1},{1,70,42,1},{3,70,48,1},{4,70,58,1},{6,70,44,1},{7,70,50,1},{8,70,56,1},{10,70,46,1},{12,70,60,1},{14,54,48,1}},
            {{0,70,60,1},{4,70,46,1},{8,70,58,1},{12,54,48,1}},
            {{0,70,54,1},{1,70,44,1},{2,70,52,1},{3,70,44,1},{4,70,60,1},{5,70,46,1},{6,70,54,1},{7,70,46,1},{8,70,58,1},{9,70,46,1},{10,70,54,1},{11,70,46,1},{12,70,62,1},{13,70,48,1},{14,70,56,1},{15,70,48,1}}
        };
        int[][][] taiko = {
            {{0,45,116,4},{4,43,74,2},{8,45,108,4},{12,43,82,2}},
            {{0,45,116,3},{3,43,82,2},{6,47,92,2},{8,45,108,3},{11,43,88,2},{14,47,96,2}},
            {{0,45,120,5},{8,47,104,4}},
            {{0,45,116,2},{2,47,82,2},{4,43,92,2},{6,47,84,2},{8,45,112,2},{10,47,94,2},{12,43,100,2},{14,47,90,2}}
        };
        int[][][] toms = {
            {{0,45,100,3},{4,47,70,2},{8,50,92,3},{12,47,78,2}},
            {{0,50,100,2},{3,47,76,2},{6,45,84,2},{8,50,96,2},{11,47,82,2},{14,45,90,2}},
            {{0,45,108,4},{8,50,98,4}},
            {{0,50,104,2},{2,47,80,2},{4,45,88,2},{6,47,82,2},{8,50,100,2},{10,47,86,2},{12,45,94,2},{15,50,76,1}}
        };
        int[][][] claves = {
            {{0,75,92,2},{4,75,72,2},{6,75,82,2},{10,75,74,2},{12,75,88,2}},
            {{0,75,94,2},{3,75,72,2},{6,75,84,2},{8,75,90,2},{11,75,76,2},{14,75,86,2}},
            {{0,75,100,2},{8,75,88,2}},
            {{0,75,96,2},{2,75,72,2},{4,75,86,2},{7,75,76,2},{8,75,92,2},{10,75,78,2},{12,75,90,2},{15,75,72,1}}
        };
        return switch (part) {
            case 0 -> kit[pattern];
            case 1 -> congas[pattern];
            case 2 -> bongos[pattern];
            case 3 -> timbales[pattern];
            case 4 -> bells[pattern];
            case 5 -> shaker[pattern];
            case 6 -> taiko[pattern];
            case 7 -> toms[pattern];
            case 8 -> claves[pattern];
            default -> throw new IllegalArgumentException("Unknown percussion part: " + part);
        };
    }

    private static void addHit(Track track, int note, int velocity, long start, int duration)
            throws InvalidMidiDataException {
        ShortMessage on = new ShortMessage();
        on.setMessage(ShortMessage.NOTE_ON, DRUM_CHANNEL, note, velocity);
        track.add(new javax.sound.midi.MidiEvent(on, start));
        ShortMessage off = new ShortMessage();
        off.setMessage(ShortMessage.NOTE_OFF, DRUM_CHANNEL, note, 0);
        track.add(new javax.sound.midi.MidiEvent(off, start + duration * TICKS_PER_STEP - 1));
    }
}
