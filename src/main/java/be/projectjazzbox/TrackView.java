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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntConsumer;

/** A single percussion layer in the groove arrangement. */
public class TrackView extends HBox {
    private int selectedPhraseIndex;
    private final List<String> phrases;
    private final Label phraseLabel = new Label();
    private IntConsumer patternSelection;
    private boolean muted;
    private boolean soloed;

    public TrackView(String instrumentLabel, String instrumentKey, String[] initialPhrases,
                     MusicEngine musicEngine, Runnable onRemove) {
        if (initialPhrases == null || initialPhrases.length == 0)
            throw new IllegalArgumentException("Each track needs at least one phrase.");
        phrases = new ArrayList<>(Arrays.asList(initialPhrases));

        setAlignment(Pos.CENTER_LEFT);
        setSpacing(10);
        setPadding(new Insets(14, 16, 14, 16));
        getStyleClass().add("track-card");

        Label instrument = new Label(instrumentLabel);
        instrument.getStyleClass().add("track-name");
        instrument.setMinWidth(118);

        phraseLabel.setText(phrases.get(0));
        phraseLabel.getStyleClass().add("track-pattern");
        phraseLabel.setMaxWidth(190);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label volumeLabel = new Label("LEVEL");
        volumeLabel.getStyleClass().add("muted-label");
        Slider volumeSlider = new Slider(0, 100, 100);
        volumeSlider.setPrefWidth(90);
        volumeSlider.setMinWidth(65);
        volumeSlider.setMaxWidth(110);
        volumeSlider.setBlockIncrement(5);
        volumeSlider.setTooltip(new Tooltip("Layer volume"));
        volumeSlider.valueProperty().addListener((obs, oldValue, value) ->
                musicEngine.setVolume(instrumentKey, value.intValue()));

        Button muteButton = new Button("MUTE");
        muteButton.getStyleClass().add("small-button");
        muteButton.setOnAction(event -> {
            muted = !muted;
            musicEngine.setMuted(instrumentKey, muted);
            muteButton.setText(muted ? "MUTED" : "MUTE");
            muteButton.getStyleClass().removeAll("button-active");
            if (muted) muteButton.getStyleClass().add("button-active");
        });

        Button soloButton = new Button("SOLO");
        soloButton.getStyleClass().add("small-button");
        soloButton.setOnAction(event -> {
            soloed = !soloed;
            musicEngine.setSolo(instrumentKey, soloed);
            soloButton.getStyleClass().removeAll("button-active");
            if (soloed) soloButton.getStyleClass().add("button-active");
        });

        Button previousButton = new Button("‹  PREV");
        previousButton.getStyleClass().add("small-button");
        previousButton.setOnAction(event -> selectPhrase((selectedPhraseIndex - 1 + phrases.size()) % phrases.size()));

        Button nextButton = new Button("NEXT  ›");
        nextButton.getStyleClass().add("small-button");
        nextButton.setOnAction(event -> selectPhrase((selectedPhraseIndex + 1) % phrases.size()));

        Button removeButton = new Button("×");
        removeButton.getStyleClass().add("icon-button");
        removeButton.setTooltip(new Tooltip("Remove this percussion layer"));
        removeButton.setOnAction(event -> onRemove.run());

        getChildren().addAll(instrument, phraseLabel, spacer, volumeLabel, volumeSlider,
                muteButton, soloButton, previousButton, nextButton, removeButton);
    }

    private void selectPhrase(int index) {
        selectedPhraseIndex = index;
        phraseLabel.setText(phrases.get(index));
        if (patternSelection != null) patternSelection.accept(index);
    }

    public void addPhrase(String name) {
        addPhrase(name, true);
    }

    public void addPhrase(String name, boolean select) {
        if (name == null || name.isBlank()) return;
        phrases.add(name.trim());
        if (select) selectPhrase(phrases.size() - 1);
    }

    /** Removes a phrase by its displayed index and keeps the selected index valid. */
    public void removePhraseAt(int index) {
        if (index < 0 || index >= phrases.size()) return;
        phrases.remove(index);
        if (phrases.isEmpty()) return;
        if (selectedPhraseIndex == index) selectPhrase(0);
        else if (selectedPhraseIndex > index) {
            selectedPhraseIndex--;
            phraseLabel.setText(phrases.get(selectedPhraseIndex));
            if (patternSelection != null) patternSelection.accept(selectedPhraseIndex);
        }
    }

    public void setPatternSelection(IntConsumer selection) {
        patternSelection = selection;
    }
}
