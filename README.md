# DrumBox

DrumBox is a JavaFX rhythm-arrangement studio for building layered drum grooves and creating original percussion patterns.

## Groove Studio

- Build a four-bar groove from the drum kit and optional percussion layers.
- Choose funk, broken-beat, breakcore-inspired, and chaotic-jazz-inspired patterns.
- Add congas, bongos, timbales, cowbell & agogo, shaker & tambourine, taiko-style toms, toms, and claves & woodblock.
- Adjust each layer's volume, mute or solo it, change its pattern, or remove it.
- Set tempo from 60–220 BPM.
- Play and pause the arrangement with one toggle.

## Pattern Lab

- Record a live four-bar drum take by tapping your mapped keyboard keys or the on-screen drum pads.
- Save the recorded take as a named pattern in the Groove Studio drum-kit pattern list.
- Remap the six drum keys and hear each sound as you play it.
- Save named patterns into the Groove Studio's drum-kit pattern list.
- Delete custom patterns you no longer want.
- Custom patterns are saved locally and reloaded when the app starts.

## Keyboard controls

The Pattern Lab starts with these drum keys:

| Key | Drum |
|---|---|
| A | Kick |
| S | Snare |
| D | Closed hi-hat |
| F | Open hi-hat |
| G | Low tom |
| H | Crash |

Start recording, then tap the mapped keys to capture a four-bar take. Click a key label in Pattern Lab, then press another key to remap it. Press Escape to cancel remapping.

## Audio

All arrangement sounds use General MIDI percussion channel 10 through Java's built-in MIDI API. The Taiko option uses available tom sounds as an approximation because General MIDI does not define a dedicated Taiko sample. Exact timbres depend on the synthesizer installed on the computer.

## Requirements

- JDK 21
- Maven
- A working MIDI synthesizer/audio device provided by the operating system

## Run

From the project directory:

```bash
mvn clean javafx:run
```

Custom patterns are stored in ~/.jazzbox/custom-drum-patterns.txt to preserve patterns created with the earlier JazzBox version.

## Project structure

- App — JavaFX interface, groove studio, instrument picker, Pattern Lab, keyboard mapping, and custom pattern library.
- TrackView — reusable percussion row with pattern, mute, solo, volume, and remove controls.
- MusicEngine — audio-engine interface.
- MidiMusicEngine — General MIDI drum sequence generation, pattern management, live four-bar take recording, keyboard preview, mixing controls, and playback.
- drumbox.css — application theme.
