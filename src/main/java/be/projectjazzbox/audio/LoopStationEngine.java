package be.projectjazzbox.audio;

import javax.sound.midi.*;
import java.io.*;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;

/**
 * Small loop-station engine: live MIDI pad input is captured into four-bar
 * clips, then all recorded clips play in sync.
 */
public final class LoopStationEngine implements AutoCloseable {
    private static final int PPQ = 24;
    private static final int STEPS_PER_BAR = 16;
    private static final int TICKS_PER_STEP = 6;
    private static final int LOOP_TICKS = STEPS_PER_BAR * TICKS_PER_STEP * 4;
    private static final Map<String, Integer> CHANNELS = Map.of(
            "Drums", 9, "Bass", 0, "Piano", 1, "Electric Guitar", 2, "Saxophone", 3);
    private static final Map<String, Integer> PROGRAMS = Map.of(
            "Bass", 33, "Piano", 0, "Electric Guitar", 29, "Saxophone", 65);

    private final Sequencer sequencer;
    private final Synthesizer synthesizer;
    private final ScheduledExecutorService noteOffScheduler =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread thread = new Thread(r, "JazzBox-note-off");
                thread.setDaemon(true);
                return thread;
            });
    private final Map<String, List<RecordedNote>> clips = new LinkedHashMap<>();
    private final Set<String> muted = new HashSet<>();
    private int tempo = 110;
    private String recordingInstrument;

    private record RecordedNote(long tick, int note, int velocity) {}

    public LoopStationEngine() throws MidiUnavailableException {
        sequencer = MidiSystem.getSequencer(false);
        synthesizer = MidiSystem.getSynthesizer();
        synthesizer.open();
        sequencer.getTransmitter().setReceiver(synthesizer.getReceiver());
        sequencer.open();
        for (String instrument : CHANNELS.keySet()) {
            clips.put(instrument, new ArrayList<>());
            Integer program = PROGRAMS.get(instrument);
            if (program != null) {
                MidiChannel channel = channel(instrument);
                if (channel != null) channel.programChange(program);
            }
        }
        rebuildOrThrow();
    }

    public synchronized void setTempo(int bpm) {
        tempo = Math.max(70, Math.min(160, bpm));
        sequencer.setTempoInBPM(tempo);
    }

    public synchronized int getTempo() { return tempo; }

    public void playPad(String instrument, int[] notes) {
        int channelNumber = channelNumber(instrument);
        MidiChannel channel = channel(instrument);
        if (channel == null || muted.contains(instrument)) return;

        long tick = -1;
        synchronized (this) {
            if (instrument.equals(recordingInstrument)) {
                long elapsedNanos = System.nanoTime() - recordingStartedNanos;
                long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(elapsedNanos);
                tick = Math.floorMod(Math.round(elapsedMillis * tempo * PPQ / 60000.0), LOOP_TICKS);
                List<RecordedNote> clip = clips.get(instrument);
                for (int note : notes) clip.add(new RecordedNote(tick, note, 100));
            }
        }

        for (int note : notes) {
            channel.noteOn(note, 100);
            int capturedNote = note;
            noteOffScheduler.schedule(() -> channel.noteOff(capturedNote), 220, TimeUnit.MILLISECONDS);
        }
    }

    private long recordingStartedNanos;

    public synchronized void startRecording(String instrument) {
        if (!CHANNELS.containsKey(instrument)) throw new IllegalArgumentException("Unknown instrument: " + instrument);
        clips.get(instrument).clear();
        recordingInstrument = instrument;
        recordingStartedNanos = System.nanoTime();
        stopPlayback();
    }

    public synchronized void stopRecording() {
        recordingInstrument = null;
        rebuildOrThrow();
    }

    public synchronized boolean isRecording() { return recordingInstrument != null; }
    public synchronized String getRecordingInstrument() { return recordingInstrument; }

    public synchronized void play() {
        if (recordingInstrument != null) stopRecording();
        try {
            rebuild();
            sequencer.setTempoInBPM(tempo);
            sequencer.setLoopStartPoint(0);
            sequencer.setLoopEndPoint(LOOP_TICKS);
            sequencer.setLoopCount(Sequencer.LOOP_CONTINUOUSLY);
            sequencer.setTickPosition(0);
            sequencer.start();
        } catch (InvalidMidiDataException e) {
            throw new IllegalStateException("Could not play the recorded loops.", e);
        }
    }

    public synchronized void stop() { stopPlayback(); }

    private void stopPlayback() {
        if (sequencer.isRunning()) sequencer.stop();
        sequencer.setTickPosition(0);
    }

    public synchronized void setMuted(String instrument, boolean isMuted) {
        if (isMuted) muted.add(instrument); else muted.remove(instrument);
        MidiChannel channel = channel(instrument);
        if (channel != null) channel.controlChange(7, isMuted ? 0 : 100);
        try { rebuild(); } catch (InvalidMidiDataException e) {
            throw new IllegalStateException("Could not update the mix.", e);
        }
    }

    public synchronized void clearTrack(String instrument) {
        clips.get(instrument).clear();
        if (instrument.equals(recordingInstrument)) recordingInstrument = null;
        try { rebuild(); } catch (InvalidMidiDataException e) {
            throw new IllegalStateException("Could not clear the track.", e);
        }
    }

    public synchronized Set<String> getRecordedInstruments() {
        Set<String> result = new LinkedHashSet<>();
        clips.forEach((name, notes) -> { if (!notes.isEmpty()) result.add(name); });
        return result;
    }

    public synchronized void save(Path path) throws IOException {
        try (BufferedWriter writer = java.nio.file.Files.newBufferedWriter(path)) {
            writer.write("JAZZBOX_LOOP_1");
            writer.newLine();
            writer.write("TEMPO " + tempo);
            writer.newLine();
            for (var entry : clips.entrySet()) {
                for (RecordedNote note : entry.getValue()) {
                    writer.write(entry.getKey() + "|" + note.tick() + "|" + note.note() + "|" + note.velocity());
                    writer.newLine();
                }
            }
        }
    }

    public synchronized void load(Path path) throws IOException {
        Map<String, List<RecordedNote>> loaded = new LinkedHashMap<>();
        CHANNELS.keySet().forEach(name -> loaded.put(name, new ArrayList<>()));
        List<String> lines = java.nio.file.Files.readAllLines(path);
        if (lines.isEmpty() || !lines.get(0).equals("JAZZBOX_LOOP_1")) {
            throw new IOException("That file is not a JazzBox loop session.");
        }
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.startsWith("TEMPO ")) {
                tempo = Integer.parseInt(line.substring(6));
            } else if (!line.isBlank()) {
                String[] parts = line.split("\\|");
                if (parts.length != 4 || !loaded.containsKey(parts[0])) continue;
                loaded.get(parts[0]).add(new RecordedNote(
                        Long.parseLong(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3])));
            }
        }
        clips.clear();
        clips.putAll(loaded);
        recordingInstrument = null;
        stopPlayback();
        rebuildOrThrow();
        sequencer.setTempoInBPM(tempo);
    }

    private void rebuildOrThrow() {
        try {
            rebuild();
        } catch (InvalidMidiDataException e) {
            throw new IllegalStateException("Could not rebuild the recorded loops.", e);
        }
    }

    private void rebuild() throws InvalidMidiDataException {
        Sequence sequence = new Sequence(Sequence.PPQ, PPQ);
        for (String instrument : CHANNELS.keySet()) {
            if (muted.contains(instrument)) continue;
            List<RecordedNote> notes = clips.get(instrument);
            if (notes.isEmpty()) continue;
            Track track = sequence.createTrack();
            int channel = channelNumber(instrument);
            Integer program = PROGRAMS.get(instrument);
            if (program != null) addMessage(track, ShortMessage.PROGRAM_CHANGE, channel, program, 0, 0);
            for (RecordedNote note : notes) {
                addMessage(track, ShortMessage.NOTE_ON, channel, note.note(), note.velocity(), note.tick());
                addMessage(track, ShortMessage.NOTE_OFF, channel, note.note(), 0, note.tick() + 5);
            }
        }
        // Keep a full four-bar loop even if the last pad was played early.
        Track timing = sequence.createTrack();
        addMessage(timing, ShortMessage.CONTROL_CHANGE, 0, 123, 0, LOOP_TICKS);
        sequencer.setSequence(sequence);
        sequencer.setTempoInBPM(tempo);
        sequencer.setLoopStartPoint(0);
        sequencer.setLoopEndPoint(LOOP_TICKS);
        sequencer.setLoopCount(Sequencer.LOOP_CONTINUOUSLY);
    }

    private static void addMessage(Track track, int command, int channel, int data1, int data2, long tick)
            throws InvalidMidiDataException {
        ShortMessage message = new ShortMessage();
        message.setMessage(command, channel, data1, data2);
        track.add(new MidiEvent(message, tick));
    }

    private MidiChannel channel(String instrument) {
        MidiChannel[] channels = synthesizer.getChannels();
        int index = channelNumber(instrument);
        return index < channels.length ? channels[index] : null;
    }

    private static int channelNumber(String instrument) {
        Integer channel = CHANNELS.get(instrument);
        if (channel == null) throw new IllegalArgumentException("Unknown instrument: " + instrument);
        return channel;
    }

    @Override
    public synchronized void close() {
        stopPlayback();
        noteOffScheduler.shutdownNow();
        if (sequencer.isOpen()) sequencer.close();
        if (synthesizer.isOpen()) synthesizer.close();
    }
}
