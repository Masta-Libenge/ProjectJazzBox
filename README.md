# ProjectJazzBox

ProjectJazzBox is a JavaFX desktop music-arrangement tool inspired by the pick-up-and-play feel of Incredibox. Build an energetic jazz-funk session by combining ready-made parts for drums, bass and piano by default, with optional saxophone, trumpet, trombone, djembe, African drums and electric guitar.

## Current features

- Three starter instrument tracks (drums, bass and piano). Optional parts include saxophone, trumpet, trombone, djembe, African drums and electric guitar.
- Add and remove optional instruments without deleting their sound engine support.
- Four selectable, multi-bar patterns per instrument, including funk, broken-beat, walking, comping, brass and percussion variations.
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

The four-bar patterns are generated as MIDI phrases in code. The starter parts share a C-minor/blues-oriented jazz-funk palette, with changing bass roots, chord colours and melodic movement across the bars. Optional brass parts add trumpet and trombone phrases; djembe and African drum parts use built-in General MIDI percussion-style patches as approximations because standard MIDI sound banks do not provide a dedicated djembe patch. Each instrument offers four distinct rhythmic or melodic approaches. The arrangement loops continuously until Stop is pressed.
