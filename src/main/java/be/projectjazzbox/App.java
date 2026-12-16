package be.projectjazzbox;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class App extends Application {

    @Override
    public void start(Stage stage) {
        Label title = new Label("JAZZBOX");
        title.setStyle("-fx-font-size: 30px; -fx-font-weight: bold; -fx-text-fill: #f4c76b;");

        Label subtitle = new Label("Build your own jazz-funk session");
        subtitle.setStyle("-fx-text-fill: #b8b8c2; -fx-font-size: 13px;");

        Label tempoLabel = new Label("TEMPO");
        tempoLabel.setStyle("-fx-text-fill: #f4c76b; -fx-font-weight: bold;");

        Slider tempoSlider = new Slider(60, 200, 120);
        tempoSlider.setShowTickLabels(true);
        tempoSlider.setMajorTickUnit(20);
        tempoSlider.setBlockIncrement(1);

        Label bpmValue = new Label("120 BPM");
        bpmValue.setStyle("-fx-text-fill: white;");
        tempoSlider.valueProperty().addListener((obs, oldValue, newValue) ->
                bpmValue.setText(String.format("%d BPM", newValue.intValue())));

        HBox tempoControls = new HBox(12, tempoLabel, tempoSlider, bpmValue);
        tempoControls.setAlignment(Pos.CENTER_LEFT);

        VBox tracks = new VBox(12,
                new TrackView("DRUMS", "Swing groove", "Shuffle groove", "Funk groove"),
                new TrackView("UPRIGHT BASS", "Walking bass", "Syncopated bass", "Pedal bass"),
                new TrackView("PIANO", "Chord voicings", "Minor 7th chords", "Sparse comping"),
                new TrackView("SAXOPHONE", "Melodic phrase", "Short motif", "Call and response")
        );

        Button playButton = new Button("▶  PLAY SESSION");
        playButton.setStyle("-fx-background-color: #d69b42; -fx-text-fill: #17171d; "
                + "-fx-font-weight: bold; -fx-padding: 12 22 12 22;");
        playButton.setOnAction(event ->
                System.out.println("Playback engine will be connected here."));

        Label status = new Label("Choose a phrase for each track to start building your arrangement.");
        status.setStyle("-fx-text-fill: #92929e;");

        VBox root = new VBox(22, title, subtitle, tempoControls, tracks, playButton, status);
        root.setPadding(new Insets(30));
        root.setAlignment(Pos.TOP_LEFT);
        root.setStyle("-fx-background-color: #191920;");

        Scene scene = new Scene(root, 760, 620);
        stage.setTitle("JazzBox");
        stage.setMinWidth(620);
        stage.setMinHeight(500);
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
