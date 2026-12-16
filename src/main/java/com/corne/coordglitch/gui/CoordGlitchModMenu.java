package com.corne.coordglitch.gui;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Hands Mod Menu the settings screen. The only place Mod Menu's API is named, reached solely
 * through the {@code modmenu} entrypoint: without Mod Menu this class never loads, so it's a
 * soft dependency (the Scratch Macros pattern).
 */
public final class CoordGlitchModMenu implements ModMenuApi {

	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return GlitchConfigScreen::new;
	}
}
