# Glitch Coordinates

Want to show someone your base without giving away the coords? Press **F7** until you see **On**. When the mod spots coordinates in text like F3 or chat, it swaps the numbers for flickering digits.

**F7** cycles through three modes.

- **Auto** starts with the game. On Windows, it watches for Discord screen shares and OBS recording or streaming.
- **On** keeps your coords scrambled even if you don't use OBS or Discord.
- **Off** shows the real numbers again.

**Before you go live**, check your recording preview. Auto can miss the first few frames, and some custom HUDs draw text the mod can't read. If you type coords into chat and send them, other players still get the real numbers. Your logs keep them too.

### What Auto reads

Auto checks which apps are running and reads the local OBS and Discord logs for start and stop events. Nothing gets uploaded. You can turn either detector off in Mod Menu. Switching to **On** or **Off** stops those checks altogether.

## Installation

[Download coordglitch-1.3.0+26.3.jar](https://github.com/why-sky17/Glitch-Coordinates/releases/latest) for **Minecraft Java 26.3**. You'll need Java 25, Fabric Loader 0.19.0 or newer and Fabric API for 26.3. Mod Menu is optional.

Drop the JAR into your `mods` folder and restart Minecraft. If you're updating, take out the old JAR first.

## Building from source

Set `JAVA_HOME` to your JDK 25 folder and use Python 3.10 or newer. Launch Minecraft 26.3 with Fabric Loader 0.19.5 once in the Modrinth App so the build can find the game libraries.

From the repo folder, run this with the paths to your own files. On Windows, the Modrinth `meta` folder is usually at `%APPDATA%/ModrinthApp/meta`. You'll need the Mod Menu JAR here because the build compiles the settings screen integration.

```sh
python build.py "path/to/ModrinthApp/meta" "path/to/fabric-api-0.169.0+26.3.jar" "path/to/modmenu-21.0.1.jar"
```

The build runs 130 tests for coordinate matching, text effects and stream detection. It also loads Minecraft's font class through Fabric to check that both text hooks work. Once the checks pass, you'll find the JAR in `out/`.

[MIT license](LICENSE)
