package be.projectjazzbox;

import be.projectjazzbox.audio.LoopStationEngine;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import javax.sound.midi.MidiUnavailableException;
import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public class App extends Application {
    private LoopStationEngine engine;
    private Stage stage;
    private ComboBox<String> instrumentPicker;
    private VBox layerList;
    private Label status;
    private Label recordStatus;
    private Slider tempo;
    private final Map<String, String[]> pads = new LinkedHashMap<>();
    private final KeyCode[] padKeys = {
            KeyCode.A, KeyCode.W, KeyCode.S, KeyCode.E,
            KeyCode.D, KeyCode.F, KeyCode.T, KeyCode.G
    };
    private Button[] padButtons = new Button[8];
    private boolean remappingKeys;
    private int padWaitingForKey = -1;
    private Label keyboardStatus;

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        try {
            engine = new LoopStationEngine();
        } catch (MidiUnavailableException e) {
            showError(e);
            return;
        }

        pads.put("Drums", new String[]{"KICK", "SNARE", "CLOSED HAT", "OPEN HAT", "RIM", "CRASH", "TOM", "CLAP"});
        pads.put("Bass", new String[]{"C", "D", "Eb", "F", "G", "Bb", "C (HIGH)", "REST"});
        pads.put("Piano", new String[]{"Cm7", "Fm7", "G7", "Bb7", "Ebmaj7", "Ab7", "Dø7", "G7 ALT"});
        pads.put("Electric Guitar", new String[]{"C5", "Eb5", "F5", "G5", "Bb5", "C6", "Eb6", "G6"});
        pads.put("Saxophone", new String[]{"C", "Eb", "F", "G", "Bb", "C (HIGH)", "D", "Eb (HIGH)"});

        Label title = new Label("JAZZBOX");
        title.setStyle("-fx-font-size: 32px; -fx-font-weight: bold; -fx-text-fill: #f4c76b;");
        Label subtitle = new Label("LOOP STATION // PLAY. RECORD. LAYER.");
        subtitle.setStyle("-fx-text-fill: #a9a9b5; -fx-font-size: 11px; -fx-letter-spacing: 2px;");

        instrumentPicker = new ComboBox<>();
        instrumentPicker.getItems().addAll("Drums", "Bass", "Piano", "Electric Guitar", "Saxophone");
        instrumentPicker.setValue("Drums");
        instrumentPicker.setOnAction(e -> buildPads());

        tempo = new Slider(70, 160, 110);
        tempo.setShowTickLabels(true);
        tempo.setMajorTickUnit(30);
        tempo.valueProperty().addListener((o, old, value) -> engine.setTempo(value.intValue()));
        Label bpm = new Label("110 BPM");
        bpm.setStyle("-fx-text-fill: #f4c76b;");
        tempo.valueProperty().addListener((o, old, value) -> bpm.setText(value.intValue() + " BPM"));
        HBox tempoRow = new HBox(12, new Label("TEMPO"), tempo, bpm);
        tempoRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(tempo, Priority.ALWAYS);
        tempoRow.setStyle("-fx-text-fill: white;");

        Label padTitle = new Label("PLAY PADS");
        padTitle.setStyle("-fx-text-fill: #f4c76b; -fx-font-weight: bold;");
        GridPane padGrid = new GridPane();
        padGrid.setHgap(10);
        padGrid.setVgap(10);
        padGrid.setPadding(new Insets(8, 0, 8, 0));
        padGrid.setId("padGrid");
        buildPadsInto(padGrid);

        Button mapKeys = button("⌨  REMAP KEYS", "#343440", "#ffffff");
        mapKeys.setOnAction(e -> {
            remappingKeys = !remappingKeys;
            padWaitingForKey = -1;
            keyboardStatus.setText(remappingKeys
                    ? "KEY MAPPING: click a pad, then press the keyboard key you want to assign."
                    : "Keyboard ready: A W S E D F T G trigger pads 1–8.");
        });
        keyboardStatus = new Label("Keyboard ready: A W S E D F T G trigger pads 1–8.");
        keyboardStatus.setStyle("-fx-text-fill: #a9a9b5; -fx-font-size: 11px;");
        HBox keyboardControls = new HBox(12, mapKeys, keyboardStatus);
        keyboardControls.setAlignment(Pos.CENTER_LEFT);

        Button record = button("●  RECORD TAKE", "#9e4545", "#ffffff");
        record.setOnAction(e -> {
            String selected = instrumentPicker.getValue();
            engine.startRecording(selected);
            recordStatus.setText("RECORDING " + selected.toUpperCase() + " — tap the pads, then stop the take.");
            status.setText("This take replaces the previous " + selected + " layer.");
            refreshLayers();
        });
        Button stopTake = button("■  STOP TAKE", "#454553", "#ffffff");
        stopTake.setOnAction(e -> {
            engine.stopRecording();
            recordStatus.setText("TAKE SAVED TO SESSION");
            refreshLayers();
        });
        HBox recordControls = new HBox(10, record, stopTake);
        recordControls.setAlignment(Pos.CENTER_LEFT);

        Button play = button("▶  PLAY ALL LAYERS", "#d69b42", "#17171d");
        play.setOnAction(e -> {
            engine.play();
            recordStatus.setText("PLAYING ALL RECORDED LAYERS");
        });
        Button stop = button("■  STOP", "#454553", "#ffffff");
        stop.setOnAction(e -> {
            engine.stop();
            recordStatus.setText("STOPPED");
        });
        Button save = button("SAVE SESSION", "#343440", "#ffffff");
        save.setOnAction(e -> saveSession());
        Button load = button("LOAD SESSION", "#343440", "#ffffff");
        load.setOnAction(e -> loadSession());
        HBox transport = new HBox(10, play, stop, save, load);
        transport.setAlignment(Pos.CENTER_LEFT);

        Label layersTitle = new Label("RECORDED LAYERS");
        layersTitle.setStyle("-fx-text-fill: #f4c76b; -fx-font-weight: bold;");
        layerList = new VBox(8);
        refreshLayers();

        recordStatus = new Label("Choose an instrument, record a take, then layer another instrument over it.");
        recordStatus.setStyle("-fx-text-fill: #d7d7df; -fx-font-size: 11px;");
        status = new Label("Each take loops over four bars. Recording a new take replaces that instrument's old layer.");
        status.setStyle("-fx-text-fill: #92929e; -fx-font-size: 11px;");
        VBox root = new VBox(15, title, subtitle, tempoRow, new Separator(),
                padTitle, padGrid, keyboardControls, recordControls, new Separator(), layersTitle, layerList,
                transport, recordStatus, status);
        root.setPadding(new Insets(24));
        root.setStyle("-fx-background-color: #191920;");
        root.setFillWidth(true);
        Scene scene = new Scene(root, 780, 760);
        stage.setTitle("JazzBox — Loop Station Prototype");
        stage.setMinWidth(700);
        stage.setMinHeight(680);
        scene.addEventFilter(KeyEvent.KEY_PRESSED, this::handleKeyboard);
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> engine.close());
        stage.show();
    }

    private void buildPads() {
        GridPane grid = (GridPane) stage.getScene().lookup("#padGrid");
        if (grid != null) buildPadsInto(grid);
    }

    private void buildPadsInto(GridPane grid) {
        grid.getChildren().clear();
        grid.getColumnConstraints().clear();
        String instrument = instrumentPicker == null ? "Drums" : instrumentPicker.getValue();
        int[][] drumNotes = {{36},{38},{42},{46},{37},{49},{45},{39}};
        int[] scale = {48,50,51,53,55,58,60,63};
        int[][] pianoChords = {{48,51,55,58},{53,56,60,63},{55,59,62,65},{58,62,65,68},
                {63,67,70,74},{56,60,63,67},{62,65,68,72},{55,59,62,66}};
        padButtons = new Button[8];
        for (int i = 0; i < 8; i++) {
            final int index = i;
            int[] notes;
            if (instrument.equals("Drums")) notes = drumNotes[i];
            else if (instrument.equals("Piano")) notes = pianoChords[i];
            else if (instrument.equals("Electric Guitar")) notes = new int[]{scale[i], scale[i] + 7};
            else if (instrument.equals("Bass")) notes = new int[]{scale[i] - 12};
            else notes = new int[]{scale[i] + 12};
            Button pad = new Button(padLabel(instrument, i));
            pad.setMaxWidth(Double.MAX_VALUE);
            pad.setPrefHeight(76);
            pad.setStyle("-fx-background-color: #30303b; -fx-text-fill: #f4c76b; "
                    + "-fx-font-size: 12px; -fx-font-weight: bold; -fx-background-radius: 8;");
            pad.setOnAction(e -> {
                if (remappingKeys) {
                    padWaitingForKey = index;
                    keyboardStatus.setText("Press a key to assign to " + pads.get(instrument)[index] + ".");
                } else {
                    engine.playPad(instrument, notes);
                }
            });
            padButtons[i] = pad;
            grid.add(pad, i % 4, i / 4);
            GridPane.setHgrow(pad, Priority.ALWAYS);
            GridPane.setVgrow(pad, Priority.ALWAYS);
        }
        for (int i = 0; i < 4; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(25);
            grid.getColumnConstraints().add(column);
        }
    }


    private String padLabel(String instrument, int index) {
        return pads.get(instrument)[index] + "  [" + padKeys[index].getName() + "]";
    }

    private void handleKeyboard(KeyEvent event) {
        KeyCode code = event.getCode();
        if (code == KeyCode.ESCAPE && remappingKeys) {
            remappingKeys = false;
            padWaitingForKey = -1;
            keyboardStatus.setText("Keyboard ready.");
            event.consume();
            return;
        }

        if (remappingKeys && padWaitingForKey >= 0) {
            if (code != KeyCode.ESCAPE && code != KeyCode.UNDEFINED) {
                for (int i = 0; i < padKeys.length; i++) {
                    if (i != padWaitingForKey && padKeys[i] == code) {
                        padKeys[i] = padKeys[padWaitingForKey];
                        break;
                    }
                }
                padKeys[padWaitingForKey] = code;
                refreshPadLabels();
                keyboardStatus.setText("Pad " + (padWaitingForKey + 1) + " assigned to " + code.getName()
                        + ". Click another pad to remap it, or turn off REMAP KEYS.");
                padWaitingForKey = -1;
            }
            event.consume();
            return;
        }

        if (!remappingKeys) {
            for (int i = 0; i < padKeys.length; i++) {
                if (padKeys[i] == code) {
                    String instrument = instrumentPicker.getValue();
                    engine.playPad(instrument, notesFor(instrument)[i]);
                    event.consume();
                    return;
                }
            }
        }
    }

    private void refreshPadLabels() {
        String instrument = instrumentPicker.getValue();
        for (int i = 0; i < padButtons.length; i++) {
            if (padButtons[i] != null) padButtons[i].setText(padLabel(instrument, i));
        }
    }

    private int[][] notesFor(String instrument) {
        int[][] drumNotes = {{36},{38},{42},{46},{37},{49},{45},{39}};
        int[] scale = {48,50,51,53,55,58,60,63};
        int[][] pianoChords = {{48,51,55,58},{53,56,60,63},{55,59,62,65},{58,62,65,68},
                {63,67,70,74},{56,60,63,67},{62,65,68,72},{55,59,62,66}};
        int[][] result = new int[8][];
        for (int i = 0; i < 8; i++) {
            if (instrument.equals("Drums")) result[i] = drumNotes[i];
            else if (instrument.equals("Piano")) result[i] = pianoChords[i];
            else if (instrument.equals("Electric Guitar")) result[i] = new int[]{scale[i], scale[i] + 7};
            else if (instrument.equals("Bass")) result[i] = new int[]{scale[i] - 12};
            else result[i] = new int[]{scale[i] + 12};
        }
        return result;
    }

    private void refreshLayers() {
        if (layerList == null) return;
        layerList.getChildren().clear();
        Set<String> recorded = engine.getRecordedInstruments();
        if (recorded.isEmpty()) {
            Label empty = new Label("No takes recorded yet.");
            empty.setStyle("-fx-text-fill: #92929e;");
            layerList.getChildren().add(empty);
            return;
        }
        for (String instrument : recorded) {
            Label name = new Label(instrument.toUpperCase());
            name.setMinWidth(145);
            name.setStyle("-fx-text-fill: white; -fx-font-weight: bold;");
            CheckBox mute = new CheckBox("MUTE");
            mute.setStyle("-fx-text-fill: #c9c9d2;");
            mute.setOnAction(e -> engine.setMuted(instrument, mute.isSelected()));
            Button clear = button("CLEAR", "#454553", "#ffffff");
            clear.setOnAction(e -> { engine.clearTrack(instrument); refreshLayers(); });
            HBox row = new HBox(12, name, mute, clear);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(8));
            row.setStyle("-fx-background-color: #262630; -fx-background-radius: 6;");
            layerList.getChildren().add(row);
        }
    }

    private void saveSession() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save JazzBox Session");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("JazzBox Session", "*.jazzbox"));
        File file = chooser.showSaveDialog(stage);
        if (file == null) return;
        try {
            engine.save(file.toPath());
            status.setText("Saved session: " + file.getName());
        } catch (IOException e) {
            status.setText("Could not save: " + e.getMessage());
        }
    }

    private void loadSession() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Load JazzBox Session");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("JazzBox Session", "*.jazzbox"));
        File file = chooser.showOpenDialog(stage);
        if (file == null) return;
        try {
            engine.load(file.toPath());
            tempo.setValue(engine.getTempo());
            refreshLayers();
            status.setText("Loaded session: " + file.getName());
        } catch (IOException | RuntimeException e) {
            status.setText("Could not load: " + e.getMessage());
        }
    }

    private static Button button(String text, String background, String foreground) {
        Button button = new Button(text);
        button.setStyle("-fx-background-color: " + background + "; -fx-text-fill: " + foreground
                + "; -fx-font-weight: bold; -fx-padding: 11 14 11 14; -fx-background-radius: 6;");
        return button;
    }

    private void showError(MidiUnavailableException e) {
        Label message = new Label("JazzBox couldn't initialise MIDI audio: " + e.getMessage());
        message.setWrapText(true);
        VBox root = new VBox(12, new Label("AUDIO UNAVAILABLE"), message);
        root.setPadding(new Insets(24));
        stage.setScene(new Scene(root, 440, 180));
        stage.show();
    }

    @Override
    public void stop() { if (engine != null) engine.close(); }

    public static void main(String[] args) { launch(args); }
}
