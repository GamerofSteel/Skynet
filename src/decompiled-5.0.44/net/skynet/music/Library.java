package net.skynet.music;

import java.util.List;
import java.util.function.Consumer;

public abstract class Library {
   public volatile List<Track> liked = List.of();
   public volatile List<Track> results = List.of();
   public volatile List<Track> opened = List.of();
   public volatile List<Library.Playlist> playlists = List.of();
   public volatile List<Library.Playlist> foundPlaylists = List.of();
   public volatile Consumer<Library.Playlist> onLinkPlaylist = p -> {};
   public volatile String openedName = "";
   public volatile String openedId = "";
   public volatile boolean loading = false;
   public volatile String status = "";

   public abstract String name();

   public abstract int color();

   public abstract boolean connected();

   public abstract void connect();

   public abstract void disconnect();

   public abstract void loadLiked();

   public abstract void loadPlaylists();

   public abstract void openPlaylist(Library.Playlist var1);

   public abstract void search(String var1);

   public abstract boolean isLink(String var1);

   public abstract void openLink(String var1);

   public abstract void play(Track var1, List<Track> var2, Library.Playlist var3);

   public abstract void playPlaylist(Library.Playlist var1);

   public abstract Track now();

   public abstract boolean playing();

   public abstract long positionMs();

   public abstract void toggle();

   public abstract void next();

   public abstract void prev();

   public abstract void seek(long var1);

   public abstract int volume();

   public abstract void setVolume(int var1);

   public abstract boolean shuffle();

   public abstract void setShuffle(boolean var1);

   public abstract String where();

   public void tick() {
   }

   public record Playlist(String id, String name, int count, String art) {
   }
}
