package com.corne.coordglitch;

import com.mojang.blaze3d.platform.InputConstants;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Coord Glitch: while you're streaming or recording, every coordinate the game draws turns
 * into spinning, flickering glitch digits. Client-side only; sends nothing, changes nothing
 * the server sees.
 *
 * One key (F7 by default) cycles Auto, On, Off. Auto follows {@link StreamDetector}; On
 * always glitches; Off never does. Every launch starts in Auto.
 */
public final class CoordGlitch implements ClientModInitializer {

	public static final Logger LOG = LoggerFactory.getLogger("coordglitch");

	public enum Mode { AUTO, ON, OFF }

	private static volatile Mode mode = Mode.AUTO;
	private static boolean wasActive;
	private static String wasSource;
	private KeyMapping toggleKey;

	/** Read on the render thread for every line of text, so it must stay this cheap. */
	public static boolean isActive() {
		if (!GlitchConfig.get().enabled) return false;
		Mode m = mode;
		return m == Mode.ON || (m == Mode.AUTO && StreamDetector.source() != null);
	}

	public static Mode mode() {
		return mode;
	}

	public static void setMode(Mode m) {
		mode = m;
	}

	@Override
	public void onInitializeClient() {
		GlitchConfig.load();
		toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.coordglitch.toggle",
				InputConstants.KEY_F7, KeyMapping.Category.MISC));
		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
		StreamDetector.start();
	}

	private void tick(Minecraft client) {
		boolean pressed = false;
		while (toggleKey.consumeClick()) pressed = true;
		if (pressed) {
			GlitchConfig cfg = GlitchConfig.get();
			if (!cfg.enabled) {
				// Switched off in Mod Menu: the key must still work, so it switches the mod back on, glitching.
				cfg.enabled = true;
				GlitchConfig.save();
				mode = Mode.ON;
			} else {
				mode = Mode.values()[(mode.ordinal() + 1) % Mode.values().length];
			}
			announce(client, true);
		}
		// Tell you when detection flips it, so you're never unsure which way it is.
		boolean active = isActive();
		String source = StreamDetector.source();
		if (!pressed && (active != wasActive || (active && mode == Mode.AUTO && !java.util.Objects.equals(source, wasSource)))) {
			announce(client, false);
		}
		wasActive = active;
		wasSource = source;
	}

	private static void announce(Minecraft client, boolean fromKey) {
		if (client.gui == null) return;
		if (!GlitchConfig.get().enabled) {
			client.gui.hud.setOverlayMessage(Component.literal("Coord Glitch: disabled in Mod Menu").withStyle(ChatFormatting.GRAY), false);
			return;
		}
		String source = StreamDetector.source();
		String text;
		ChatFormatting colour;
		switch (mode) {
			case ON -> {
				text = "Coord Glitch: ON (always)";
				colour = ChatFormatting.LIGHT_PURPLE;
			}
			case OFF -> {
				text = source != null ? "Coord Glitch: OFF - real coords visible on " + source + "!" : "Coord Glitch: OFF";
				colour = source != null ? ChatFormatting.RED : ChatFormatting.GRAY;
			}
			default -> {
				text = source != null ? "Coord Glitch: AUTO - glitching (" + source + ")"
						: fromKey ? "Coord Glitch: AUTO - no stream detected" : "Coord Glitch: AUTO - stream ended, coords back";
				colour = source != null ? ChatFormatting.AQUA : ChatFormatting.GRAY;
			}
		}
		client.gui.hud.setOverlayMessage(Component.literal(text).withStyle(colour), false);
	}
}
