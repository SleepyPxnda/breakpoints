# Breakpoints

Fabric mod for Minecraft 26.3, singleplayer only. Debugs redstone like an IDE debugs code: breakpoints, pause, tick steps, tracing changes to their cause.

## Hard rules

- **Observe only.** The mod never changes block states, update order, delays, scheduled ticks or random values. Mixins read and record; they never cancel, redirect or reorder vanilla code.
- **Pausing uses the vanilla tick freeze.** While paused, the whole world stands still, including items, hoppers and mobs. Only players and what they ride keep moving.
- **One step is one full vanilla tick.** A breakpoint lets the current tick finish, then pauses. Never stop in the middle of a tick.
- **Proof of neutrality.** Every feature that touches the tick has a game test showing that a tick-perfect circuit runs identically with and without the debugger.
- **Debug mode is always visible** on screen while it is active, and its display is customizable.

## Commands

Requires Java 25.

- `./gradlew build` — compile with all warnings as errors, run the server game tests
- `./gradlew runClient` — start Minecraft with the mod
- `./gradlew runClientGameTest` — start Minecraft, run the client game tests, take screenshots (needs a display)

CI only compiles and packages the mod. It never starts Minecraft, so run the game tests locally before opening a PR. A tag `v<version>` builds the jar and publishes it as a GitHub release.

## Structure

- `src/main` — logic that runs on the integrated server
- `src/client` — rendering, input, settings
- `src/gametest` — server and client game tests

Code in `src/main` never imports from `src/client`.

## Conventions

1. All code, commits and docs are English. Text shown in the game comes from language files in English only.
2. No comments in code and no `@SuppressWarnings`, except `UnstableApiUsage` in client game tests.
3. The look follows the cloudypanda design system: dark, one accent (redstone red by default), layers and 1px lines, no shadows, no gradients. The steps of a story have fixed colors by cause: blue start, red signal, violet delay, teal movement. Apart from the accent, use them for nothing else.
4. Minecraft names come from Mojang's official mappings.
