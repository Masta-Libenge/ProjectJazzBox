package be.projectjazzbox;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

public class TrackView extends HBox {

    private int selectedPhraseIndex = 0;

    public TrackView(String instrument, String... phrases) {
        if (phrases.length == 0) {
            throw new IllegalArgumentException("Each track needs at least one phrase.");
        }

        setAlignment(Pos.CENTER_LEFT);
        setSpacing(14);
        setPadding(new Insets(14));
        setStyle("-fx-background-color: #262630; -fx-background-radius: 8;");

        Label instrumentLabel = new Label(instrument);
        instrumentLabel.setMinWidth(125);
        instrumentLabel.setStyle("-fx-text-fill: #f4c76b; -fx-font-weight: bold;");

        Label phraseLabel = new Label(phrases[selectedPhraseIndex]);
        phraseLabel.setStyle("-fx-text-fill: #e4e4eb;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button chooseButton = new Button("Next phrase");
        chooseButton.setStyle("-fx-background-color: #3a3a47; -fx-text-fill: white;");
        chooseButton.setOnAction(event -> {
            selectedPhraseIndex = (selectedPhraseIndex + 1) % phrases.length;
            phraseLabel.setText(phrases[selectedPhraseIndex]);
        });

        getChildren().addAll(instrumentLabel, phraseLabel, spacer, chooseButton);
    }
}
