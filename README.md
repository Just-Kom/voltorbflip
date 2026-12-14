Voltorb Flip Solver
===================

A NeoForge 1.21.1 client overlay for Cobblemon MiniGames 4.4.0. In singleplayer, while the Voltorb Flip screen is open, it reads the active integrated-server session through VoltorbFlipController -> VoltorbFlipSession -> VoltorbFlipGame.getValues() and tints all 25 board cells. Green means a numbered tile (1-3); red means a Voltorb (0). It is intended to update automatically as the game changes boards.

Build with JDK 21 and Gradle 8.8+. The exact Cobblemon MiniGames 4.4.0 JAR is required in libs/ for compilation. The CI workflow downloads the dependency and publishes a build artifact.

Install build/libs/voltorbflipsolver-1.1.0.jar alongside Cobblemon MiniGames in your NeoForge 1.21.1 mods folder.

The overlay currently assumes the game's centered 256x192 logical viewport; verify alignment in-game and adjust if the UI scale or mod screen layout differs.
