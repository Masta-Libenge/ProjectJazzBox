# ProjectJazzBox

ProjectJazzBox is a JavaFX desktop loop-station prototype. Play instrument pads, record a four-bar take, switch instruments, and layer performances into a jazz-funk loop.

## Loop-station prototype

- On-screen 8-pad instrument interface for drums, bass, piano, electric guitar and saxophone.
- Record a live pad performance as a four-bar MIDI loop.
- Record separate instrument layers; a new take replaces the previous take for that instrument.
- Play all recorded layers together in sync.
- Shared tempo control (70–160 BPM).
- Mute or clear individual recorded layers.
- Save and load sessions as `.jazzbox` files.
- General MIDI playback through Java's built-in MIDI API; no external sample packs required.

This is an intentionally small loop-station experiment, not a full DAW: it focuses on performing and layering short loops rather than arranging clips on a timeline or editing individual notes.

## Requirements

- JDK 21
- Maven
- A working MIDI synthesizer/audio device provided by the operating system

## Run

From the project directory:

```bash
mvn clean javafx:run
```

If your operating system does not provide a usable MIDI synthesizer, playback may fail to initialise. The application displays an audio error instead of silently pretending playback started.

## Project structure

- `App` — JavaFX pad interface, recording controls, layer list and session file dialogs.
- `LoopStationEngine` — live MIDI pad playback, four-bar recording, synchronized looping, mixing and save/load.
- `MidiMusicEngine` — the earlier preset-pattern arrangement prototype, retained on the `feature/playable-jazzbox` branch for comparison.

## Design

The prototype separates the JavaFX interface from MIDI playback and recording. MIDI note events are stored per instrument and replayed against a shared tempo and loop length. Session files store the tempo and note events, so the project can be reopened without audio recordings or external assets.
