import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.corne.coordglitch.CoordScanner;
import com.corne.coordglitch.CoordScanner.Context;
import com.corne.coordglitch.Glitcher;
import com.corne.coordglitch.Signals;

/**
 * Assertions for the parts of Coord Glitch that fail silently: which text counts as a
 * coordinate, what the glitch draws, and how detection reads Windows and OBS.
 * Run by build.sh; any failure stops the build.
 */
public final class CoordGlitchCheck {

	private static int passed, failed;

	public static void main(String[] args) {
		scanner();
		glitcher();
		signals();
		System.out.println("CoordGlitchCheck: " + passed + " passed, " + failed + " failed");
		if (failed > 0) System.exit(1);
	}

	// ---------------------------------------------------------------- scanner

	/** Player standing at x=9230, z=-5521; died at x=-14002, z=301. */
	private static final Context HERE = new Context(true, 9230, -5521, true, -14002, 301, 48);
	/** Near spawn, where the value rule is off. */
	private static final Context SPAWN = new Context(true, 12, -40, false, 0, 0, 48);

	private static void scanner() {
		// vanilla F3, every line that carries a position
		// Only X and Z: every Y below is left out of the list, and hidden() asserts it stays real.
		hidden("XYZ: 9230.512 / 64.00000 / -5521.338", HERE, "9230.512", "-5521.338");
		hidden("Block: 9230 64 -5521 [14 0 15]", HERE, "9230", "-5521", "14", "15");
		hidden("Chunk: 14 4 15 in 576 4 -346", HERE, "14", "15", "576", "-346");
		hidden("Facing: north (Towards negative Z) (-179.3 / 12.8)", HERE, "-179.3", "12.8");
		hidden("Targeted Block: 9231, 63, -5520", HERE, "9231", "-5520");
		hidden("Targeted Fluid: 9229, 62, -5522", HERE, "9229", "-5522");
		hidden("Targeted Block: 9231, -59, -5520", HERE, "9231", "-5520"); // deepslate depth is a Y too
		// the same far from home: structure alone must still catch it
		hidden("XYZ: 12.512 / 64.00000 / -40.338", SPAWN, "12.512", "-40.338");
		hidden("Block: 12 64 -40 [12 0 8]", SPAWN, "12", "-40", "12", "8");
		// BetterF3 and minimap styles
		hidden("X: 9230 Y: 64 Z: -5521", HERE, "9230", "-5521");
		hidden("x=9230, y=64, z=-5521", HERE, "9230", "-5521");
		hidden("XYZ 9230 / 64 / -5521", HERE, "9230", "-5521");
		hidden("[9230, 64, -5521]", HERE, "9230", "-5521");
		hidden("X: 40", SPAWN, "40");
		hidden("Z = -12", SPAWN, "-12");
		hidden("Y: 64", HERE); // a lone height stays
		hidden("Y: 9230", HERE, "9230"); // not a height: it's your x in a Y slot, so hidden
		// a Y that happens to sit within the value radius of your x still stays real
		hidden("Block: 150 140 -40", new Context(true, 150, -40, false, 0, 0, 48), "150", "-40");
		// chat and command feedback
		hidden("Teleported ExamplePlayer to 150.5, 70.0, -300.5", SPAWN, "150.5", "-300.5");
		hidden("my base is at 12000, -4500 dont tell", SPAWN, "12000", "-4500");
		hidden("meet at 5000 70 5000", SPAWN, "5000", "5000");
		hidden("You died! Your items are at -14002 71 301", SPAWN, "-14002", "301");
		// a misread triple whose middle isn't a height: hide it rather than trust it as Y
		hidden("at 9230 -5521 64", HERE, "9230", "-5521", "64");
		hidden("death point x -14002 z 301", HERE, "-14002", "301"); // value rule, death position
		hidden("Score: 9230", HERE, "9230"); // a number that happens to be your x is hidden too
		hidden("home  9244", HERE, "9244");
		hidden("region r.18.-11", HERE); // not a coordinate format we parse, and harmless (region = 512 blocks)
		visible("Chunk 576", HERE); // 1.3.0 dropped the chunk-value rule: it hid every number near x/16
		// other mods' coordinate displays (MiniHUD, Litematica, minimaps, Xaero-style waypoints)
		hidden("XYZ: 9230.5 / 64.0 / -5521.3", HERE, "9230.5", "-5521.3");
		hidden("Origin: 1200, 64, -3400", SPAWN, "1200", "-3400");
		hidden("Dim: 10 x 5 x 7 - p1: 1200, 60, -3400, p2: 1210, 65, -3393", SPAWN, "1200", "-3400", "1210", "-3393");
		hidden("Moved placement origin from 1200, 64, -3400 => 1201, 64, -3400", SPAWN, "1200", "-3400", "1201", "-3400");
		hidden("Position: x: 1200, y: 64, z: -3400", SPAWN, "1200", "-3400");
		hidden("X 9230 Y 64 Z -5521", HERE, "9230", "-5521");
		hidden("Base (1200, -3400)", SPAWN, "1200", "-3400");
		visible("Dim: 10 x 5 x 7", SPAWN); // dimensions, not a position: the gaps are labelled x, x
		// a placement screen puts each axis in its own box: lone numbers there, except heights
		Context screen = new Context(true, 12, -40, false, 0, 0, 48, true);
		hidden("1200", screen, "1200");
		hidden("-3400", screen, "-3400");
		hidden("64", screen); // the Y box stays real
		visible("1200", SPAWN); // the same lone number elsewhere, far from you, is just a number

		// Durability and other quantities, even when they happen to sit right on your x and z.
		Context onDurability = new Context(true, 1561, 2031, true, 1500, 250, 48);
		visible("Durability: 1561 / 2031", onDurability);
		visible("Durability: 1500 / 1561", onDurability);
		visible("1561/2031", onDurability);
		visible("1500/2031 1400/1561 2000/2031", onDurability); // armour HUD row: not X Y Z
		visible("1500 / 2031  1400 / 1561", onDurability);
		visible("Mending 2031 / 2031", onDurability);
		visible("87%", onDurability);
		visible("$1561", onDurability);
		visible("1561ms", onDurability);
		visible("21/11/2026", HERE);
		visible("Kills 12  Deaths 3  K/D 4.0", HERE);
		visible("Sell price: 1,561", onDurability);
		// what must stay readable
		visible("Minecraft 26.2 (26.2/vanilla)", HERE);
		visible("144 fps T: 60 vsync", HERE);
		visible("Health 20/20", HERE);
		visible("Balance: $1,500,000", HERE);
		visible("paid you $250,000,000", HERE);
		visible("Day 123", HERE);
		visible("It is 12:30", HERE);
		visible("Server: 1.21.11", HERE);
		visible("Mem: 34% 1234/3456MB", SPAWN); // two numbers but not a coordinate shape...
		visible("Ping 45ms", HERE);
		visible("Stone x64", HERE);
		visible("Local Difficulty: 2.25 // 0.08 (Day 12)", HERE);
		visible("Client Light: 15 (15 sky, 0 block)", HERE);
	}

	private static void hidden(String line, Context ctx, String... tokens) {
		boolean[] mask = CoordScanner.scan(line, ctx);
		int from = 0;
		Set<Integer> expected = new HashSet<>();
		for (String t : tokens) {
			int at = indexOfToken(line, t, from);
			if (at < 0) {
				fail("test bug: '" + t + "' not in '" + line + "'");
				return;
			}
			for (int i = at; i < at + t.length(); i++) expected.add(i);
			from = at + t.length();
		}
		for (int i = 0; i < line.length(); i++) {
			if (expected.contains(i) && !mask[i]) {
				fail("'" + line + "': char " + i + " ('" + line.charAt(i) + "') should be hidden: " + show(line, mask));
				return;
			}
		}
		// and nothing else may be touched - not a label, not a Y
		for (int i = 0; i < line.length(); i++) {
			if (mask[i] && !expected.contains(i)) {
				fail("'" + line + "': char " + i + " ('" + line.charAt(i) + "') should stay real: " + show(line, mask));
				return;
			}
		}
		pass();
	}

	private static void visible(String line, Context ctx) {
		boolean[] mask = CoordScanner.scan(line, ctx);
		for (boolean b : mask) {
			if (b) {
				fail("'" + line + "' should stay readable: " + show(line, mask));
				return;
			}
		}
		pass();
	}

	/** Finds t as a whole number, not inside a longer one. */
	private static int indexOfToken(String s, String t, int from) {
		for (int at = s.indexOf(t, from); at >= 0; at = s.indexOf(t, at + 1)) {
			boolean leftOk = at == 0 || !Character.isDigit(s.charAt(at - 1)) && (t.startsWith("-") || s.charAt(at - 1) != '-');
			int end = at + t.length();
			boolean rightOk = end == s.length() || !(Character.isDigit(s.charAt(end)) || s.charAt(end) == '.' && end + 1 < s.length() && Character.isDigit(s.charAt(end + 1)));
			if (leftOk && rightOk) return at;
		}
		return -1;
	}

	private static String show(String line, boolean[] mask) {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < line.length(); i++) sb.append(mask[i] ? '#' : line.charAt(i));
		return sb.toString();
	}

	// ---------------------------------------------------------------- glitcher

	private static void glitcher() {

		// Two different real numbers of the same shape draw identically: the output carries no value.
		String a = "-5521.338", b = "-1000.000";
		boolean identical = true;
		for (long step = 0; step < 900; step++) {
			for (int p = 0; p < a.length(); p++) {
				if (!Glitcher.glyph(2, p, a.length(), a.charAt(p), step).equals(Glitcher.glyph(2, p, b.length(), b.charAt(p), step))) identical = false;
			}
		}
		check(identical, "glitch output must not depend on the real digits");

		// Every glyph keeps the width of a digit (or stays a dot); every colour is a real RGB.
		// The 5 px set was measured from the vanilla ascii.png.
		String fivePx = "#$%&+-/0123456789=?ABCDEFGHJKLMNOPQRSTUVWXYZ\\^_abcdeghjmnopqrsuvwxyz";
		for (char c : (Glitcher.SYMBOLS + Glitcher.HEX).toCharArray()) {
			check(fivePx.indexOf(c) >= 0, "glyph '" + c + "' is 5 px wide");
		}
		boolean widthOk = true, colourOk = true, dotKept = true;
		Set<Integer>[] faces = new Set[4];
		for (int p = 0; p < 4; p++) faces[p] = new HashSet<>();
		Set<Integer> colours = new HashSet<>();
		int flips = 0, obf = 0, symbols = 0, hexLetters = 0, flat = 0, shadows = 0, underlined = 0, torn = 0, italicOnly = 0;
		Glitcher.Glyph prev = null;
		for (long step = 0; step < 3000; step++) {
			for (int token = 0; token < 3; token++) {
				for (int p = 0; p < a.length(); p++) {
					Glitcher.Glyph g = Glitcher.glyph(token, p, a.length(), a.charAt(p), step);
					if (a.charAt(p) == '.') {
						dotKept &= g.equals(new Glitcher.Glyph('.', -1, -1, false, false, false, false));
						continue;
					}
					widthOk &= fivePx.indexOf(g.codepoint()) >= 0;
					colourOk &= g.color() >= -1 && g.color() <= 0xFFFFFF && g.shadow() >= -1 && g.shadow() <= 0xFFFFFF;
					if (g.color() >= 0) colours.add(g.color());
					if (g.obfuscated()) obf++;
					if (Glitcher.SYMBOLS.indexOf(g.codepoint()) >= 0 && g.codepoint() != '-') symbols++;
					if (g.codepoint() >= 'A' && g.codepoint() <= 'F') hexLetters++;
					if (g.codepoint() == '_' || g.codepoint() == '=') flat++;
					if (g.shadow() >= 0) shadows++;
					if (g.underlined()) underlined++;
					if (g.italic() && g.strikethrough()) torn++;
					if (g.italic() && !g.strikethrough()) italicOnly++;
					if (token == 0 && p < 4 && g.codepoint() >= '0' && g.codepoint() <= '9') faces[p].add(g.codepoint());
				}
			}
			Glitcher.Glyph g1 = Glitcher.glyph(0, 1, a.length(), a.charAt(1), step);
			if (prev != null && prev.codepoint() != g1.codepoint()) flips++;
			prev = g1;
		}
		check(widthOk, "every glitch glyph must be 5 px wide like a digit");
		check(colourOk, "colours and shadows are valid RGB");
		check(dotKept, "decimal points stay plain dots (they are 1 px wide)");
		for (int p = 0; p < 4; p++) check(faces[p].size() == 10, "position " + p + " shows all ten digits (spins), saw " + faces[p].size());
		check(flips > 500, "digits keep rolling (" + flips + " changes in 100 s at one position)");
		// every effect actually shows up
		check(colours.size() > 40, "many colours: palette plus rainbow (" + colours.size() + ")");
		check(shadows > 100, "RGB split / ghost shadows (" + shadows + ")");
		check(symbols > 100, "symbol storm / scanline symbols (" + symbols + ")");
		check(hexLetters > 30 && underlined > 10, "hex dump (" + hexLetters + " A-F, " + underlined + " underlined)");
		check(torn > 30, "tear: italic + struck through (" + torn + ")");
		check(italicOnly > 5, "stray italic lurch between bursts (" + italicOnly + ")");
		check(flat > 30, "flatline (" + flat + ")");
		check(obf > 20, "obfuscated glyphs (" + obf + ")");
		check(Glitcher.EFFECTS == 7, "seven burst effects");
		// the sign is no tell: '-' appears at position 0 and so do digits
		boolean minus = false, digit = false;
		for (long step = 0; step < 900; step++) {
			int cp = Glitcher.glyph(1, 0, 4, '1', step).codepoint();
			minus |= cp == '-';
			digit |= cp >= '0' && cp <= '9';
		}
		check(minus && digit, "a positive number sometimes shows '-', so the sign leaks nothing");
		// the outline passes in one frame match
		check(Glitcher.glyph(3, 2, 5, '7', 123).equals(Glitcher.glyph(3, 2, 5, '7', 123)), "deterministic within a step");
		check(Glitcher.step(1_000_000_000L) == Glitcher.RATE, "step counts at RATE per second");
	}

	// ---------------------------------------------------------------- detection

	private static void signals() {
		// Synthetic screen sharing events.
		Signals.DiscordState d = new Signals.DiscordState();
		d.line("[info]  [RTCConnection(4659, stream)] Connecting to RTC server wss://example.invalid/, rtc-connection-id: x");
		check(!d.streaming, "watching a friend's stream is not streaming");
		d.line("[info]  [RTCConnection(4659, stream)] Destroy RTCConnection");
		d.line("[info]  [startStreamWithSource] Starting stream for source id screen-handle:123 and name Screen 1 and pid null");
		check(d.streaming, "Go Live start detected from the start line itself");
		d.line("[info]  [RTCConnection(9748, stream)] Connecting to RTC server wss://example.invalid/, rtc-connection-id: y");
		d.line("[info]  [RTCConnection(0187, stream)] Connecting to RTC server wss://example.invalid/, rtc-connection-id: z");
		d.line("[info]  [RTCConnection(0187, stream)] Destroy RTCConnection");
		check(d.streaming, "a friend's stream closing doesn't end yours");
		d.line("[info]  [RTCConnection(4312, default)] Destroy RTCConnection");
		check(d.streaming, "the voice connection closing doesn't end it either");
		d.line("[info]  [RTCConnection(9748, stream)] Destroy RTCConnection");
		check(!d.streaming, "your stream's connection destroyed: stream over");
		d.line("[info]  [startStreamWithSource] Starting stream for source id screen-handle:123 and name Screen 1 and pid null");
		d.line("[info]  [RTCConnection(3365, stream)] Connecting to RTC server wss://example.invalid/, rtc");
		d.line("[info]  [RTCConnection(3365, stream)] Connecting to RTC server wss://example.invalid/, rtc");
		check(d.streaming, "a reconnect of your own stream keeps it on");
		d.line("[info]  splashScreenPreload: signalReady");
		check(!d.streaming, "Discord restarting clears a stream that never logged its end");

		// Synthetic OBS markers
		Signals.ObsState s = new Signals.ObsState();
		s.line("00:00:00.000: ==== Startup complete ===============================================");
		check(s.live(true, true, true, true) == null, "OBS open, nothing live");
		s.line("00:00:00.000: ==== Recording Start ===============================================");
		check("OBS recording".equals(s.live(true, true, true, true)), "recording detected");
		check(s.live(false, true, true, true) == null, "recording ignored when switched off in config");
		s.line("00:00:00.000: ==== Recording Stop ================================================");
		check(s.live(true, true, true, true) == null, "recording stopped");
		s.line("00:00:00.000: ==== Streaming Start ===============================================");
		s.line("00:00:00.000: ==== Recording Start ===============================================");
		check("OBS stream".equals(s.live(true, true, true, true)), "streaming takes the label");
		s.line("00:00:00.000: ==== Streaming Stop ================================================");
		check("OBS recording".equals(s.live(true, true, true, true)), "still recording after the stream stops");
		s.line("00:00:00.000: ==== Shutting down ==================================================");
		check(s.live(true, true, true, true) == null, "shutdown clears everything");
		s.line("00:00:00.000: ==== Virtual Camera Start ==========================================");
		check("OBS virtual camera".equals(s.live(true, true, true, true)), "virtual camera detected");
		s.line("00:00:00.000: ==== Virtual Camera Stop ===========================================");
		s.line("00:00:00.000: ==== Replay Buffer Start ===========================================");
		check("OBS replay buffer".equals(s.live(true, true, true, true)), "replay buffer detected");
		check(s.live(true, true, false, true) == null, "replay buffer ignored when off");
	}

	// ---------------------------------------------------------------- plumbing

	private static void check(boolean ok, String what) {
		if (ok) pass();
		else fail(what);
	}

	private static void pass() {
		passed++;
	}

	private static void fail(String what) {
		failed++;
		System.out.println("FAIL: " + what);
	}
}
