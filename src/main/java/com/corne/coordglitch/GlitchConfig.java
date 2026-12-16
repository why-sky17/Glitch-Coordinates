package com.corne.coordglitch;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.fabricmc.loader.api.FabricLoader;

/**
 * {@code config/coordglitch.json}. Only detection settings live here - the Auto / On / Off
 * mode is deliberately not saved, so every launch starts in Auto and a forgotten "Off" can
 * never carry into the next stream.
 */
public final class GlitchConfig {

	/** Master switch (Mod Menu). Off = never glitch and don't detect; F7 switches it back on. */
	public boolean enabled = true;
	/** Watch for your own Discord Go Live (from Discord's renderer log). */
	public boolean detectDiscord = true;
	/**
	 * Screens that edit positions, matched against the open screen's class name (any part,
	 * any case). On these every number outside the height range is hidden, because they put
	 * X, Y and Z in separate boxes. Defaults: Litematica's placement, sub-region and area
	 * editors, and any mod's waypoint screens.
	 */
	public List<String> coordScreens = new ArrayList<>(List.of(
			"litematica.gui.GuiPlacementConfiguration", "litematica.gui.GuiSubRegionConfiguration",
			"litematica.gui.GuiAreaSelectionEditor", "Waypoint"));
	public boolean detectObs = true;
	public boolean obsRecording = true;
	public boolean obsStreaming = true;
	/** The replay buffer records all the time it's on and saves clips on demand. */
	public boolean obsReplayBuffer = true;
	/** OBS's virtual camera is how some people put OBS into a Discord call. */
	public boolean obsVirtualCamera = true;
	/** Empty = %APPDATA%/obs-studio/logs. Set it for a portable OBS. */
	public String obsLogDir = "";
	public int pollSeconds = 2;
	/** Keep glitching this long after the last detection, so a blip doesn't flash the real numbers. */
	public int holdSeconds = 6;
	/** A number this close to your x or z (or your last death's) counts as a coordinate. */
	public int matchRadius = 48;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static GlitchConfig instance = new GlitchConfig();

	public static GlitchConfig get() {
		return instance;
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("coordglitch.json");
	}

	public static void load() {
		Path p = path();
		if (Files.exists(p)) {
			try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
				GlitchConfig c = GSON.fromJson(r, GlitchConfig.class);
				if (c != null) instance = c;
			} catch (IOException | RuntimeException e) {
				CoordGlitch.LOG.warn("Could not read {}, using defaults", p, e);
			}
		}
		if (instance.coordScreens == null) instance.coordScreens = new ArrayList<>();
		if (instance.obsLogDir == null) instance.obsLogDir = "";
		instance.pollSeconds = Math.max(1, instance.pollSeconds);
		save(); // writes new keys into an older file
	}

	public static void save() {
		try (Writer w = Files.newBufferedWriter(path(), StandardCharsets.UTF_8)) {
			GSON.toJson(instance, w);
		} catch (IOException e) {
			CoordGlitch.LOG.warn("Could not write {}", path(), e);
		}
	}
}
