package be.projectjazzbox;

import be.projectjazzbox.audio.MidiMusicEngine;
import be.projectjazzbox.audio.MusicEngine;
import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Duration;

import javax.sound.midi.MidiUnavailableException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class App extends Application {
    private static final String APP_NAME = "DRUMBOX";
    private static final String[] DRUM_NAMES = {"KICK", "SNARE", "CLOSED HAT", "OPEN HAT", "LOW TOM", "CRASH"};
    private static final int[] DRUM_NOTES = {36, 38, 42, 46, 45, 49};
    private static final String[] DEFAULT_KEYS = {"A", "S", "D", "F", "G", "H"};

    private MusicEngine musicEngine;
    private VBox tracks;
    private TrackView mainDrumTrack;
    private TabPane tabs;
    private Tab grooveTab;
    private Tab patternTab;
    private VBox patternLibrary;
    private Label toast;
    private boolean playing;
    private final Set<String> activeInstruments = new HashSet<>();
    private final List<CustomPattern> customPatterns = new ArrayList<>();
    private final Map<KeyCode, Integer> keyMap = new HashMap<>();
    private final Button[] keyButtons = new Button[DRUM_NAMES.length];
    private int remappingRow = -1;

    private record InstrumentOption(String name, String key, String description) {}
    private record CustomPattern(String name, int[][] hits) {}

    private static final List<InstrumentOption> PERCUSSION = List.of(
            new InstrumentOption("Congas", "congas", "Warm hand-drum patterns and rolling accents."),
            new InstrumentOption("Bongos", "bongos", "Quick high/low hand-drum conversations."),
            new InstrumentOption("Timbales", "timbales", "Sharp metallic attacks and Latin-style fills."),
            new InstrumentOption("Cowbell & Agogo", "cowbell & agogo", "Cutting bell patterns and two-tone accents."),
            new InstrumentOption("Shaker & Tambourine", "shaker & tambourine", "Continuous motion, shakes and bright accents."),
            new InstrumentOption("Taiko", "taiko", "Big, weighty tom-based rhythmic phrases."),
            new InstrumentOption("Toms", "toms", "Rolling tom grooves and descending fills."),
            new InstrumentOption("Claves & Woodblock", "claves & woodblock", "Dry clicks and interlocking rhythmic patterns.")
    );

    @Override
    public void start(Stage stage) {
        try {
            musicEngine = new MidiMusicEngine();
        } catch (MidiUnavailableException exception) {
            showAudioError(stage, exception);
            return;
        }

        Label title = new Label(APP_NAME);
        title.getStyleClass().add("brand-title");
        Label subtitle = new Label("RHYTHM LAB  /  BUILD LOUDER");
        subtitle.getStyleClass().add("brand-subtitle");

        tabs = new TabPane();
        grooveTab = new Tab("GROOVE STUDIO");
        patternTab = new Tab("PATTERN LAB");
        grooveTab.setClosable(false);
        patternTab.setClosable(false);
        grooveTab.setContent(buildGrooveStudio());
        patternTab.setContent(buildPatternStudio());
        tabs.getTabs().addAll(grooveTab, patternTab);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getStyleClass().add("drumbox-tabs");

        toast = new Label();
        toast.getStyleClass().add("toast");
        toast.setOpacity(0);
        toast.setManaged(false);

        VBox root = new VBox(18, title, subtitle, tabs, toast);
        root.setPadding(new Insets(28, 32, 24, 32));
        root.getStyleClass().add("app-root");
        VBox.setVgrow(tabs, Priority.ALWAYS);

        Scene scene = new Scene(root, 1020, 790);
        scene.getStylesheets().add("data:text/css," + stylesheet().replace(" ", "%20").replace("#", "%23").replace("\n", "%0A").replace("{", "%7B").replace("}", "%7D").replace(":", "%3A").replace(";", "%3B").replace(",", "%2C").replace("(", "%28").replace(")", "%29").replace("-", "%2D"));
        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> handlePatternKey(event));
        stage.setTitle("DrumBox — Drum Arrangement Studio");
        stage.setMinWidth(900);
        stage.setMinHeight(700);
        stage.setScene(scene);
        stage.setOnCloseRequest(event -> musicEngine.close());
        stage.show();
    }

    private VBox buildGrooveStudio() {
        Label intro = new Label("Layer drum and percussion phrases into one evolving groove.");
        intro.getStyleClass().add("section-copy");

        Label tempoLabel = new Label("TEMPO");
        tempoLabel.getStyleClass().add("section-kicker");
        Slider tempoSlider = new Slider(60, 220, 120);
        tempoSlider.setShowTickLabels(true);
        tempoSlider.setMajorTickUnit(40);
        tempoSlider.setMinorTickCount(3);
        tempoSlider.setBlockIncrement(1);
        tempoSlider.setMaxWidth(Double.MAX_VALUE);
        Label bpmValue = new Label("120 BPM");
        bpmValue.getStyleClass().add("bpm-value");
        tempoSlider.valueProperty().addListener((obs, oldValue, value) -> {
            int bpm = value.intValue();
            bpmValue.setText(bpm + " BPM");
            musicEngine.setTempo(bpm);
        });
        HBox tempoRow = new HBox(16, tempoLabel, tempoSlider, bpmValue);
        tempoRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(tempoSlider, Priority.ALWAYS);
        tempoRow.getStyleClass().add("panel");

        HBox heading = new HBox();
        Label sectionTitle = new Label("YOUR PERCUSSION");
        sectionTitle.getStyleClass().add("section-title");
        Region push = new Region();
        HBox.setHgrow(push, Priority.ALWAYS);
        Button addInstrument = new Button("+  ADD INSTRUMENT");
        addInstrument.getStyleClass().add("primary-button");
        addInstrument.setOnAction(event -> openInstrumentPicker());
        heading.getChildren().addAll(sectionTitle, push, addInstrument);
        heading.setAlignment(Pos.CENTER_LEFT);

        tracks = new VBox(10);
        tracks.getStyleClass().add("track-list");
        ScrollPane trackScroll = new ScrollPane(tracks);
        trackScroll.setFitToWidth(true);
        trackScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        trackScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        trackScroll.getStyleClass().add("track-scroll");
        VBox.setVgrow(trackScroll, Priority.ALWAYS);

        addTrack("DRUM KIT", "drums", new String[]{
                "Funk pocket", "Broken beat", "Half-time stomp", "Fusion drive",
                "Breakcore: chopped blast", "Breakcore: double-time panic", "Breakcore: fractured rush",
                "Chaotic jazz: odd accents", "Chaotic jazz: tom conversation", "Chaotic jazz: explosive ensemble"
        });
        loadCustomPatterns();

        Button playButton = new Button("▶");
        playButton.getStyleClass().add("transport-play");
        playButton.setTooltip(new javafx.scene.control.Tooltip("Play / pause"));
        playButton.setOnAction(event -> {
            if (playing) {
                musicEngine.pause();
                playing = false;
                playButton.setText("▶");
                playButton.setTooltip(new javafx.scene.control.Tooltip("Play"));
            } else {
                musicEngine.play();
                playing = true;
                playButton.setText("Ⅱ");
                playButton.setTooltip(new javafx.scene.control.Tooltip("Pause"));
            }
        });
        Button stopButton = new Button("■  STOP");
        stopButton.getStyleClass().add("secondary-button");
        stopButton.setOnAction(event -> {
            musicEngine.stop();
            playing = false;
            playButton.setText("▶");
            playButton.setTooltip(new javafx.scene.control.Tooltip("Play"));
        });
        Label transportHint = new Label("PLAY / PAUSE");
        transportHint.getStyleClass().add("muted-label");
        HBox transport = new HBox(12, playButton, stopButton, transportHint);
        transport.setAlignment(Pos.CENTER_LEFT);
        transport.getStyleClass().add("transport-panel");

        VBox content = new VBox(16, intro, tempoRow, heading, trackScroll, transport);
        content.setPadding(new Insets(20, 2, 8, 2));
        return content;
    }

    private VBox buildPatternStudio() {
        Label intro = new Label("Build a beat step by step. Your pattern loops over four bars.");
        intro.getStyleClass().add("section-copy");

        TextField nameField = new TextField();
        nameField.setPromptText("Name your pattern");
        nameField.getStyleClass().add("pattern-name-field");

        GridPane grid = new GridPane();
        grid.setHgap(7);
        grid.setVgap(12);
        grid.getStyleClass().add("step-grid");
        Label drumHeader = new Label("DRUM");
        drumHeader.getStyleClass().add("grid-header");
        grid.add(drumHeader, 0, 0);
        for (int step = 0; step < 16; step++) {
            Label number = new Label(String.format("%02d", step + 1));
            number.getStyleClass().add("step-number");
            grid.add(number, step + 1, 0);
        }

        for (int row = 0; row < DRUM_NAMES.length; row++) {
            final int rowIndex = row;
            Label drumName = new Label(DRUM_NAMES[row]);
            drumName.getStyleClass().add("drum-row-name");
            grid.add(drumName, 0, row + 1);

            Button keyButton = new Button(DEFAULT_KEYS[row]);
            keyButton.getStyleClass().add("key-map-button");
            keyButton.setTooltip(new javafx.scene.control.Tooltip("Click, then press a key to remap this drum"));
            keyButtons[row] = keyButton;
            keyMap.put(KeyCode.getKeyCode(DEFAULT_KEYS[row]), row);
            keyButton.setOnAction(event -> {
                remappingRow = rowIndex;
                showToast("Press a keyboard key for " + DRUM_NAMES[rowIndex]);
                keyButton.setText("...");
                patternTab.getContent().requestFocus();
            });
            grid.add(keyButton, 17, row + 1);

            for (int step = 0; step < 16; step++) {
                CheckBox hit = new CheckBox();
                hit.getStyleClass().add("step-hit");
                hit.setAccessibleText(DRUM_NAMES[row] + " step " + (step + 1));
                grid.add(hit, step + 1, row + 1);
            }
        }

        Label mappingHint = new Label("KEYS: A kick  ·  S snare  ·  D closed hat  ·  F open hat  ·  G tom  ·  H crash. Click a key label to remap.");
        mappingHint.getStyleClass().add("mapping-hint");

        Button clearButton = new Button("CLEAR GRID");
        clearButton.getStyleClass().add("secondary-button");
        clearButton.setOnAction(event -> {
            for (javafx.scene.Node node : grid.getChildren())
                if (node instanceof CheckBox box) box.setSelected(false);
        });
        Button saveButton = new Button("＋  SAVE PATTERN");
        saveButton.getStyleClass().add("primary-button");
        saveButton.setOnAction(event -> savePattern(nameField, grid));

        HBox editorActions = new HBox(10, clearButton, saveButton);
        editorActions.setAlignment(Pos.CENTER_RIGHT);

        Label libraryTitle = new Label("YOUR PATTERNS");
        libraryTitle.getStyleClass().add("section-title");
        patternLibrary = new VBox(8);
        patternLibrary.getStyleClass().add("pattern-library");
        refreshPatternLibrary();

        VBox editorCard = new VBox(16, nameField, grid, mappingHint, editorActions);
        editorCard.getStyleClass().add("panel");
        VBox libraryCard = new VBox(12, libraryTitle, patternLibrary);
        libraryCard.getStyleClass().add("panel");

        VBox content = new VBox(16, intro, editorCard, libraryCard);
        content.setPadding(new Insets(20, 2, 8, 2));
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("pattern-scroll");
        return new VBox(scroll);
    }

    private void handlePatternKey(KeyEvent event) {
        if (tabs == null || tabs.getSelectionModel().getSelectedItem() != patternTab) return;
        if (event.getCode() == KeyCode.ESCAPE && remappingRow >= 0) {
            remappingRow = -1;
            refreshKeyLabels();
            showToast("Key mapping cancelled");
            event.consume();
            return;
        }
        if (event.getCode() == KeyCode.TAB || event.getCode().isModifierKey()) return;
        if (remappingRow >= 0) {
            int row = remappingRow;
            keyMap.entrySet().removeIf(entry -> entry.getValue() == row);
            Integer previousRow = keyMap.put(event.getCode(), row);
            if (previousRow != null && previousRow != row) {
                keyMap.entrySet().removeIf(entry -> entry.getValue() == previousRow);
            }
            remappingRow = -1;
            refreshKeyLabels();
            showToast("Mapped " + event.getCode().getName() + " to " + DRUM_NAMES[row]);
            event.consume();
            return;
        }
        Integer row = keyMap.get(event.getCode());
        if (row != null) {
            musicEngine.previewDrum(DRUM_NOTES[row], row < 2 ? 112 : 88);
            event.consume();
        }
    }

    private void refreshKeyLabels() {
        for (int row = 0; row < keyButtons.length; row++) {
            int target = row;
            String key = keyMap.entrySet().stream().filter(entry -> entry.getValue() == target)
                    .map(entry -> entry.getKey().getName()).findFirst().orElse("—");
            keyButtons[row].setText(key);
        }
    }

    private void savePattern(TextField nameField, GridPane grid) {
        String name = nameField.getText() == null ? "" : nameField.getText().trim();
        if (name.isEmpty()) {
            showToast("Give your pattern a name first");
            return;
        }
        List<int[]> hits = new ArrayList<>();
        for (int row = 0; row < DRUM_NAMES.length; row++) {
            for (int step = 0; step < 16; step++) {
                for (javafx.scene.Node node : grid.getChildren()) {
                    if (GridPane.getRowIndex(node) != null && GridPane.getRowIndex(node) == row + 1
                            && GridPane.getColumnIndex(node) != null && GridPane.getColumnIndex(node) == step + 1
                            && node instanceof CheckBox box && box.isSelected()) {
                        hits.add(new int[]{step, DRUM_NOTES[row], row < 2 ? 108 : 76, 1});
                    }
                }
            }
        }
        if (hits.isEmpty()) {
            showToast("Add at least one hit to your pattern");
            return;
        }
        int[][] patternHits = hits.toArray(new int[0][]);
        try {
            musicEngine.addCustomPattern("drums", patternHits);
            customPatterns.add(new CustomPattern(name, patternHits));
            mainDrumTrack.addPhrase(name);
            persistCustomPatterns();
            refreshPatternLibrary();
            nameField.clear();
            for (javafx.scene.Node node : grid.getChildren())
                if (node instanceof CheckBox box) box.setSelected(false);
            showToast("✓  " + name + " added to your drum patterns");
        } catch (RuntimeException | IOException exception) {
            showToast("Couldn't save pattern: " + exception.getMessage());
        }
    }

    private void refreshPatternLibrary() {
        if (patternLibrary == null) return;
        patternLibrary.getChildren().clear();
        if (customPatterns.isEmpty()) {
            Label empty = new Label("No custom patterns yet. Create one above.");
            empty.getStyleClass().add("section-copy");
            patternLibrary.getChildren().add(empty);
            return;
        }
        for (int i = 0; i < customPatterns.size(); i++) {
            final int index = i;
            HBox item = new HBox(12);
            item.setAlignment(Pos.CENTER_LEFT);
            item.getStyleClass().add("library-row");
            Label name = new Label(customPatterns.get(i).name());
            name.getStyleClass().add("library-name");
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            Button delete = new Button("DELETE");
            delete.getStyleClass().add("danger-button");
            delete.setOnAction(event -> deletePattern(index));
            item.getChildren().addAll(name, spacer, delete);
            patternLibrary.getChildren().add(item);
        }
    }

    private void deletePattern(int index) {
        if (index < 0 || index >= customPatterns.size()) return;
        String deletedName = customPatterns.get(index).name();
        musicEngine.removeCustomPattern(index);
        customPatterns.remove(index);
        mainDrumTrack.removePhraseAt(10 + index);
        try {
            persistCustomPatterns();
            refreshPatternLibrary();
            showToast("Removed " + deletedName);
        } catch (IOException exception) {
            showToast("Removed for this session; couldn't update saved file");
        }
    }

    private void openInstrumentPicker() {
        Stage picker = new Stage();
        picker.initOwner(tabs.getScene().getWindow());
        picker.initModality(Modality.WINDOW_MODAL);
        picker.setTitle("Add percussion");
        Label heading = new Label("CHOOSE YOUR PERCUSSION");
        heading.getStyleClass().add("dialog-title");
        Label description = new Label("Add another layer to your groove.");
        description.getStyleClass().add("section-copy");

        VBox options = new VBox(9);
        for (InstrumentOption option : PERCUSSION) {
            HBox row = new HBox(12);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("instrument-option");
            VBox text = new VBox(3);
            Label name = new Label(option.name());
            name.getStyleClass().add("library-name");
            Label detail = new Label(option.description());
            detail.getStyleClass().add("section-copy");
            text.getChildren().addAll(name, detail);
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            Button add = new Button(activeInstruments.contains(option.key()) ? "ADDED" : "+");
            add.getStyleClass().add("add-circle");
            add.setDisable(activeInstruments.contains(option.key()));
            add.setOnAction(event -> {
                addTrack(option.name().toUpperCase(), option.key(), patternsFor(option.key()));
                picker.close();
                showToast("✓  " + option.name() + " added");
            });
            row.getChildren().addAll(text, spacer, add);
            options.getChildren().add(row);
        }
        VBox content = new VBox(14, heading, description, options);
        content.setPadding(new Insets(24));
        content.getStyleClass().add("dialog-root");
        Scene scene = new Scene(content, 540, 610);
        scene.getStylesheets().add(tabs.getScene().getStylesheets().get(0));
        picker.setScene(scene);
        picker.setResizable(false);
        picker.show();
    }

    private static String[] patternsFor(String key) {
        return switch (key) {
            case "congas" -> new String[]{"Tumbao groove", "Open-tone conversation", "Syncopated march", "Busy hand pattern"};
            case "bongos" -> new String[]{"Martillo", "Broken accents", "Rolling phrase", "Call and response"};
            case "timbales" -> new String[]{"Cascara pulse", "Rimshot drive", "Timbal fills", "Salsa-inspired push"};
            case "cowbell & agogo" -> new String[]{"Steady bell", "Offbeat bell", "Two-tone conversation", "Driving accents"};
            case "shaker & tambourine" -> new String[]{"Straight eighths", "Loose sixteenths", "Sparse texture", "Busy shake"};
            case "taiko" -> new String[]{"Big pulse", "Rolling hits", "Half-time weight", "Rapid drive"};
            case "toms" -> new String[]{"Low tom groove", "Descending fills", "Rolling toms", "Tom-heavy drive"};
            case "claves & woodblock" -> new String[]{"Clave pulse", "Cross-rhythm", "Woodblock accents", "Interlocking pattern"};
            default -> new String[]{"Steady pulse", "Syncopated groove", "Spacious pattern", "Driving pattern"};
        };
    }

    private void addTrack(String label, String key, String[] phrases) {
        activeInstruments.add(key);
        musicEngine.setMuted(key, false);
        TrackView[] row = new TrackView[1];
        row[0] = new TrackView(label, key, phrases, musicEngine, () -> {
            musicEngine.setMuted(key, true);
            musicEngine.setSolo(key, false);
            tracks.getChildren().remove(row[0]);
            activeInstruments.remove(key);
        });
        if ("drums".equals(key)) {
            mainDrumTrack = row[0];
            row[0].setPatternSelection(index -> musicEngine.setPattern(key, index));
        }
        tracks.getChildren().add(row[0]);
    }

    private Path customPatternFile() {
        return Path.of(System.getProperty("user.home"), ".drumbox", "custom-drum-patterns.txt");
    }

    private void loadCustomPatterns() {
        Path file = customPatternFile();
        if (!Files.exists(file) || mainDrumTrack == null) return;
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                try {
                    String[] sections = line.split("\\|", 2);
                    if (sections.length != 2) continue;
                    String name = new String(Base64.getDecoder().decode(sections[0]), StandardCharsets.UTF_8);
                    List<int[]> hits = new ArrayList<>();
                    for (String item : sections[1].split(";")) {
                        String[] values = item.split(",");
                        if (values.length != 4) continue;
                        hits.add(new int[]{Integer.parseInt(values[0]), Integer.parseInt(values[1]),
                                Integer.parseInt(values[2]), Integer.parseInt(values[3])});
                    }
                    if (name.isBlank() || hits.isEmpty()) continue;
                    int[][] patternHits = hits.toArray(new int[0][]);
                    musicEngine.addCustomPattern("drums", patternHits);
                    customPatterns.add(new CustomPattern(name, patternHits));
                    mainDrumTrack.addPhrase(name, false);
                } catch (RuntimeException ignored) {
                    // Ignore a malformed saved line without blocking the remaining library.
                }
            }
        } catch (IOException exception) {
            System.err.println("Could not load custom patterns: " + exception.getMessage());
        }
    }

    private void persistCustomPatterns() throws IOException {
        Path file = customPatternFile();
        Files.createDirectories(file.getParent());
        List<String> lines = new ArrayList<>();
        for (CustomPattern pattern : customPatterns) {
            StringBuilder line = new StringBuilder(Base64.getEncoder().encodeToString(
                    pattern.name().getBytes(StandardCharsets.UTF_8))).append('|');
            for (int i = 0; i < pattern.hits().length; i++) {
                if (i > 0) line.append(';');
                int[] hit = pattern.hits()[i];
                line.append(hit[0]).append(',').append(hit[1]).append(',')
                        .append(hit[2]).append(',').append(hit[3]);
            }
            lines.add(line.toString());
        }
        Files.write(file, lines, StandardCharsets.UTF_8);
    }

    private void showToast(String message) {
        if (toast == null) return;
        toast.setText(message);
        toast.setManaged(true);
        toast.setOpacity(1);
        PauseTransition wait = new PauseTransition(Duration.seconds(2.2));
        FadeTransition fade = new FadeTransition(Duration.millis(450), toast);
        fade.setFromValue(1);
        fade.setToValue(0);
        wait.setOnFinished(event -> fade.playFromStart());
        fade.setOnFinished(event -> fade.playFromStart());
        fade.setOnFinished(event -> fade.playFromStart());
        wait.playFromStart();
    }

    private static String stylesheet() {
        return """
            .root { -fx-font-family: "Segoe UI"; }
            .app-root, .dialog-root { -fx-background-color: #11131a; }
            .brand-title { -fx-font-size: 34px; -fx-font-weight: 900; -fx-text-fill: #f4c76b; -fx-letter-spacing: 3px; }
            .brand-subtitle, .section-kicker { -fx-text-fill: #8d96a8; -fx-font-size: 10px; -fx-font-weight: bold; -fx-letter-spacing: 2px; }
            .section-title, .dialog-title { -fx-text-fill: #f4c76b; -fx-font-size: 14px; -fx-font-weight: bold; }
            .section-copy, .muted-label { -fx-text-fill: #9099aa; -fx-font-size: 11px; }
            .bpm-value { -fx-text-fill: #f4c76b; -fx-font-size: 14px; -fx-font-weight: bold; }
            .panel { -fx-background-color: #1b202b; -fx-background-radius: 12; -fx-padding: 18; -fx-border-color: #2a3241; -fx-border-radius: 12; }
            .track-card { -fx-background-color: #202633; -fx-background-radius: 10; -fx-border-color: #2d3747; -fx-border-radius: 10; }
            .track-name { -fx-text-fill: #f4c76b; -fx-font-size: 11px; -fx-font-weight: bold; }
            .track-pattern, .library-name { -fx-text-fill: #e6eaf1; -fx-font-size: 12px; }
            .track-scroll, .pattern-scroll { -fx-background: transparent; -fx-background-color: transparent; -fx-border-color: transparent; }
            .track-scroll > .viewport, .pattern-scroll > .viewport { -fx-background-color: transparent; }
            .track-list { -fx-padding: 2 4 2 2; }
            .drumbox-tabs { -fx-background-color: transparent; }
            .drumbox-tabs .tab-header-area .tab-header-background { -fx-background-color: transparent; }
            .drumbox-tabs .tab { -fx-background-color: #202633; -fx-background-radius: 8 8 0 0; -fx-padding: 9 18 9 18; }
            .drumbox-tabs .tab:selected { -fx-background-color: #f4c76b; }
            .drumbox-tabs .tab .tab-label { -fx-text-fill: #aeb7c6; -fx-font-weight: bold; -fx-font-size: 10px; }
            .drumbox-tabs .tab:selected .tab-label { -fx-text-fill: #151922; }
            .primary-button { -fx-background-color: #f4c76b; -fx-text-fill: #171a20; -fx-font-weight: bold; -fx-background-radius: 7; -fx-padding: 10 16; }
            .primary-button:hover, .transport-play:hover, .add-circle:hover { -fx-background-color: #ffda88; }
            .secondary-button, .small-button { -fx-background-color: #303949; -fx-text-fill: #e6eaf1; -fx-font-weight: bold; -fx-background-radius: 7; -fx-padding: 8 11; }
            .button-active { -fx-background-color: #f4c76b; -fx-text-fill: #171a20; }
            .icon-button { -fx-background-color: transparent; -fx-text-fill: #aeb7c6; -fx-font-size: 20px; }
            .transport-panel { -fx-background-color: #1b202b; -fx-background-radius: 12; -fx-padding: 14; }
            .transport-play { -fx-background-color: #f4c76b; -fx-text-fill: #151922; -fx-font-size: 18px; -fx-font-weight: bold; -fx-min-width: 52px; -fx-min-height: 46px; -fx-background-radius: 9; }
            .toast { -fx-background-color: #263b32; -fx-text-fill: #a7efc5; -fx-padding: 10 16; -fx-background-radius: 8; -fx-font-weight: bold; }
            .pattern-name-field, .text-field { -fx-background-color: #111720; -fx-text-fill: #e6eaf1; -fx-prompt-text-fill: #657184; -fx-border-color: #354052; -fx-border-radius: 7; -fx-background-radius: 7; -fx-padding: 10; }
            .step-grid { -fx-padding: 8 2; }
            .grid-header, .step-number { -fx-text-fill: #8290a4; -fx-font-size: 9px; -fx-font-weight: bold; }
            .drum-row-name { -fx-text-fill: #f4c76b; -fx-font-size: 10px; -fx-font-weight: bold; -fx-min-width: 94px; }
            .step-hit { -fx-padding: 2; }
            .step-hit .box { -fx-background-color: #111720; -fx-border-color: #4a5669; -fx-border-radius: 4; -fx-background-radius: 4; -fx-min-width: 16px; -fx-min-height: 16px; }
            .step-hit:selected .box { -fx-background-color: #f4c76b; -fx-border-color: #f4c76b; }
            .step-hit:selected .mark { -fx-background-color: #171a20; }
            .key-map-button { -fx-background-color: #344154; -fx-text-fill: #f4c76b; -fx-font-weight: bold; -fx-min-width: 34px; -fx-background-radius: 5; }
            .mapping-hint { -fx-text-fill: #8793a6; -fx-font-size: 10px; }
            .library-row, .instrument-option { -fx-background-color: #202633; -fx-background-radius: 8; -fx-padding: 11; }
            .danger-button { -fx-background-color: #4b2b31; -fx-text-fill: #ffb6b6; -fx-font-size: 10px; -fx-font-weight: bold; -fx-background-radius: 6; }
            .add-circle { -fx-background-color: #f4c76b; -fx-text-fill: #171a20; -fx-font-size: 16px; -fx-font-weight: bold; -fx-min-width: 34px; -fx-min-height: 34px; -fx-background-radius: 18; }
            .slider .track { -fx-background-color: #394354; }
            .slider .thumb { -fx-background-color: #f4c76b; }
            .check-box .box { -fx-background-color: #111720; -fx-border-color: #4a5669; -fx-border-radius: 4; -fx-background-radius: 4; }
            .check-box:selected .box { -fx-background-color: #f4c76b; }
            """;
    }

    private void showAudioError(Stage stage, MidiUnavailableException exception) {
        Label message = new Label("DrumBox couldn't initialise your computer's MIDI audio device.\n"
                + "Check that audio is available, then launch the app again.\n\n"
                + exception.getMessage());
        message.setWrapText(true);
        VBox root = new VBox(12, new Label("AUDIO UNAVAILABLE"), message);
        root.setPadding(new Insets(24));
        root.setStyle("-fx-background-color: #11131a; -fx-text-fill: white;");
        message.setStyle("-fx-text-fill: white;");
        stage.setTitle("DrumBox — Audio error");
        stage.setScene(new Scene(root, 440, 190));
        stage.show();
    }

    @Override
    public void stop() {
        if (musicEngine != null) musicEngine.close();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
