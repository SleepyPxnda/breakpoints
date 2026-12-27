# redstone-debugger

A Minecraft mod that debugs redstone the way an IDE debugs code: set breakpoints, pause, step tick by tick and inspect every signal.

It only observes. Circuits and tick-perfect farms behave exactly as they do without the mod.

**Status:** early scaffold. The mod loads, the debugger itself is not built yet.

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
