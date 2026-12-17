package be.projectjazzbox.audio;

/**
 * Controls the playback engine without coupling it to the JavaFX interface.
 */
public interface MusicEngine extends AutoCloseable {

    void setTempo(int beatsPerMinute);

    void setPattern(String instrument, int patternIndex);

    void setMuted(String instrument, boolean muted);

    void setSolo(String instrument, boolean solo);

    void setVolume(String instrument, int volume);

    void play();

    void stop();

    @Override
    void close();
}
