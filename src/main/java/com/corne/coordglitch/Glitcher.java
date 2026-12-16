package com.corne.coordglitch;

/**
 * What a glitched coordinate looks like at time {@code t}. Pure, so {@code check/} can test it.
 *
 * <p><b>Between bursts</b> every digit is a <b>reel</b>, rolling 0-9 at its own speed like a
 * broken odometer, with stray one-frame faults: a tint, a ghost shadow, an italic lurch.
 * The first character flickers to '-' now and then, so the sign means nothing.
 *
 * <p><b>Bursts</b>: each number gets a 0.9 s window and spends its first ~quarter in one of
 * seven effects, picked fresh each window:
 * <ol start="0">
 * <li>RGB split - white glyphs with a red or cyan shadow, like a misaligned colour channel</li>
 * <li>scanline - a bright bar sweeps across, leaving symbols behind it</li>
 * <li>symbol storm - every character becomes a random symbol in a random colour</li>
 * <li>hex dump - green hex digits (A-F, 0-9), some underlined</li>
 * <li>tear - italic and struck through, red/yellow, one glyph obfuscated</li>
 * <li>rainbow - a hue wave running along the number</li>
 * <li>flatline - everything drops to '-', '_' and '=' in a blinking orange</li>
 * </ol>
 *
 * <p><b>Nothing here reads the real digits.</b> Every choice is seeded by which number on the
 * line it is, which character within it and the time - never its value. Only the character
 * count survives: every glyph used here is exactly 5 px wide in the vanilla font, like a
 * digit (measured from ascii.png), so the line keeps its width. Bold is never used (+1 px).
 *
 * <p>Time is stepped at 30 Hz so the several passes the game makes over one line in a frame
 * (glowing sign text draws its outline eight times) all get the same characters.
 */
public final class Glitcher {

	public static final int RED = 0xFF2E55, CYAN = 0x2EF2FF, MAGENTA = 0xFF3DF5, LIME = 0x6BFF3D,
			YELLOW = 0xFFE53D, VIOLET = 0x9B5CFF, ORANGE = 0xFF8A2E, WHITE = 0xFFFFFF;
	public static final int[] PALETTE = { RED, CYAN, MAGENTA, LIME, YELLOW, VIOLET, ORANGE, WHITE };
	/** Every one 5 px wide, like a digit (from ascii.png). */
	public static final String SYMBOLS = "#$%&+/=?\\^_";
	public static final String HEX = "0123456789ABCDEF";
	public static final int EFFECTS = 7;
	/** Steps per second. */
	public static final int RATE = 30;
	private static final int WINDOW = 27, BURST = 7;

	private Glitcher() {}

	/**
	 * One glitched character. {@code color}/{@code shadow} are RGB, -1 = keep the text's own.
	 */
	public record Glyph(int codepoint, int color, int shadow, boolean obfuscated, boolean italic,
			boolean strikethrough, boolean underlined) {
		static Glyph plain(int cp) {
			return new Glyph(cp, -1, -1, false, false, false, false);
		}
	}

	/**
	 * @param token    which coordinate on the line this is (0, 1, 2...)
	 * @param pos      character position inside that coordinate
	 * @param length   characters in that coordinate
	 * @param original the real character (only used to keep '.' a dot)
	 * @param step     {@link #step(long)} of the current time
	 */
	public static Glyph glyph(int token, int pos, int length, int original, long step) {
		if (original == '.') return Glyph.plain('.');
		int h = mix(token * 7919 + pos * 104729 + 17);

		// The reel: 0.25 to 1 digit per step, starting from a fixed random face.
		double speed = 0.25 + (h & 0xFF) / 340.0;
		int cp = '0' + (int) Math.floorMod((long) Math.floor(step * speed) + (h >>> 8), 10L);
		if (pos == 0 && Math.floorMod(Math.floorDiv(step, 9) + (h >>> 4), 3L) == 0) cp = '-';

		long shifted = step + (mix(token * 31 + 5) & 0x1F);
		long window = Math.floorDiv(shifted, WINDOW);
		int t = (int) Math.floorMod(shifted, (long) WINDOW); // step inside the window
		int w = (int) window;
		int len = Math.max(1, length);

		if (t < BURST) {
			int effect = Math.floorMod(mix(w * 131 + token * 17), EFFECTS);
			int r = mix(w * 977 + token * 61 + pos * 13 + t * 7);
			switch (effect) {
				case 0 -> { // RGB split
					boolean left = ((pos + t) & 1) == 0;
					return new Glyph(cp, WHITE, left ? RED : CYAN, false, false, false, false);
				}
				case 1 -> { // scanline
					int bar = t * len / BURST;
					if (pos == bar) return new Glyph(SYMBOLS.charAt(r % SYMBOLS.length()), WHITE, MAGENTA, false, false, false, false);
					if (pos < bar) return new Glyph(SYMBOLS.charAt(r % SYMBOLS.length()), VIOLET, -1, false, false, false, false);
					return new Glyph(cp, -1, -1, false, false, false, false);
				}
				case 2 -> { // symbol storm
					return new Glyph(SYMBOLS.charAt(r % SYMBOLS.length()), PALETTE[(r >>> 5) % PALETTE.length], -1,
							(r & 0x300) == 0, false, false, false);
				}
				case 3 -> { // hex dump
					return new Glyph(HEX.charAt(r % HEX.length()), LIME, 0x0A3D12, false, false, false, (r & 0x40) != 0);
				}
				case 4 -> { // tear
					int victim = Math.floorMod(mix(w * 131 + token), len);
					return new Glyph(cp, (pos & 1) == 0 ? RED : YELLOW, -1, pos == victim, true, true, false);
				}
				case 5 -> { // rainbow
					return new Glyph(cp, hue(((pos * 40) + t * 50 + w * 90) % 360), -1, false, false, false, false);
				}
				default -> { // flatline
					char c = "-_=".charAt((pos + t) % 3);
					return new Glyph(c, (t & 2) == 0 ? ORANGE : WHITE, -1, false, false, false, false);
				}
			}
		}

		// Between bursts: occasional single-frame faults.
		int f = mix((int) step * 977 + token * 13 + pos);
		if (f % 23 == 0) return new Glyph(cp, PALETTE[(f >>> 8) % PALETTE.length], -1, false, false, false, false);
		if (f % 29 == 1) return new Glyph(cp, -1, PALETTE[(f >>> 8) % PALETTE.length], false, false, false, false);
		if (f % 41 == 2) return new Glyph(SYMBOLS.charAt((f >>> 8) % SYMBOLS.length()), -1, -1, false, true, false, false);
		if (f % 53 == 3) return new Glyph(cp, -1, -1, true, false, false, false);
		return Glyph.plain(cp);
	}

	/** Fully saturated colour at {@code deg} degrees round the hue wheel. */
	static int hue(int deg) {
		double h = deg / 60.0;
		double x = 1 - Math.abs(h % 2 - 1);
		double r, g, b;
		if (h < 1) { r = 1; g = x; b = 0; }
		else if (h < 2) { r = x; g = 1; b = 0; }
		else if (h < 3) { r = 0; g = 1; b = x; }
		else if (h < 4) { r = 0; g = x; b = 1; }
		else if (h < 5) { r = x; g = 0; b = 1; }
		else { r = 1; g = 0; b = x; }
		return ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
	}

	public static long step(long nanos) {
		return nanos / (1_000_000_000L / RATE);
	}

	/** A cheap integer hash (the finaliser from MurmurHash3), non-negative. */
	static int mix(int x) {
		x ^= x >>> 16;
		x *= 0x85EBCA6B;
		x ^= x >>> 13;
		x *= 0xC2B2AE35;
		x ^= x >>> 16;
		return x & 0x7FFFFFFF;
	}
}
