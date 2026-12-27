# redstone-debugger

A Minecraft mod that debugs redstone the way an IDE debugs code: set breakpoints, pause, step tick by tick and inspect every signal.

It only observes. Circuits and tick-perfect farms behave exactly as they do without the mod.

**Status:** you can set breakpoints, pause the world, run it tick by tick and see which blocks changed in which order. Signal inspection is not built yet.

## Usage

![A breakpoint paused the world, the panel lists the changes of the tick in order and the blocks carry the same numbers](docs/screenshots/breakpoint.png)

| Key | What it does |
| --- | --- |
| F6 | Sets or removes a breakpoint on the block you look at, up to 32 blocks away |
| F7 | Starts and stops the debugger |
| F8 | Runs one tick while the world is paused |
| F9 | Pauses and resumes the world |
| F10 | Opens the settings |

Change the keys in the Minecraft controls. Color, position, shown details, frame, markers and numbers are in the settings and are stored in `config/redstone-debugger.json`.

### Breakpoints

- When the block state at a breakpoint changes, the current tick finishes and the world pauses. This includes changes that are undone within the same tick and blocks moved by a piston.
- If the block changes between two ticks, for example because you pull a lever, the world pauses before the next tick.
- A breakpoint belongs to the position, not to the block. If the block is gone, aim at the small cube to remove the breakpoint.
- Breakpoints only work while the debugger is active. They are stored in `redstone-debugger.json` in the world folder. The settings can remove all of them.

### Changed blocks

- After a breakpoint or a step, every block that changed in the tick is outlined, even if it changed back. The panel lists the changes in the order in which Minecraft made them, and the numbers in the list are shown on the blocks. In small windows the list takes the place of the key hints.
- Changes outside the block state, such as hopper contents, are not shown and do not trigger breakpoints.
- Only the 512 nearest blocks are outlined and numbered, the panel counts all of them. Counts and numbers are per dimension.

### Pausing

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
