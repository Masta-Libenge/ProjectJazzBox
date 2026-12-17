package be.projectjazzbox;

import be.projectjazzbox.audio.MidiMusicEngine;
import be.projectjazzbox.audio.MusicEngine;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import javax.sound.midi.MidiUnavailableException;

public class App extends Application {

    private MusicEngine musicEngine;

    @Override
    public void start(Stage stage) {
        try {
            musicEngine = new MidiMusicEngine();
        } catch (MidiUnavailableException exception) {
            showAudioError(stage, exception);
            return;
        }

        Label title = new Label("JAZZBOX");
        title.setStyle("-fx-font-size: 34px; -fx-font-weight: bold; -fx-text-fill: #f4c76b;");

        Label subtitle = new Label("BUILD YOUR OWN JAZZ-FUNK SESSION");
        subtitle.setStyle("-fx-text-fill: #a9a9b5; -fx-font-size: 11px; -fx-letter-spacing: 2px;");

        Label tempoLabel = new Label("TEMPO");
        tempoLabel.setStyle("-fx-text-fill: #f4c76b; -fx-font-weight: bold;");

        Slider tempoSlider = new Slider(60, 200, 120);
        tempoSlider.setShowTickLabels(true);
        tempoSlider.setMajorTickUnit(20);
        tempoSlider.setMinorTickCount(3);
        tempoSlider.setBlockIncrement(1);
        tempoSlider.setMaxWidth(Double.MAX_VALUE);

        Label bpmValue = new Label("120 BPM");
        bpmValue.setMinWidth(72);
        bpmValue.setStyle("-fx-text-fill: white; -fx-font-weight: bold;");
        tempoSlider.valueProperty().addListener((obs, oldValue, newValue) -> {
            int bpm = newValue.intValue();
            bpmValue.setText(bpm + " BPM");
            musicEngine.setTempo(bpm);
        });

        HBox tempoControls = new HBox(14, tempoLabel, tempoSlider, bpmValue);
        tempoControls.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(tempoSlider, Priority.ALWAYS);

        Label sectionTitle = new Label("YOUR BAND");
        sectionTitle.setStyle("-fx-text-fill: #f4c76b; -fx-font-size: 12px; -fx-font-weight: bold;");

        VBox tracks = new VBox(10,
                new TrackView("DRUMS", "drums",
                        new String[]{"Swing groove", "Shuffle groove", "Funk groove"}, musicEngine),
                new TrackView("UPRIGHT BASS", "bass",
                        new String[]{"Walking bass", "Syncopated bass", "Pedal bass"}, musicEngine),
                new TrackView("PIANO", "piano",
                        new String[]{"Jazz 7th chords", "Minor colour", "Sparse comping"}, musicEngine),
                new TrackView("SAXOPHONE", "saxophone",
                        new String[]{"Blue-note phrase", "Rising motif", "Call and response"}, musicEngine)
        );

        Button playButton = new Button("▶   PLAY SESSION");
        playButton.setStyle("-fx-background-color: #d69b42; -fx-text-fill: #17171d; "
                + "-fx-font-weight: bold; -fx-padding: 13 24 13 24; -fx-background-radius: 6;");
        playButton.setOnAction(event -> musicEngine.play());

        Button stopButton = new Button("■   STOP");
        stopButton.setStyle("-fx-background-color: #3a3a47; -fx-text-fill: white; "
                + "-fx-font-weight: bold; -fx-padding: 13 22 13 22; -fx-background-radius: 6;");
        stopButton.setOnAction(event -> musicEngine.stop());

        HBox transport = new HBox(10, playButton, stopButton);
        transport.setAlignment(Pos.CENTER_LEFT);

        Label status = new Label("Choose a phrase on each track, then press play.");
        status.setStyle("-fx-text-fill: #92929e; -fx-font-size: 11px;");

        Region spacer = new Region();
        VBox root = new VBox(18, title, subtitle, tempoControls, sectionTitle, tracks, transport, status, spacer);
        root.setPadding(new Insets(30));
        root.setStyle("-fx-background-color: #191920;");
        root.setFillWidth(true);

        Scene scene = new Scene(root, 780, 650);
        stage.setTitle("JazzBox — Interactive Music Arrangement Tool");
        stage.setMinWidth(650);
        stage.setMinHeight(560);
        stage.setScene(scene);
        stage.setOnCloseRequest(event -> musicEngine.close());
        stage.show();
    }

    private void showAudioError(Stage stage, MidiUnavailableException exception) {
        Label message = new Label("JazzBox couldn't initialise your computer's MIDI audio device.\n"
                + "Check that audio is available, then launch the app again.\n\n"
                + exception.getMessage());
        message.setWrapText(true);
        VBox root = new VBox(12, new Label("AUDIO UNAVAILABLE"), message);
        root.setPadding(new Insets(24));
        root.setStyle("-fx-background-color: #191920; -fx-text-fill: white;");
        message.setStyle("-fx-text-fill: white;");
        stage.setTitle("JazzBox — Audio error");
        stage.setScene(new Scene(root, 440, 190));
        stage.show();
    }

    @Override
    public void stop() {
        if (musicEngine != null) {
            musicEngine.close();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
