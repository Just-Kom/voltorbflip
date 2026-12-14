Voltorb Flip Solver 1.1.0
==========================

A NeoForge 1.21.1 client-side helper for Cobblemon MiniGames 4.4.0.

Features
--------
- Reads the active singleplayer Voltorb Flip session and displays all 25 hidden values.
- Auto-Flip selects only unflipped tiles containing 2 and/or 3.
- Auto-Flip uses the minigame's own SELECT_CARD action rather than screen coordinates.
- Press O by default to start or stop Auto-Flip while the Voltorb Flip screen is open.
- Client configuration controls the overlay, Auto-Flip availability, target values, and delay.

Configuration
-------------
Open the Mods screen, select Voltorb Flip Solver, and open Config. Settings are stored in the normal NeoForge client config file. Mod Menu (NeoForge Edition) can also expose the registered TOML config.

Default key
-----------
O: Toggle Auto-Flip.

Build
-----
Build with JDK 21 and Gradle 8.8+. The exact Cobblemon MiniGames 4.4.0 JAR is required in libs/ for compilation. The CI workflow downloads the dependency and publishes a build artifact.

Install build/libs/voltorbflipsolver-1.1.0.jar alongside Cobblemon MiniGames in your NeoForge 1.21.1 mods folder.

Auto-Flip is designed for singleplayer because the solver reads the integrated server's hidden board values.

The Auto-Flip toggle is a client key mapping and can be changed in Controls.
