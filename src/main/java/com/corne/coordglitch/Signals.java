package com.corne.coordglitch;

/**
 * The parsing half of detection: line-by-line state machines over two programs' own logs.
 * Pure, so {@code check/} can feed them real lines.
 *
 * <h2>Discord - {@code %APPDATA%\discord\logs\renderer_js.log}</h2>
 * Your own Go Live (screen or window share) is logged as
 * <pre>
 * [startStreamWithSource] Starting stream for source id screen-handle:... and name Screen 1 ...
 * [RTCConnection(9748, stream)] Connecting to RTC server wss://...
 * ...
 * [RTCConnection(9748, stream)] Destroy RTCConnection
 * </pre>
 * The first {@code (…, stream)} connection after a start is <i>yours</i>; it ends when that
 * id is destroyed. Watching a friend's stream also opens {@code (…, stream)} connections, but
 * with no start line before them, so they never count. A restart of Discord
 * ({@code splashScreenPreload: signalReady}) clears everything, so a crash mid-stream can't
 * leave it stuck on. 
 *
 * <h2>OBS - {@code %APPDATA%\obs-studio\logs\<session>.txt}</h2>
 * OBS writes {@code ==== Recording Start ====} / {@code Stop}, {@code Streaming},
 * {@code Replay Buffer}, {@code Virtual Camera} and {@code Shutting down} markers as each
 * starts and stops, and flushes each line. The newest file is the running session.
 */
public final class Signals {

	private Signals() {}

	/** Whether you're streaming on Discord, built up line by line from its renderer log. */
	public static final class DiscordState {
		public boolean streaming;
		private boolean awaitingId;
		private String ownId;

		public void line(String line) {
			if (line.contains("splashScreenPreload: signalReady")) {
				streaming = awaitingId = false;
				ownId = null;
				return;
			}
			if (line.contains("[startStreamWithSource] Starting stream")) {
				streaming = true;
				awaitingId = true;
				ownId = null;
				return;
			}
			int i = line.indexOf("[RTCConnection(");
			if (i < 0) return;
			int end = line.indexOf(", stream)]", i);
			if (end < 0) return;
			String id = line.substring(i + "[RTCConnection(".length(), end);
			if (awaitingId && line.contains("Connecting to RTC server")) {
				ownId = id;
				awaitingId = false;
			} else if (id.equals(ownId) && line.contains("Destroy RTCConnection")) {
				streaming = false;
				ownId = null;
			}
		}
	}

	/** What one OBS session is doing, built up line by line from its log. */
	public static final class ObsState {
		public boolean recording, streaming, replayBuffer, virtualCamera;

		public void line(String line) {
			int i = line.indexOf("==== ");
			if (i < 0) return;
			String m = line.substring(i + 5);
			if (m.startsWith("Recording Start")) recording = true;
			else if (m.startsWith("Recording Stop")) recording = false;
			else if (m.startsWith("Streaming Start")) streaming = true;
			else if (m.startsWith("Streaming Stop")) streaming = false;
			else if (m.startsWith("Replay Buffer Start")) replayBuffer = true;
			else if (m.startsWith("Replay Buffer Stop")) replayBuffer = false;
			else if (m.startsWith("Virtual Camera Start")) virtualCamera = true;
			else if (m.startsWith("Virtual Camera Stop")) virtualCamera = false;
			else if (m.startsWith("Shutting down")) recording = streaming = replayBuffer = virtualCamera = false;
		}

		/** A short name for what's live, or null; only the kinds switched on count. */
		public String live(boolean rec, boolean stream, boolean replay, boolean vcam) {
			if (stream && streaming) return "OBS stream";
			if (rec && recording) return "OBS recording";
			if (vcam && virtualCamera) return "OBS virtual camera";
			if (replay && replayBuffer) return "OBS replay buffer";
			return null;
		}
	}
}
