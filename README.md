# SPONGE CLIENT (Fabric, Minecraft 1.21.11)

Menu, HUD and visual quality-of-life client. Not yet compiled or tested in game.

## Build the jar
**With GitHub (nothing to install):** create a repository, upload the contents of this folder
(including the hidden `.github` folder), open the Actions tab, wait for `build`, then download
the `sponge-client` artifact.

**On your computer:** install JDK 25 and Gradle 9.9.4, then run `gradle build` in this folder.

## Install
1. Install Fabric Loader for 1.21.11.
2. Put Fabric API (1.21.11) in your `mods` folder.
3. Put `sponge-client-0.1.0.jar` (not the `-sources` one) in `mods`.

## Controls
- Right Shift: open the menu (in a world).
- Left click a module: toggle. Right click: settings and keybind.
- Drag HUD boxes while the menu is open.
- J: add a waypoint (with Waypoints enabled).

## Modules
- HUD: Watermark, Module List, Coordinates, FPS, Ping, Clock, CPS, Keystrokes, Armor, Totem Counter, Waypoints
- Visuals: Fullbright, Trails, Jump Circles, FireFly, Atmospheric Particles
- Movement: Sprint

Server rules differ. Check them before using Fullbright or any HUD mod.

## Left out
Combat automation, aim/reach changes, ESP and bots are deliberately not included.
Also not done: the floating 3D GUI, online community configs, theme music, and the other
visual modules from the original list (most need mixins).
