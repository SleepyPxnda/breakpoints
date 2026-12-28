<img src="src/client/resources/assets/breakpoints/icon.png" alt="" width="72">

# Breakpoints

A Minecraft mod that debugs redstone the way an IDE debugs code: set breakpoints, pause, step tick by tick and trace every change back to its cause.

It only observes. Circuits and tick-perfect farms behave exactly as they do without the mod.

## Usage

![A breakpoint paused the world, the panel tells how it happened and the same steps are numbered and connected in the world](docs/screenshots/breakpoint.png)

| Key | What it does |
| --- | --- |
| F6 | Sets or removes a breakpoint on the block you look at, up to 32 blocks away |
| F7 | Opens Breakpoints in edit mode and closes it |
| B | Starts and stops evaluating |
| F8 | Runs one tick while the world is paused |
| F9 | Pauses and resumes the world while evaluating |
| F10 | Opens the settings |
| ← → | Go back and forth through the steps that led to the breakpoint |
| H | Opens the history while the world is paused |
| K | Opens and closes the list of breakpoints |

### Edit and evaluate

![In edit mode the panel says Edit, the frame is gray and the breakpoint is shown on the block](docs/screenshots/edit.png)

- **Edit** is for building. You see, set and remove breakpoints, but nothing is recorded and nothing pauses the world.
- **Evaluate** records changes and pauses at breakpoints. Every start begins with an empty history.
- Stopping with B discards the recording and returns to edit mode. F7 ends both at once.

### Keys and settings

Change the keys in the Minecraft controls. Color, position, shown details, frame, markers, numbers and history length are in the settings and are stored in `config/breakpoints.json`.

The mod used to be called `redstone-debugger`. Settings, changed keys and breakpoints from that version are taken over. Remove its jar from the `mods` folder, both cannot run together.

### Breakpoints

- When the block state at a breakpoint changes, the current tick finishes and the world pauses. This includes changes that are undone within the same tick and blocks moved by a piston.
- If the block changes between two ticks, for example because you pull a lever, the world pauses before the next tick.
- A breakpoint belongs to the position, not to the block. If the block is gone, aim at the small cube to remove the breakpoint.
- Breakpoints only pause the world while evaluating. They are stored in `breakpoints.json` in the world folder.

### List of breakpoints

![The list shows every breakpoint with its block, position and dimension, two of them are turned off](docs/screenshots/list.png)

- K lists all breakpoints of the world, including those in other dimensions, even while Breakpoints is closed. The settings open it, too.
- Clear the checkbox to turn a breakpoint off. It no longer pauses the world until you turn it on again, its changes are still recorded, and its cube in the world is gray.
- "Remove" and "Remove all" take effect immediately.
- The list shows the block that is at the position now. If that area is not loaded, it shows the last known block.

### How it happened

- When a breakpoint pauses the world, the panel tells the story from the first cause to the breakpoint: which block did what, why, and how many ticks after the start (`+2`). Neighboring blocks of the same kind that switch in the same tick, such as redstone wire, form one step.
- Every step has a color that shows why it happened, in the panel, in the world and in the history:

  | Color | Meaning |
  | --- | --- |
  | Blue | Start: a player, a command or the game itself |
  | Red | Signal: triggered by a neighboring block |
  | Violet | Delay: happened a number of ticks after its cause |
  | Teal | Movement: a piston moved something |

- The same steps are numbered and connected by arrows in the world. Steps after the selected one are gray. The arrow keys move through them. This only changes the display, the world is not rewound.
- After a single step the story ends at the last change of that tick. All other blocks that changed in the tick are outlined in gray.
- A comparator that only changes its signal strength is part of the story, too. Other changes outside the block state, such as hopper contents, are not shown and do not trigger breakpoints. If they lead to a change, the block they came from is named as the cause.

### History

![The history lists all recorded changes with their cause below a timeline](docs/screenshots/history.png)

- While evaluating, the mod records every change of a block state together with its cause, including changes between ticks and during a pause.
- The history shows the chain to the breakpoint or everything that was recorded. Select any change to trace that one back instead.
- The settings define how long changes are kept: 100, 200 or 1000 ticks, and at most 50,000 changes. If a cause is older, the story says so.

### Pausing

- Pressing a button or placing a block while the world is paused changes the outcome. The panel then shows a warning until you resume.
- Stopping the evaluation resumes the world, unless it was already frozen by `/tick freeze` before you started and has stayed frozen since.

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

### Release

1. Set `version` in `gradle.properties` and merge it.
2. Run the game tests locally, CI does not run them.
3. Tag the merged commit with `v` and the same version, for example `v0.1.0`, and push the tag.

The release workflow builds the jar and publishes it as a GitHub release. It fails if the tag and the version differ.

## License

The mod is available under the [MIT License](LICENSE). The bundled fonts have their own license, see below.

## Credits

The mod bundles the [Geist](https://github.com/vercel/geist-font) fonts under the SIL Open Font License. The license text is in the jar at `licenses/geist-font-OFL.txt`.
