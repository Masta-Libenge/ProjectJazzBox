package be.projectjazzbox;

import be.projectjazzbox.audio.MusicEngine;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

/**
 * One instrument row. Selecting a phrase immediately updates the arrangement.
 */
public class TrackView extends HBox {

    private int selectedPhraseIndex;
    private final String[] phrases;

    public TrackView(String instrumentLabel, String instrumentKey, String[] phrases, MusicEngine musicEngine) {
        if (phrases == null || phrases.length == 0) {
            throw new IllegalArgumentException("Each track needs at least one phrase.");
        }
        this.phrases = phrases.clone();

        setAlignment(Pos.CENTER_LEFT);
        setSpacing(14);
        setPadding(new Insets(15));
        setStyle("-fx-background-color: #262630; -fx-background-radius: 8;");

        Label instrument = new Label(instrumentLabel);
        instrument.setMinWidth(130);
        instrument.setStyle("-fx-text-fill: #f4c76b; -fx-font-weight: bold; -fx-font-size: 11px;");

        Label phrase = new Label(this.phrases[0]);
        phrase.setStyle("-fx-text-fill: #e4e4eb; -fx-font-size: 13px;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button nextButton = new Button("NEXT  →");
        nextButton.setStyle("-fx-background-color: #3a3a47; -fx-text-fill: white; "
                + "-fx-padding: 8 13 8 13; -fx-background-radius: 5;");
        nextButton.setOnAction(event -> {
            selectedPhraseIndex = (selectedPhraseIndex + 1) % this.phrases.length;
            phrase.setText(this.phrases[selectedPhraseIndex]);
            musicEngine.setPattern(instrumentKey, selectedPhraseIndex);
        });

        getChildren().addAll(instrument, phrase, spacer, nextButton);
    }
}
