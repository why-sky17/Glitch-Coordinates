# Glitch Coordinates

Replace detected coordinates in rendered text with animated digits.

## Install

Use Minecraft Java **26.3** with Fabric Loader 0.19.0 or newer, Java 25 and Fabric API for 26.3. Mod Menu is optional for configuration.

Download [`coordglitch-1.3.0+26.3.jar`](https://github.com/why-sky17/Glitch-Coordinates/releases/latest) and place it in your client-side `mods` folder. Remove any older copy and restart the game.

## Use

Press **F7** to cycle Auto, On and Off. Use **On** before showing a private location. Check your capture before going live. Detection can miss formats, custom renderers and the first frames of a recording. The mask only changes rendered text. Chat messages, logs and server data keep their original values.

### Local detection

Auto is the startup mode. On Windows it checks running process names and reads local Discord and OBS logs for screen share, recording and streaming events. It works without a browser extension or companion app. No log data is uploaded. Switch to a manual mode to stop polling or disable both detectors in Mod Menu. Manual mode works independently of OBS and Discord.

## Build and check

Use Python 3.10+ and set `JAVA_HOME` to a JDK 25 installation. Launch Minecraft 26.3 with Fabric Loader 0.19.5 in Modrinth App once. Replace the paths below with your local copies. On Windows the metadata directory is usually `%APPDATA%/ModrinthApp/meta`. Mod Menu is required to compile the optional integration.

```sh
python build.py "path/to/ModrinthApp/meta" "path/to/fabric-api-0.169.0+26.3.jar" "path/to/modmenu-21.0.1.jar"
```

The build writes to `out/`. Checks cover 130 coordinate, rendering and detection cases and two Fabric font mixin handlers. This build has not been tested in-game.

## License

[MIT](LICENSE)
