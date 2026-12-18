package be.projectjazzbox;

import be.projectjazzbox.audio.MidiMusicEngine;
import be.projectjazzbox.audio.MusicEngine;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.CheckBox;
import javafx.scene.control.TextField;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.layout.HBox;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import javax.sound.midi.MidiUnavailableException;
import java.util.HashSet;
import java.util.Set;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.util.Base64;

public class App extends Application {
    private MusicEngine musicEngine;
    private VBox tracks;
    private TrackView mainDrumTrack;
    private final Set<String> activeInstruments = new HashSet<>();

    private static final String[] PERCUSSION = {
            "Congas", "Bongos", "Timbales", "Cowbell & Agogo",
            "Shaker & Tambourine", "Taiko", "Toms", "Claves & Woodblock"
    };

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
        Label subtitle = new Label("BUILD A RHYTHM SECTION — DRUMS ONLY");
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

        Label sectionTitle = new Label("YOUR PERCUSSION");
        sectionTitle.setStyle("-fx-text-fill: #f4c76b; -fx-font-size: 12px; -fx-font-weight: bold;");
        tracks = new VBox(10);
        ScrollPane trackScroll = new ScrollPane(tracks);
        trackScroll.setFitToWidth(true);
        trackScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        trackScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        trackScroll.setPrefViewportHeight(370);
        trackScroll.setStyle("-fx-background: #191920; -fx-background-color: #191920;");

        addTrack("DRUM KIT", "drums",
                new String[]{"Funk pocket", "Broken beat", "Half-time stomp", "Fusion drive", "Breakcore: chopped blast", "Breakcore: double-time panic", "Breakcore: fractured rush", "Chaotic jazz: odd accents", "Chaotic jazz: tom conversation", "Chaotic jazz: explosive ensemble"});
        loadCustomPatterns();

        ComboBox<String> instrumentPicker = new ComboBox<>();
        instrumentPicker.getItems().addAll(PERCUSSION);
        instrumentPicker.setPromptText("Add a percussion part");
        instrumentPicker.setPrefWidth(210);

        Button addButton = new Button("+ ADD PERCUSSION");
        addButton.setStyle("-fx-background-color: #3a3a47; -fx-text-fill: white; "
                + "-fx-font-weight: bold; -fx-padding: 9 12 9 12; -fx-background-radius: 5;");
        addButton.setOnAction(event -> {
            String choice = instrumentPicker.getValue();
            if (choice == null) return;
            String key = choice.toLowerCase();
            if (activeInstruments.contains(key)) return;
            String[] patterns = patternsFor(key);
            addTrack(choice.toUpperCase(), key, patterns);
            instrumentPicker.getSelectionModel().clearSelection();
        });
        Button createPatternButton = new Button("＋ CREATE YOUR PATTERN");
        createPatternButton.setStyle("-fx-background-color: #d69b42; -fx-text-fill: #17171d; "
                + "-fx-font-weight: bold; -fx-padding: 9 12 9 12; -fx-background-radius: 5;");
        createPatternButton.setOnAction(event -> openPatternEditor());
        HBox addControls = new HBox(10, instrumentPicker, addButton, createPatternButton);
        addControls.setAlignment(Pos.CENTER_LEFT);

        Button playButton = new Button("▶   PLAY GROOVE");
        playButton.setStyle("-fx-background-color: #d69b42; -fx-text-fill: #17171d; "
                + "-fx-font-weight: bold; -fx-padding: 13 24 13 24; -fx-background-radius: 6;");
        playButton.setOnAction(event -> musicEngine.play());
        Button stopButton = new Button("■   STOP");
        stopButton.setStyle("-fx-background-color: #3a3a47; -fx-text-fill: white; "
                + "-fx-font-weight: bold; -fx-padding: 13 22 13 22; -fx-background-radius: 6;");
        stopButton.setOnAction(event -> musicEngine.stop());
        HBox transport = new HBox(10, playButton, stopButton);
        transport.setAlignment(Pos.CENTER_LEFT);

        Label status = new Label("Layer percussion patterns, adjust their levels, and lock into a groove.");
        status.setStyle("-fx-text-fill: #92929e; -fx-font-size: 11px;");
        Region spacer = new Region();
        VBox root = new VBox(16, title, subtitle, tempoControls, sectionTitle,
                trackScroll, addControls, transport, status, spacer);
        root.setPadding(new Insets(30));
        root.setStyle("-fx-background-color: #191920;");
        root.setFillWidth(true);

        Scene scene = new Scene(root, 860, 720);
        stage.setTitle("JazzBox — Drum Arrangement Studio");
        stage.setMinWidth(760);
        stage.setMinHeight(620);
        stage.setScene(scene);
        stage.setOnCloseRequest(event -> musicEngine.close());
        stage.show();
    }

    private static String[] patternsFor(String key) {
        return switch (key) {
            case "congas" -> new String[]{"Tumbao groove", "Open-tone conversation", "Syncopated march", "Busy hand pattern"};
            case "bongos" -> new String[]{"Martillo", "Broken accents", "Rolling phrase", "Call and response"};
            case "timbales" -> new String[]{"Cascara pulse", "Rimshot drive", "Timbal fills", "Salsa-inspired push"};
            case "cowbell & agogo" -> new String[]{"Steady bell", "Offbeat bell", "Two-tone conversation", "Driving accents"};
            case "shaker & tambourine" -> new String[]{"Straight eighths", "Loose sixteenths", "Sparse texture", "Busy shake"};
            case "taiko" -> new String[]{"Big pulse", "Rolling hits", "Half-time weight", "Rapid drive"};
            case "toms" -> new String[]{"Low tom groove", "Descending fills", "Rolling toms", " tom-heavy drive"};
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

    private void openPatternEditor() {
        Stage editor = new Stage();
        editor.setTitle("JazzBox — Custom Drum Pattern");
        Label heading = new Label("CREATE A DRUM PATTERN");
        heading.setStyle("-fx-text-fill: #f4c76b; -fx-font-size: 22px; -fx-font-weight: bold;");
        Label instructions = new Label("Switch hits on or off across 16 steps. Your pattern repeats over four bars.");
        instructions.setStyle("-fx-text-fill: #a9a9b5;");

        TextField nameField = new TextField();
        nameField.setPromptText("Pattern name (e.g. Broken breakbeat)");
        nameField.setPrefWidth(300);

        String[] rowNames = {"KICK", "SNARE", "CLOSED HAT", "OPEN HAT", "LOW TOM", "CRASH"};
        int[] midiNotes = {36, 38, 42, 46, 45, 49};
        CheckBox[][] steps = new CheckBox[rowNames.length][16];
        GridPane grid = new GridPane();
        grid.setHgap(5);
        grid.setVgap(9);
        grid.add(new Label("DRUM"), 0, 0);
        for (int step = 0; step < 16; step++) {
            Label number = new Label(String.valueOf(step + 1));
            number.setStyle("-fx-text-fill: #a9a9b5; -fx-font-size: 10px;");
            grid.add(number, step + 1, 0);
        }
        for (int row = 0; row < rowNames.length; row++) {
            Label rowLabel = new Label(rowNames[row]);
            rowLabel.setMinWidth(92);
            rowLabel.setStyle("-fx-text-fill: #f4c76b; -fx-font-size: 10px; -fx-font-weight: bold;");
            grid.add(rowLabel, 0, row + 1);
            for (int step = 0; step < 16; step++) {
                CheckBox hit = new CheckBox();
                hit.setStyle("-fx-mark-color: #191920;");
                steps[row][step] = hit;
                grid.add(hit, step + 1, row + 1);
            }
        }

        Button clearButton = new Button("CLEAR");
        clearButton.setOnAction(event -> {
            for (CheckBox[] row : steps) for (CheckBox hit : row) hit.setSelected(false);
        });
        Button saveButton = new Button("SAVE PATTERN");
        saveButton.setStyle("-fx-background-color: #d69b42; -fx-text-fill: #17171d; -fx-font-weight: bold;");
        Label feedback = new Label("Saved patterns are added to the DRUM KIT pattern rotation.");
        feedback.setStyle("-fx-text-fill: #92929e; -fx-font-size: 11px;");
        saveButton.setOnAction(event -> {
            String patternName = nameField.getText() == null ? "" : nameField.getText().trim();
            if (patternName.isEmpty()) {
                feedback.setText("Give your pattern a name first.");
                return;
            }
            java.util.List<int[]> hits = new java.util.ArrayList<>();
            for (int row = 0; row < rowNames.length; row++) {
                for (int step = 0; step < 16; step++) {
                    if (steps[row][step].isSelected()) {
                        int velocity = row == 0 || row == 1 ? 108 : 76;
                        hits.add(new int[]{step, midiNotes[row], velocity, 1});
                    }
                }
            }
            if (hits.isEmpty()) {
                feedback.setText("Add at least one drum hit before saving.");
                return;
            }
            try {
                int[][] patternHits = hits.toArray(new int[0][]);
                musicEngine.addCustomPattern("drums", patternHits);
                if (mainDrumTrack != null) mainDrumTrack.addPhrase(patternName);
                persistCustomPattern(patternName, patternHits);
                feedback.setText("Saved to your custom patterns and added to the DRUM KIT.");
                editor.close();
            } catch (RuntimeException | IOException exception) {
                feedback.setText("Pattern was added for this session, but saving failed: " + exception.getMessage());
            }
        });

        HBox actions = new HBox(10, clearButton, saveButton);
        actions.setAlignment(Pos.CENTER_RIGHT);
        VBox content = new VBox(16, heading, instructions, nameField, grid, actions, feedback);
        content.setPadding(new Insets(24));
        content.setStyle("-fx-background-color: #191920;");
        Scene scene = new Scene(content, 760, 390);
        editor.setScene(scene);
        editor.setResizable(false);
        editor.show();
    }

    private Path customPatternFile() {
        return Path.of(System.getProperty("user.home"), ".jazzbox", "custom-drum-patterns.txt");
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
                    java.util.List<int[]> hits = new java.util.ArrayList<>();
                    for (String item : sections[1].split(";")) {
                        String[] values = item.split(",");
                        if (values.length != 4) continue;
                        hits.add(new int[]{Integer.parseInt(values[0]), Integer.parseInt(values[1]),
                                Integer.parseInt(values[2]), Integer.parseInt(values[3])});
                    }
                    if (name.isBlank() || hits.isEmpty()) continue;
                    musicEngine.addCustomPattern("drums", hits.toArray(new int[0][]));
                    mainDrumTrack.addPhrase(name, false);
                } catch (RuntimeException ignored) {
                    // Ignore a malformed saved line without preventing other patterns from loading.
                }
            }
        } catch (IOException exception) {
            System.err.println("Could not load custom drum patterns: " + exception.getMessage());
        }
    }

    private void persistCustomPattern(String name, int[][] hits) throws IOException {
        Path file = customPatternFile();
        Files.createDirectories(file.getParent());
        String encodedName = Base64.getEncoder().encodeToString(name.getBytes(StandardCharsets.UTF_8));
        StringBuilder line = new StringBuilder(encodedName).append('|');
        for (int i = 0; i < hits.length; i++) {
            if (i > 0) line.append(';');
            line.append(hits[i][0]).append(',').append(hits[i][1]).append(',')
                    .append(hits[i][2]).append(',').append(hits[i][3]);
        }
        Files.writeString(file, line + System.lineSeparator(), StandardCharsets.UTF_8,
                java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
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
        if (musicEngine != null) musicEngine.close();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
