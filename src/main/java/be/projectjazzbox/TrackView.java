package be.projectjazzbox;

import be.projectjazzbox.audio.MusicEngine;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

/** One instrument row with pattern, mix and remove controls. */
public class TrackView extends HBox {

    private int selectedPhraseIndex;
    private final String[] phrases;
    private boolean muted;
    private boolean soloed;

    public TrackView(String instrumentLabel, String instrumentKey, String[] phrases,
                     MusicEngine musicEngine, Runnable onRemove) {
        if (phrases == null || phrases.length == 0) {
            throw new IllegalArgumentException("Each track needs at least one phrase.");
        }
        this.phrases = phrases.clone();

        setAlignment(Pos.CENTER_LEFT);
        setSpacing(8);
        setPadding(new Insets(12));
        setStyle("-fx-background-color: #262630; -fx-background-radius: 8;");

        Label instrument = new Label(instrumentLabel);
        instrument.setMinWidth(105);
        instrument.setStyle("-fx-text-fill: #f4c76b; -fx-font-weight: bold; -fx-font-size: 11px;");

        Label phrase = new Label(this.phrases[0]);
        phrase.setStyle("-fx-text-fill: #e4e4eb; -fx-font-size: 12px;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label volumeLabel = new Label("VOL");
        volumeLabel.setStyle("-fx-text-fill: #92929e; -fx-font-size: 10px;");

        Slider volumeSlider = new Slider(0, 100, 100);
        volumeSlider.setPrefWidth(78);
        volumeSlider.setMinWidth(58);
        volumeSlider.setMaxWidth(90);
        volumeSlider.setBlockIncrement(5);
        volumeSlider.setTooltip(new Tooltip("Instrument volume"));
        volumeSlider.valueProperty().addListener((obs, oldValue, newValue) ->
                musicEngine.setVolume(instrumentKey, newValue.intValue()));

        Button muteButton = new Button("MUTE");
        styleToggleButton(muteButton, false);
        muteButton.setOnAction(event -> {
            muted = !muted;
            musicEngine.setMuted(instrumentKey, muted);
            muteButton.setText(muted ? "MUTED" : "MUTE");
            styleToggleButton(muteButton, muted);
        });

        Button soloButton = new Button("SOLO");
        styleToggleButton(soloButton, false);
        soloButton.setOnAction(event -> {
            soloed = !soloed;
            musicEngine.setSolo(instrumentKey, soloed);
            styleToggleButton(soloButton, soloed);
        });

        Button nextButton = new Button("NEXT");
        styleActionButton(nextButton);
        nextButton.setOnAction(event -> {
            selectedPhraseIndex = (selectedPhraseIndex + 1) % this.phrases.length;
            phrase.setText(this.phrases[selectedPhraseIndex]);
            musicEngine.setPattern(instrumentKey, selectedPhraseIndex);
        });

        Button removeButton = new Button("×");
        removeButton.setTooltip(new Tooltip("Remove this instrument from the session"));
        removeButton.setStyle("-fx-background-color: transparent; -fx-text-fill: #a9a9b5; "
                + "-fx-font-size: 17px; -fx-padding: 2 6 2 6;");
        removeButton.setOnAction(event -> onRemove.run());

        getChildren().addAll(instrument, phrase, spacer, volumeLabel, volumeSlider,
                muteButton, soloButton, nextButton, removeButton);
    }

    private static void styleToggleButton(Button button, boolean active) {
        if (active) {
            button.setStyle("-fx-background-color: #d69b42; -fx-text-fill: #17171d; "
                    + "-fx-font-weight: bold; -fx-padding: 7 8 7 8; -fx-background-radius: 5;");
        } else {
            styleActionButton(button);
        }
    }

    private static void styleActionButton(Button button) {
        button.setStyle("-fx-background-color: #3a3a47; -fx-text-fill: white; "
                + "-fx-padding: 7 8 7 8; -fx-background-radius: 5;");
    }
}
