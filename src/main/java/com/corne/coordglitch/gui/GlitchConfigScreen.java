package com.corne.coordglitch.gui;

import com.corne.coordglitch.CoordGlitch;
import com.corne.coordglitch.GlitchConfig;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;

/**
 * The Mod Menu settings page: the master switch, this session's mode (what F7 cycles) and
 * which detectors run. Vanilla {@link OptionsSubScreen}, so it looks like the game's own
 * options. Saved when the screen closes.
 */
public final class GlitchConfigScreen extends OptionsSubScreen {

	private static final int W = 310;

	public GlitchConfigScreen(Screen parent) {
		super(parent, Minecraft.getInstance().options, Component.literal("Coord Glitch"));
	}

	/** Empty the layout first, so a rebuild doesn't stack a second list (see item-favorites). */
	@Override
	protected void init() {
		this.layout.removeChildren();
		super.init();
	}

	@Override
	protected void addOptions() {
		GlitchConfig cfg = GlitchConfig.get();

		this.list.addBig(CycleButton.onOffBuilder(cfg.enabled)
				.create(0, 0, W, 20, Component.literal("Coord Glitch"), (b, v) -> cfg.enabled = v));

		this.list.addBig(CycleButton.<CoordGlitch.Mode>builder(GlitchConfigScreen::modeLabel, CoordGlitch.mode())
				.withValues(CoordGlitch.Mode.values())
				.create(0, 0, W, 20, Component.literal("Mode (F7)"), (b, v) -> CoordGlitch.setMode(v)));

		this.list.addHeader(Component.literal("Auto mode turns on during").withStyle(ChatFormatting.GRAY));
		this.list.addSmall(
				CycleButton.onOffBuilder(cfg.detectDiscord)
						.create(0, 0, 150, 20, Component.literal("Discord share"), (b, v) -> cfg.detectDiscord = v),
				CycleButton.onOffBuilder(cfg.detectObs)
						.create(0, 0, 150, 20, Component.literal("OBS"), (b, v) -> cfg.detectObs = v));
		this.list.addSmall(
				CycleButton.onOffBuilder(cfg.obsReplayBuffer)
						.create(0, 0, 150, 20, Component.literal("OBS replay buffer"), (b, v) -> cfg.obsReplayBuffer = v),
				CycleButton.onOffBuilder(cfg.obsVirtualCamera)
						.create(0, 0, 150, 20, Component.literal("OBS virtual cam"), (b, v) -> cfg.obsVirtualCamera = v));
	}

	private static Component modeLabel(CoordGlitch.Mode m) {
		return Component.literal(switch (m) {
			case AUTO -> "Auto (when streaming)";
			case ON -> "Always on";
			case OFF -> "Off";
		});
	}

	@Override
	public void removed() {
		GlitchConfig.save();
		super.removed();
	}
}
