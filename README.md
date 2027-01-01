# Spiral Client (Fabric, Minecraft 1.21.11)

Menu, HUD and visual quality-of-life client. Not yet tested in game.

## Build the jar
**With GitHub (nothing to install):** create a repository, upload the contents of this folder
(including the hidden `.github` folder), open the Actions tab, wait for `build`, then download
the `spiral-client` artifact.

**On your computer:** install JDK 25 and Gradle 9.9.4, then run `gradle build` in this folder.

## Install
1. Install Fabric Loader for 1.21.11.
2. Put Fabric API (1.21.11) in your `mods` folder.
3. Put `spiral-client-0.7.0.jar` (not the `-sources` one) in `mods`.

## Controls
- Right Shift: open the menu (in a world).
- Pick a category around the logo. Left click a module: toggle. Right click: settings and keybind.
- Type to search. Color themes are in the Theme category.
- Drag HUD boxes while the menu is open.
- J: add a waypoint (with Waypoints enabled).
- Hold C: zoom.

## Modules
- HUD: Watermark, Module List, Coordinates, FPS, Ping, Clock, CPS, Keystrokes, Armor, Totem Counter, Waypoints, Speed Meter, Potion Effects, Durability Warning, Session Time, Day Counter, Memory
- Visuals: Fullbright, Trails, Jump Circles, FireFly, Atmospheric Particles, Zoom, Custom Crosshair, Clear Weather
- PvP: Attack Cooldown, PvP Items, Cooldowns, Low Health, Combo and Reach
- Also: Direction, Server Address, No Hurt Shake, Toggle Sneak
- Movement: Sprint, Auto Walk

Server rules differ. Check them before using Fullbright or any HUD mod.

## Left out
Combat automation, aim/reach changes, ESP and bots are deliberately not included.
Also not done: the floating 3D GUI, online community configs, theme music, and the other
visual modules from the original list (most need mixins).
