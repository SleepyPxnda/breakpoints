# redstone-debugger

A Minecraft mod that debugs redstone the way an IDE debugs code: set breakpoints, pause, step tick by tick and inspect every signal.

It only observes. Circuits and tick-perfect farms behave exactly as they do without the mod.

**Status:** you can pause the world, run it tick by tick and see which blocks changed. Breakpoints and signal inspection are not built yet.

## Usage

![The world is paused, the panel shows the tick and the changed blocks are outlined](docs/screenshots/paused.png)

| Key | What it does |
| --- | --- |
| F7 | Starts and stops the debugger |
| F8 | Runs one tick while the world is paused |
| F9 | Pauses and resumes the world |
| F10 | Opens the settings |

Change the keys in the Minecraft controls. Color, position, shown details, frame and markers are in the settings and are stored in `config/redstone-debugger.json`.

- After a step, every block whose state differs from before the tick is outlined. Changes outside the block state, such as hopper contents, are not shown. Only the 512 nearest blocks are outlined, the panel counts all of them.
- Pressing a button or placing a block while the world is paused changes the outcome. The panel then shows a warning until you resume.
- Stopping the debugger resumes the world, unless it was already frozen by `/tick freeze` before you started it and has stayed frozen since.

## Requirements

- Minecraft 26.3 (singleplayer)
- Fabric Loader 0.20.1 or newer and Fabric API
- Java 25

## Development

| Command | What it does |
| --- | --- |
| `./gradlew build` | Compiles the mod and runs the server game tests |
| `./gradlew runClient` | Starts Minecraft with the mod |
| `./gradlew runClientGameTest` | Starts Minecraft, runs the client game tests and takes screenshots |

The mod jar is written to `build/libs/`.

## Credits

The mod bundles the [Geist](https://github.com/vercel/geist-font) fonts under the SIL Open Font License. The license text is in the jar at `licenses/geist-font-OFL.txt`.
