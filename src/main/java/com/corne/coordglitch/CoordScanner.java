package com.corne.coordglitch;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Decides which characters of one line of text are coordinates.
 *
 * <p>Pure Java with no Minecraft imports, so {@code check/} can assert on it. It sees every
 * line the game draws (F3, chat, HUDs, tooltips, signs, every mod's overlay), so it works on
 * the shape of the text, not on who drew it. <b>Only X and Z are hidden</b>; a Y (the middle
 * of a triple, or after {@code y:}) stays real, since height doesn't find a base.
 *
 * <p>Rules, any one marks a number:
 * <ol>
 * <li><b>triple</b> - three numbers with the <i>same</i> separator twice: {@code 12 64 -3},
 *     {@code 12, 64, -3}, {@code 1.5 / 64.0 / -3.2}, {@code X: 12 Y: 64 Z: -3},
 *     {@code x: 12, y: 64, z: -3}. "Same separator" is what keeps
 *     {@code 1500/2031 1400/1561} (two durabilities) from reading as X Y Z.</li>
 * <li><b>pair</b> - {@code 1200, -3400}: two numbers joined by a comma, both at least 100 from 0.</li>
 * <li><b>label</b> - a number right after {@code x:}, {@code Z=} and the like.</li>
 * <li><b>value</b> - a lone number within {@code radius} of your x or z, or your last death's,
 *     unless it reads as a quantity: half of a ratio ({@code 1500/2031}), a percentage, a
 *     price ({@code $1500}), a count ({@code x64}), a unit ({@code 1500ms}), or anything on a
 *     durability line.</li>
 * <li><b>coordinate screen</b> - on a screen that edits positions (Litematica placement and
 *     area editors, waypoint editors: {@link Context#coordScreen}), every number outside the
 *     height range, because those screens put X, Y and Z in separate boxes with no label in
 *     the same string.</li>
 * </ol>
 * Plus every number on an F3 {@code Facing:} line. What never counts: a fraction written
 * {@code a/b} without spaces, and a slash-separated date.
 */
public final class CoordScanner {

	/** Where the player is, for the value rule; whether the open screen edits coordinates. */
	public record Context(boolean hasPos, int x, int z, boolean hasDeath, int deathX, int deathZ, int radius,
			boolean coordScreen) {
		public static final Context NONE = new Context(false, 0, 0, false, 0, 0, 0, false);

		public Context(boolean hasPos, int x, int z, boolean hasDeath, int deathX, int deathZ, int radius) {
			this(hasPos, x, z, hasDeath, deathX, deathZ, radius, false);
		}
	}

	/** A number not glued to a word or a dot before it (so "1.21.11" and "abc12" are not split oddly). */
	private static final Pattern NUMBER = Pattern.compile("(?<![\\p{L}\\d.])-?\\d+(?:\\.\\d+)?");
	/** A gap inside a triple: spaces, at most one separator, then at most one axis label. */
	private static final Pattern TRIPLE_GAP = Pattern.compile("\\s*([,/;|]?)\\s*(?:([xyzXYZ])\\s*[:=]?\\s*)?");
	private static final Pattern PAIR_GAP = Pattern.compile("\\s*,\\s*");
	private static final int VALUE_FLOOR = 100;

	private CoordScanner() {}

	private record Token(int start, int end, double value) {}

	/** One flag per char of {@code s}: true where the char belongs to a coordinate. */
	public static boolean[] scan(String s, Context ctx) {
		boolean[] mask = new boolean[s.length()];
		List<Token> tokens = new ArrayList<>();
		Matcher m = NUMBER.matcher(s);
		while (m.find()) {
			try {
				tokens.add(new Token(m.start(), m.end(), Double.parseDouble(m.group())));
			} catch (NumberFormatException ignored) {
				// too long to parse: not a coordinate anyway
			}
		}
		if (tokens.isEmpty()) return mask;

		int size = tokens.size();
		boolean[] hit = new boolean[size];
		boolean[] isY = new boolean[size];
		boolean[] inTriple = new boolean[size];
		boolean[] fraction = new boolean[size];
		for (int i = 0; i < size; i++) fraction[i] = fraction(s, tokens.get(i));

		// Triples, left to right and never overlapping, so in "12 64 -40 [12 0 8]" each
		// triple's middle is its own Y. Y stays real, but only if it is a height at all
		// (-64..320): a big number in the middle slot means the triple was misread, and it's hidden.
		for (int i = 0; i + 2 < size; ) {
			// The gaps may carry axis labels, but only in order: "X 1 Y 2 Z 3", never "10 x 5 x 7".
			char g1 = separator(s, tokens.get(i), tokens.get(i + 1), 'y');
			char g2 = separator(s, tokens.get(i + 1), tokens.get(i + 2), 'z');
			if (g1 != 0 && g1 == g2 && !fraction[i] && !fraction[i + 1] && !fraction[i + 2]) {
				hit[i] = hit[i + 2] = true;
				if (isHeight(tokens.get(i + 1).value)) isY[i + 1] = true;
				else hit[i + 1] = true;
				inTriple[i] = inTriple[i + 1] = inTriple[i + 2] = true;
				i += 3;
			} else {
				i++;
			}
		}
		boolean facing = s.contains("Facing:");
		boolean durability = s.toLowerCase(java.util.Locale.ROOT).contains("durab");
		for (int i = 0; i < size; i++) {
			Token t = tokens.get(i);
			if (facing) hit[i] = true; // yaw / pitch
			if (fraction[i]) continue;
			// pair: x, z
			if (i + 1 < size && !inTriple[i] && !inTriple[i + 1] && Math.abs(t.value) >= VALUE_FLOOR
					&& Math.abs(tokens.get(i + 1).value) >= VALUE_FLOOR && !fraction[i + 1]
					&& gap(s, t, tokens.get(i + 1), PAIR_GAP)) {
				hit[i] = hit[i + 1] = true;
			}
			char axis = label(s, t.start);
			if (axis == 'y' && isHeight(t.value)) isY[i] = true;
			else if (axis != 0) hit[i] = true;
			if (isY[i] || inTriple[i]) continue;
			if (!durability && !quantity(s, t) && nearValue(t.value, ctx)) hit[i] = true;
			if (ctx.coordScreen && !isHeight(t.value) && !quantity(s, t)) hit[i] = true;
		}
		for (int i = 0; i < size; i++) {
			if (!hit[i] || isY[i] && !facing) continue;
			Token t = tokens.get(i);
			for (int c = t.start; c < t.end; c++) mask[c] = true;
		}
		return mask;
	}

	/**
	 * The separator between two parts of a triple ({@code ',' '/' ';' '|'}, or {@code ' '}
	 * for plain spaces or labels only), or 0 if the gap isn't one. A slash only counts with
	 * spaces round it: {@code 1500/2031} is a ratio and {@code 21/11/2026} a date.
	 */
	private static char separator(String s, Token a, Token b, char axis) {
		if (b.start - a.end == 1 && s.charAt(a.end) == ',' && threeDigits(s, b)) return 0; // 1,500,000
		Matcher m = TRIPLE_GAP.matcher(s).region(a.end, b.start);
		if (!m.matches() || b.start == a.end) return 0;
		if (m.group(2) != null && Character.toLowerCase(m.group(2).charAt(0)) != axis) return 0;
		String sep = m.group(1);
		if (sep.isEmpty()) return ' ';
		char c = sep.charAt(0);
		if (c == '/') {
			int at = m.start(1);
			if (at == a.end || at + 1 == b.start) return 0;
			if (!Character.isWhitespace(s.charAt(at - 1)) || !Character.isWhitespace(s.charAt(at + 1))) return 0;
		}
		return c;
	}

	private static boolean gap(String s, Token a, Token b, Pattern allowed) {
		if (b.start - a.end == 1 && s.charAt(a.end) == ',' && threeDigits(s, b)) return false; // 1,500,000
		return allowed.matcher(s).region(a.end, b.start).matches();
	}

	/** Half of {@code a/b} written without spaces (a durability, a count out of a max). */
	private static boolean fraction(String s, Token t) {
		return t.start > 0 && s.charAt(t.start - 1) == '/' || t.end < s.length() && s.charAt(t.end) == '/';
	}

	/**
	 * Reads as an amount rather than a position: next to a slash (even spaced, as in
	 * {@code 1500 / 2031}), followed by '%' or a letter (a unit), or after '$', '#', or an
	 * {@code x} count marker.
	 */
	private static boolean quantity(String s, Token t) {
		int after = t.end;
		while (after < s.length() && s.charAt(after) == ' ') after++;
		if (after < s.length()) {
			char c = s.charAt(after);
			if (c == '/' || c == '%' || t.end == after && Character.isLetter(c)) return true;
		}
		int before = t.start - 1;
		while (before >= 0 && s.charAt(before) == ' ') before--;
		if (before >= 0) {
			char c = s.charAt(before);
			if (c == '/' || c == '$' || c == '#' || c == '\u00D7') return true;
			if ((c == 'x' || c == 'X') && before == t.start - 1 && (before == 0 || !Character.isLetter(s.charAt(before - 1)))) return true;
		}
		return false;
	}

	private static boolean threeDigits(String s, Token t) {
		if (t.end - t.start != 3) return false;
		for (int i = t.start; i < t.end; i++) if (!Character.isDigit(s.charAt(i))) return false;
		return true;
	}

	/** A world height: build limits are -64..320. */
	private static boolean isHeight(double v) {
		return v >= -64 && v <= 320;
	}

	/**
	 * {@code x: 12}, {@code Z=-40}: walk back over spaces, a ':' or '=', spaces, one axis
	 * letter not inside a word. Returns that axis in lower case, or 0.
	 */
	private static char label(String s, int start) {
		int i = start - 1;
		while (i >= 0 && s.charAt(i) == ' ') i--;
		if (i < 0 || (s.charAt(i) != ':' && s.charAt(i) != '=')) return 0;
		i--;
		while (i >= 0 && s.charAt(i) == ' ') i--;
		if (i < 0) return 0;
		char axis = Character.toLowerCase(s.charAt(i));
		if (axis != 'x' && axis != 'y' && axis != 'z') return 0;
		return i == 0 || !Character.isLetterOrDigit(s.charAt(i - 1)) ? axis : 0;
	}

	private static boolean nearValue(double v, Context ctx) {
		long n = (long) v;
		if (ctx.hasPos && (near(n, ctx.x, ctx.radius) || near(n, ctx.z, ctx.radius))) return true;
		return ctx.hasDeath && (near(n, ctx.deathX, ctx.radius) || near(n, ctx.deathZ, ctx.radius));
	}

	private static boolean near(long n, int coord, int radius) {
		return Math.abs(coord) >= VALUE_FLOOR && Math.abs(n - coord) <= radius;
	}
}
