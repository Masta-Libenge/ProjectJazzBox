# ProjectJazzBox

ProjectJazzBox is a JavaFX desktop music-arrangement tool inspired by the pick-up-and-play feel of Incredibox. Build an energetic jazz-funk session by combining ready-made parts for drums, bass, piano, saxophone and electric guitar.

## Current features

- Four starter instrument tracks, with electric guitar and saxophone available to add to the session.
- Add and remove optional instruments without deleting their sound engine support.
- Three selectable patterns for each instrument.
- Independent volume sliders, mute and solo controls.
- A shared tempo control (60–200 BPM).
- Play and stop controls.
- A looping four-bar arrangement.
- General MIDI playback through Java's built-in MIDI API. No external sample packs are required.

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

- `App` — JavaFX application, instrument management and transport/tempo controls.
- `TrackView` — reusable instrument row with pattern, mute, solo, volume and remove controls.
- `MusicEngine` — audio-engine interface used by the UI.
- `MidiMusicEngine` — General MIDI sequence generation, track mixing controls and loop playback.

## Design

The JavaFX interface depends on the `MusicEngine` interface rather than MIDI implementation details. This keeps the UI separate from the audio layer and makes it possible to replace or extend the playback implementation later.

The starter patterns are generated as MIDI notes in code. The arrangement uses four bars and loops continuously until Stop is pressed.
