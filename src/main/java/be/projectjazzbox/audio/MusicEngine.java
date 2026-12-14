package be.projectjazzbox.audio;

/**
 * Keeps the JavaFX interface independent from the eventual audio implementation.
 * Connect the chosen BoxLang/BxAudio workflow behind this interface after its API
 * and Java interoperability have been verified.
 */
public interface MusicEngine {

    void setTempo(int beatsPerMinute);

    void play();

    void stop();
}
