package net.skynet.music;

import net.skynet.common.SpinHooks;
import net.skynet.music.Config.SpinSong;
import net.skynet.music.audio.AudioPlayer;

public final class SpinSongs {
   public static final String[] KINDS = new String[]{"slayer", "diana", "hollows"};
   private static int active = -1;
   private static boolean pausedSpotify;
   private static boolean pausedSc;

   private SpinSongs() {
   }

   static void init() {
      SpinHooks.onStart = SpinSongs::start;
      SpinHooks.onEnd = SpinSongs::end;
   }

   private static void start(String kind) {
      SpinSong s = Config.D.spinSongs.get(kind);
      if (s != null && active < 0) {
         if (s.source == 1 && SoundCloud.I.connected()) {
            if (Spotify.I.playing()) {
               Spotify.I.toggle();
               pausedSpotify = true;
            }

            SoundCloud.I.spinStart(new Track(1, s.id, s.title, "", s.durationMs, "", true), s.startMs);
            active = 1;
         } else if (s.source == 0 && Spotify.I.connected()) {
            if (SoundCloud.I.playing()) {
               AudioPlayer.setPaused(true);
               pausedSc = true;
            }

            Spotify.I.spinStart(s.id, s.startMs);
            active = 0;
         }
      }
   }

   private static void end() {
      if (active == 1) {
         SoundCloud.I.spinEnd();
      } else if (active == 0) {
         Spotify.I.spinEnd();
      }

      active = -1;
      if (pausedSpotify) {
         pausedSpotify = false;
         if (!Spotify.I.playing()) {
            Spotify.I.toggle();
         }
      }

      if (pausedSc) {
         pausedSc = false;
         AudioPlayer.setPaused(false);
      }
   }

   static SpinSong fromCurrent(Library l) {
      Track t = l.now();
      if (t == null) {
         return null;
      }

      SpinSong s = new SpinSong();
      s.source = t.source();
      s.id = t.id();
      s.title = t.title() + (t.artist().isEmpty() ? "" : " – " + t.artist());
      s.durationMs = t.durationMs();
      s.startMs = l.positionMs();
      return s;
   }
}
