# ProjectJazzBox

ProjectJazzBox is a JavaFX drum-arrangement studio. Build a layered, high-energy groove by combining ready-made four-bar patterns from a drum kit and a collection of drum and percussion parts.

## Current features

- Drum kit as the starting part.
- Optional congas, bongos, timbales, cowbell & agogo, shaker & tambourine, taiko, toms, and claves & woodblock.
- Four selectable multi-bar patterns per percussion part.
- Independent volume, mute, solo, and remove controls for every layer.
- Shared tempo control (60–200 BPM), play and stop.
- Continuously looping four-bar arrangement.
- General MIDI playback through Java's built-in MIDI API; no external sample packs are required.

## Sound-bank note

General MIDI sound banks vary between computers. Some percussion colours (such as congas, bongos, shaker, and tambourine) do not have consistent dedicated melodic patches in the standard General MIDI instrument list. JazzBox uses nearby built-in percussion-style patches as approximations for those layers. The main drum kit uses standard General MIDI percussion notes. The exact sound therefore depends on the synthesizer installed on the computer.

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

- `App` — JavaFX interface, percussion-layer management, tempo and transport controls.
- `TrackView` — reusable percussion row with pattern, mute, solo, volume and remove controls.
- `MusicEngine` — audio-engine interface.
- `MidiMusicEngine` — General MIDI percussion sequence generation, mixing controls and loop playback.

## Design

The application is focused entirely on rhythm. Each percussion layer has four distinct four-bar patterns that can be combined, muted, soloed, and mixed independently. The MIDI engine uses separate channels for each layer so the controls can work independently. Later, custom patterns supplied by the project author can be added to the pattern library.
