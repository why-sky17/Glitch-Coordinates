package com.corne.coordglitch;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Polls, on its own daemon thread, whether you're being captured. Reads only local state:
 * the process list, Discord's renderer log and OBS's log. Nothing is sent anywhere, nothing
 * here touches the game, and nothing is started. See {@link Signals} for what each log line
 * means.
 */
public final class StreamDetector implements Runnable {

	/** What is capturing you right now (after the hold time), or null. Read by the render thread. */
	private static volatile String source;
	private static volatile long lastSeen;

	private final LogTail discordLog = new LogTail();
	private Signals.DiscordState discord = new Signals.DiscordState();
	private final LogTail obsLog = new LogTail();
	private Signals.ObsState obs = new Signals.ObsState();

	public static String source() {
		return source;
	}

	public static void start() {
		Thread t = new Thread(new StreamDetector(), "coordglitch-detect");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		t.start();
	}

	@Override
	public void run() {
		while (true) {
			GlitchConfig cfg = GlitchConfig.get();
			try {
				if (!cfg.enabled || CoordGlitch.mode() != CoordGlitch.Mode.AUTO || (!cfg.detectObs && !cfg.detectDiscord)) {
					// Manual modes and disabled detectors need no process or log access.
					source = null;
					discordLog.forget();
					obsLog.forget();
				} else {
					String now = poll(cfg);
					long ms = System.currentTimeMillis();
					if (now != null) {
						lastSeen = ms;
						source = now;
					} else if (source != null && ms - lastSeen > cfg.holdSeconds * 1000L) {
						source = null;
					}
				}
			} catch (Throwable e) {
				CoordGlitch.LOG.warn("Stream detection poll failed", e);
			}
			try {
				Thread.sleep(cfg.pollSeconds * 1000L);
			} catch (InterruptedException e) {
				return;
			}
		}
	}

	private String poll(GlitchConfig cfg) throws IOException {
		Set<String> names = new HashSet<>();
		ProcessHandle.allProcesses().forEach(ph -> ph.info().command().ifPresent(cmd -> {
			String lower = cmd.toLowerCase(Locale.ROOT);
			names.add(lower.substring(lower.lastIndexOf('\\') + 1));
		}));
		String appData = System.getenv().getOrDefault("APPDATA", "");

		if (cfg.detectObs && (names.contains("obs64.exe") || names.contains("obs32.exe") || names.contains("obs.exe"))) {
			Path dir = cfg.obsLogDir.isBlank() ? Paths.get(appData, "obs-studio", "logs") : Paths.get(cfg.obsLogDir);
			Path newest = newest(dir, ".txt");
			if (newest != null) {
				if (obsLog.follow(newest)) obs = new Signals.ObsState();
				obsLog.read(l -> obs.line(l));
				String live = obs.live(cfg.obsRecording, cfg.obsStreaming, cfg.obsReplayBuffer, cfg.obsVirtualCamera);
				if (live != null) return live;
			}
		} else {
			obsLog.forget(); // re-read from the top when OBS starts again
		}

		if (cfg.detectDiscord && (names.contains("discord.exe") || names.contains("discordptb.exe") || names.contains("discordcanary.exe"))) {
			// Stable, PTB and Canary each keep their own folder; follow whichever was written last.
			Path log = null;
			for (String flavour : new String[] { "discord", "discordptb", "discordcanary" }) {
				Path p = Paths.get(appData, flavour, "logs", "renderer_js.log");
				if (Files.isRegularFile(p) && (log == null || p.toFile().lastModified() > log.toFile().lastModified())) log = p;
			}
			if (log != null) {
				if (discordLog.follow(log)) discord = new Signals.DiscordState();
				discordLog.read(l -> discord.line(l));
				if (discord.streaming) return "Discord stream";
			}
		} else {
			discordLog.forget();
		}
		return null;
	}

	private static Path newest(Path dir, String suffix) throws IOException {
		if (!Files.isDirectory(dir)) return null;
		try (Stream<Path> files = Files.list(dir)) {
			return files.filter(f -> f.toString().endsWith(suffix))
					.max((a, b) -> Long.compare(a.toFile().lastModified(), b.toFile().lastModified()))
					.orElse(null);
		}
	}

	/**
	 * Follows one growing log file from where it was last read. Splits on '\n' bytes before
	 * decoding, so a UTF-8 character cut across two reads never garbles a line.
	 */
	private static final class LogTail {
		private Path file;
		private long offset;
		private final ByteArrayOutputStream partial = new ByteArrayOutputStream();

		/**
		 * Point at {@code f}; true if reading starts over (a different file, or this one
		 * truncated or rotated), so the caller's state must reset and replay.
		 */
		boolean follow(Path f) {
			if (f.equals(file) && f.toFile().length() >= offset) return false;
			file = f;
			offset = 0;
			partial.reset();
			return true;
		}

		void forget() {
			file = null;
		}

		void read(Consumer<String> lines) throws IOException {
			try (RandomAccessFile f = new RandomAccessFile(file.toFile(), "r")) {
				long len = f.length();
				f.seek(offset);
				byte[] buf = new byte[1 << 16];
				while (offset < len) {
					int n = f.read(buf, 0, (int) Math.min(buf.length, len - offset));
					if (n <= 0) break;
					offset += n;
					int from = 0;
					for (int i = 0; i < n; i++) {
						if (buf[i] == '\n') {
							partial.write(buf, from, i - from);
							lines.accept(partial.toString(StandardCharsets.UTF_8));
							partial.reset();
							from = i + 1;
						}
					}
					partial.write(buf, from, n - from);
				}
			}
		}
	}
}
