# ProjectJazzBox

ProjectJazzBox is a JavaFX drum-arrangement studio. Combine ready-made drum grooves, layer percussion, or create your own step-sequenced drum patterns.

## Current features

- Drum kit as the starting part, with optional congas, bongos, timbales, cowbell & agogo, shaker & tambourine, taiko-style tom patterns, toms, and claves & woodblock.
- Built-in funk, broken-beat, breakcore-inspired, and chaotic-jazz-inspired drum patterns.
- Custom 16-step pattern editor with kick, snare, closed/open hi-hat, low tom, and crash rows.
- Saved custom patterns are added to the drum-kit pattern rotation and stored locally between app sessions.
- Independent volume, mute, solo, and remove controls for percussion layers.
- Shared tempo control (60–220 BPM), play and stop.
- Continuously looping four-bar arrangement.
- General MIDI playback through Java's built-in MIDI API; no external sample packs are required.

## MIDI notes

All sounds are sent through General MIDI percussion channel 10. The extra Taiko option uses available tom sounds as an approximation because standard General MIDI does not define a dedicated Taiko sample. Exact drum timbres depend on the synthesizer installed on the computer.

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

- `App` — JavaFX interface, percussion-layer management, tempo, transport, and custom pattern editor.
- `TrackView` — reusable percussion row with pattern, mute, solo, volume, and remove controls.
- `MusicEngine` — audio-engine interface.
- `MidiMusicEngine` — General MIDI percussion sequence generation, custom patterns, mixing controls, and loop playback.

## Design

The application is focused entirely on rhythm. Its preset grooves draw on funk, breakcore-style rhythmic density, and the unpredictable accents and fills of chaotic jazz drumming. The step editor lets the user create a 16-step phrase from individual drum hits and add it to the built-in pattern rotation.
