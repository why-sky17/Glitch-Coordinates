package com.corne.coordglitch;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;

/**
 * Sits between a line of text and the font. Every text draw in the game - HUD, F3 (vanilla
 * or BetterF3), chat, screens, tooltips, name tags, signs, other mods' overlays - goes through
 * {@code Font.prepareText}, and {@code FontMixin} hands its characters through here first.
 * The whole line is collected (the scanner needs to see the neighbours of a number), the
 * coordinates are found, and the line is replayed with those characters glitched.
 *
 * Nothing is stored: chat history, sign text and so on keep their real values, which is why
 * switching off shows the real numbers again instantly.
 */
public final class GlitchText {

	private GlitchText() {}

	/**
	 * Feeds {@code source}'s characters to {@code sink}, coordinates glitched. {@code source}
	 * is the call {@code prepareText} was about to make (a sequence's {@code accept}, or
	 * {@code StringDecomposer.iterateFormatted} for plain strings with section-sign codes).
	 */
	public static boolean accept(FormattedCharSequence source, FormattedCharSink sink) {
		if (!CoordGlitch.isActive()) return source.accept(sink);
		Line line = new Line();
		source.accept(line);
		return line.replay(sink);
	}

	private static CoordScanner.Context context() {
		Minecraft mc = Minecraft.getInstance();
		boolean coordScreen = isCoordScreen(mc.gui == null ? null : mc.gui.screen());
		LocalPlayer p = mc.player;
		if (p == null) return new CoordScanner.Context(false, 0, 0, false, 0, 0, 0, coordScreen);
		int radius = GlitchConfig.get().matchRadius;
		BlockPos death = p.getLastDeathLocation().map(GlobalPos::pos).orElse(null);
		return new CoordScanner.Context(true, p.getBlockX(), p.getBlockZ(),
				death != null, death == null ? 0 : death.getX(), death == null ? 0 : death.getZ(), radius, coordScreen);
	}

	private static Class<?> lastScreenClass;
	private static boolean lastScreenMatch;

	/**
	 * Whether the open screen edits positions (see {@link GlitchConfig#coordScreens}). Matched
	 * by class name, so no mod is a dependency; cached per class because this runs per line.
	 */
	private static boolean isCoordScreen(Object screen) {
		if (screen == null) return false;
		Class<?> c = screen.getClass();
		if (c != lastScreenClass) {
			String name = c.getName().toLowerCase(java.util.Locale.ROOT);
			boolean match = false;
			for (String s : GlitchConfig.get().coordScreens) match |= !s.isBlank() && name.contains(s.toLowerCase(java.util.Locale.ROOT));
			lastScreenMatch = match;
			lastScreenClass = c;
		}
		return lastScreenMatch;
	}

	/** Collects one line, then replays it with the coordinates glitched. */
	private static final class Line implements FormattedCharSink {
		private final List<Style> styles = new ArrayList<>();
		private int[] cps = new int[64];
		private int[] indices = new int[64];
		private int n;
		private boolean anyDigit;

		@Override
		public boolean accept(int index, Style style, int codepoint) {
			if (n == cps.length) {
				cps = java.util.Arrays.copyOf(cps, n * 2);
				indices = java.util.Arrays.copyOf(indices, n * 2);
			}
			cps[n] = codepoint;
			indices[n] = index;
			styles.add(style);
			n++;
			if (codepoint >= '0' && codepoint <= '9') anyDigit = true;
			return true;
		}

		boolean replay(FormattedCharSink sink) {
			boolean[] mask = null;
			if (anyDigit) {
				// One char per codepoint, so mask indices line up with ours.
				StringBuilder sb = new StringBuilder(n);
				for (int i = 0; i < n; i++) sb.append(cps[i] < 0x10000 ? (char) cps[i] : '�');
				mask = CoordScanner.scan(sb.toString(), context());
			}
			long step = Glitcher.step(System.nanoTime());
			int token = -1;
			for (int i = 0; i < n; i++) {
				Style style = styles.get(i);
				int cp = cps[i];
				if (mask != null && mask[i]) {
					int start = i;
					if (i == 0 || !mask[i - 1]) token++;
					// find this token's start and length
					while (start > 0 && mask[start - 1]) start--;
					int end = i;
					while (end < n && mask[end]) end++;
					Glitcher.Glyph g = Glitcher.glyph(token, i - start, end - start, cp, step);
					cp = g.codepoint();
					if (g.color() >= 0) style = style.withColor(g.color());
					// A coloured shadow only shows where the text is drawn with a shadow (chat, HUD).
					if (g.shadow() >= 0) style = style.withShadowColor(0xFF000000 | g.shadow());
					if (g.obfuscated()) style = style.withObfuscated(true);
					if (g.italic()) style = style.withItalic(true);
					if (g.strikethrough()) style = style.withStrikethrough(true);
					if (g.underlined()) style = style.withUnderlined(true);
				}
				if (!sink.accept(indices[i], style, cp)) return false;
			}
			return true;
		}
	}
}
