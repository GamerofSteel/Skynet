package net.skynet.music;

public record Track(int source, String id, String title, String artist, long durationMs, String art, boolean playable) {
   public static final int SPOTIFY = 0;
   public static final int SOUNDCLOUD = 1;
}
