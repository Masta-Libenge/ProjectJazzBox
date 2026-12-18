package be.projectjazzbox.audio;

/**
 * Controls the playback engine without coupling it to the JavaFX interface.
 */
public interface MusicEngine extends AutoCloseable {

    void setTempo(int beatsPerMinute);

    void setPattern(String instrument, int patternIndex);

    /** Adds a user-created drum phrase and returns its selectable pattern index. */
    int addCustomPattern(String instrument, int[][] hits);

    void removeCustomPattern(int customPatternIndex);

    void previewDrum(int midiNote, int velocity);

    void setMuted(String instrument, boolean muted);

    void setSolo(String instrument, boolean solo);

    void setVolume(String instrument, int volume);

    void play();

    void pause();

    void stop();

    @Override
    void close();
}
