package net.skynet.music;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import net.skynet.music.audio.AudioPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SoundCloud extends Library {
   public static final SoundCloud I = new SoundCloud();
   private static final String API = "https://api.soundcloud.com";
   private static final String TOKEN = "https://secure.soundcloud.com/oauth/token";
   private volatile Track now;
   private volatile List<Track> queue = List.of();
   private volatile int index = -1;
   private volatile boolean shuffle;
   private final Random rng = new Random();
   private int failsInRow = 0;
   private final Map<String, SoundCloud.Stream> streams = new ConcurrentHashMap<>();
   private static final long STREAM_TTL = 90000L;
   private volatile int nextIdx = -1;
   private volatile boolean userPick = false;
   private volatile int resumes = 0;
   private volatile long lastPrefetch = 0L;
   private volatile boolean inSpin;
   private volatile boolean spinWasPlaying;
   private volatile Track spinBack;
   private volatile long spinPos;

   private SoundCloud() {
      AudioPlayer.auth = u -> "api.soundcloud.com".equalsIgnoreCase(u.getHost()) && !Config.D.scAccess.isEmpty() ? "OAuth " + Config.D.scAccess : null;
   }

   @Override
   public String name() {
      return "SoundCloud";
   }

   @Override
   public int color() {
      return -43776;
   }

   @Override
   public boolean connected() {
      return !Config.D.scRefresh.isEmpty() || !Config.D.scAccess.isEmpty();
   }

   @Override
   public void connect() {
      String cid = Config.D.scClientId.trim();
      String sec = Config.D.scSecret.trim();
      if (!cid.isEmpty() && !sec.isEmpty()) {
         OAuth.Pkce p = OAuth.pkce();
         String url = "https://secure.soundcloud.com/authorize?response_type=code&client_id="
            + Http.enc(cid)
            + "&redirect_uri="
            + Http.enc("http://127.0.0.1:43819/callback")
            + "&code_challenge_method=S256&code_challenge="
            + p.challenge()
            + "&state="
            + p.state();
         this.status = Theme.tr("Warte auf Anmeldung im Browser…", "Waiting for browser login…");
         OAuth.begin(
            url,
            p,
            "SoundCloud",
            code -> {
               if (code == null) {
                  this.status = Theme.tr("Anmeldung abgebrochen.", "Login cancelled.");
               } else {
                  Map<String, String> f = new LinkedHashMap<>();
                  f.put("grant_type", "authorization_code");
                  f.put("client_id", cid);
                  f.put("client_secret", sec);
                  f.put("redirect_uri", "http://127.0.0.1:43819/callback");
                  f.put("code_verifier", p.verifier());
                  f.put("code", code);
                  if (this.takeTokens(Http.postForm("https://secure.soundcloud.com/oauth/token", f))) {
                     Http.Res me = this.api("GET", "/me");
                     Config.D.scUser = me.ok() ? Http.str(me.json(), "username") : "";
                     Config.save();
                     this.status = "";
                     MusicClient.msg(
                        Theme.tr("§a✔ SoundCloud verbunden", "§a✔ SoundCloud connected") + (Config.D.scUser.isEmpty() ? "" : " §7(" + Config.D.scUser + ")")
                     );
                     this.loadLiked();
                     this.loadPlaylists();
                  }
               }
            }
         );
      } else {
         this.status = Theme.tr(
            "Trage zuerst Client ID und Client Secret von SoundCloud ein (Einstellungen).", "Enter your SoundCloud Client ID and Secret first (settings)."
         );
      }
   }

   @Override
   public void disconnect() {
      AudioPlayer.stop();
      Config.D.scAccess = Config.D.scRefresh = Config.D.scUser = "";
      Config.D.scExpires = 0L;
      Config.save();
      this.now = null;
      this.queue = List.of();
      this.index = -1;
      this.liked = this.results = this.opened = List.of();
      this.playlists = List.of();
      this.status = Theme.tr("Abgemeldet.", "Logged out.");
   }

   private boolean takeTokens(Http.Res r) {
      if (r.ok()) {
         JsonObject j = r.json();
         Config.D.scAccess = Http.str(j, "access_token");
         String rt = Http.str(j, "refresh_token");
         if (!rt.isEmpty()) {
            Config.D.scRefresh = rt;
         }

         Config.D.scExpires = System.currentTimeMillis() + Math.max(60L, Http.num(j, "expires_in")) * 1000L;
         Config.save();
         return true;
      } else {
         String err = Http.str(r.json(), "error_description");
         if (err.isEmpty()) {
            err = Http.str(r.json(), "error");
         }

         this.status = "SoundCloud: " + (err.isEmpty() ? "HTTP " + r.code() : err);
         if ((r.code() == 400 || r.code() == 401) && Http.str(r.json(), "error").equals("invalid_grant")) {
            Config.D.scRefresh = "";
            Config.D.scAccess = "";
            Config.save();
            this.status = Theme.tr("SoundCloud-Anmeldung abgelaufen – bitte neu verbinden.", "SoundCloud login expired – please reconnect.");
         }

         return false;
      }
   }

   private synchronized boolean ensureToken(boolean force) {
      if (!force && !Config.D.scAccess.isEmpty() && System.currentTimeMillis() < Config.D.scExpires - 60000L) {
         return true;
      } else if (!Config.D.scRefresh.isEmpty()) {
         Map<String, String> f = new LinkedHashMap<>();
         f.put("grant_type", "refresh_token");
         f.put("client_id", Config.D.scClientId.trim());
         f.put("client_secret", Config.D.scSecret.trim());
         f.put("refresh_token", Config.D.scRefresh);
         return this.takeTokens(Http.postForm("https://secure.soundcloud.com/oauth/token", f));
      } else {
         return !Config.D.scAccess.isEmpty() && !force;
      }
   }

   private Http.Res api(String method, String path) {
      if (!this.ensureToken(false)) {
         return new Http.Res(401, "");
      }

      String url = path.startsWith("http") ? path : "https://api.soundcloud.com" + path;
      Http.Res r = Http.send(method, url, "OAuth " + Config.D.scAccess, null, null);
      if (r.code() == 401 && this.ensureToken(true)) {
         r = Http.send(method, url, "OAuth " + Config.D.scAccess, null, null);
      }

      if (r.code() == 429) {
         this.status = Theme.tr("SoundCloud: Tageslimit erreicht – später nochmal.", "SoundCloud: rate limit reached – try again later.");
      } else if (!r.ok() && r.code() != 404) {
         this.status = "SoundCloud: HTTP " + r.code();
      }

      return r;
   }

   static Track track(JsonObject o) {
      JsonObject user = Http.obj(o, "user");
      String art = Http.str(o, "artwork_url");
      if (art.isEmpty() && user != null) {
         art = Http.str(user, "avatar_url");
      }

      art = art.replace("-large.", "-t200x200.");
      String urn = Http.str(o, "urn");
      if (urn.isEmpty()) {
         urn = "soundcloud:tracks:" + Http.str(o, "id");
      }

      String access = Http.str(o, "access");
      boolean playable = (access.isEmpty() || access.equals("playable")) && (!o.has("streamable") || Http.bool(o, "streamable"));
      return new Track(1, urn, Http.str(o, "title"), user == null ? "" : Http.str(user, "username"), Http.num(o, "duration"), art, playable);
   }

   private List<JsonObject> pages(String first, int maxPages) {
      List<JsonObject> out = new ArrayList<>();
      String next = first;

      for (int p = 0; p < maxPages && next != null && !next.isEmpty(); p++) {
         Http.Res r = this.api("GET", next);
         if (!r.ok()) {
            break;
         }

         JsonElement e = r.raw();
         JsonArray arr = null;
         next = null;
         if (e != null && e.isJsonArray()) {
            arr = e.getAsJsonArray();
         } else if (e != null && e.isJsonObject()) {
            arr = e.getAsJsonObject().getAsJsonArray("collection");
            next = Http.str(e.getAsJsonObject(), "next_href");
         }

         if (arr != null) {
            for (JsonElement x : arr) {
               if (x.isJsonObject()) {
                  JsonObject o = x.getAsJsonObject();
                  JsonObject inner = Http.obj(o, "track");
                  out.add(inner != null ? inner : o);
               }
            }
         }
      }

      return out;
   }

   @Override
   public void loadLiked() {
      if (this.connected()) {
         this.loading = true;
         Http.POOL.submit(() -> {
            List<Track> out = new ArrayList<>();

            for (JsonObject o : this.pages("/me/likes/tracks?limit=100&linked_partitioning=true&access=playable,preview,blocked", 5)) {
               out.add(track(o));
            }

            this.liked = out;
            this.loading = false;
         });
      }
   }

   @Override
   public void loadPlaylists() {
      if (this.connected()) {
         this.loading = true;
         Http.POOL.submit(() -> {
            List<Library.Playlist> out = new ArrayList<>();

            for (JsonObject o : this.pages("/me/playlists?limit=50&linked_partitioning=true&show_tracks=false", 4)) {
               String urn = Http.str(o, "urn");
               if (urn.isEmpty()) {
                  urn = "soundcloud:playlists:" + Http.str(o, "id");
               }

               String art = Http.str(o, "artwork_url").replace("-large.", "-t200x200.");
               out.add(new Library.Playlist(urn, Http.str(o, "title"), (int)Http.num(o, "track_count"), art));
            }

            this.playlists = out;
            this.loading = false;
         });
      }
   }

   @Override
   public void openPlaylist(Library.Playlist p) {
      this.openedName = p.name();
      this.openedId = p.id();
      this.opened = List.of();
      this.loading = true;
      Http.POOL.submit(() -> {
         List<Track> out = new ArrayList<>();

         for (JsonObject o : this.pages("/playlists/" + p.id() + "/tracks?limit=100&linked_partitioning=true&access=playable,preview,blocked", 6)) {
            out.add(track(o));
         }

         if (p.id().equals(this.openedId)) {
            this.opened = out;
         }

         this.loading = false;
      });
   }

   @Override
   public void search(String q) {
      if (this.connected() && !q.isBlank()) {
         this.loading = true;
         Http.POOL.submit(() -> {
            List<Track> out = new ArrayList<>();

            for (JsonObject o : this.pages("/tracks?q=" + Http.enc(q) + "&access=playable&limit=40&linked_partitioning=true", 1)) {
               out.add(track(o));
            }

            this.results = out;
            List<Library.Playlist> pls = new ArrayList<>();

            for (JsonObject o : this.pages("/playlists?q=" + Http.enc(q) + "&show_tracks=false&limit=30&linked_partitioning=true", 1)) {
               pls.add(playlist(o));
            }

            this.foundPlaylists = pls;
            this.loading = false;
         });
      }
   }

   private static Library.Playlist playlist(JsonObject o) {
      String urn = Http.str(o, "urn");
      if (urn.isEmpty()) {
         urn = "soundcloud:playlists:" + Http.str(o, "id");
      }

      String art = Http.str(o, "artwork_url");
      JsonObject user = Http.obj(o, "user");
      if (art.isEmpty() && user != null) {
         art = Http.str(user, "avatar_url");
      }

      String name = Http.str(o, "title");
      String by = user == null ? "" : Http.str(user, "username");
      if (!by.isEmpty() && !by.equals(Config.D.scUser)) {
         name = name + " · " + by;
      }

      return new Library.Playlist(urn, name, (int)Http.num(o, "track_count"), art.replace("-large.", "-t200x200."));
   }

   @Override
   public boolean isLink(String q) {
      String s = q.trim().toLowerCase(Locale.ROOT);
      return s.contains("soundcloud.com/") || s.startsWith("soundcloud:playlists:") || s.startsWith("soundcloud:tracks:") || s.contains("on.soundcloud.com");
   }

   @Override
   public void openLink(String q) {
      if (this.connected()) {
         String s = q.trim();
         this.loading = true;
         Http.POOL.submit(() -> {
            JsonObject o;
            if (s.startsWith("soundcloud:")) {
               Http.Res r = this.api("GET", (s.startsWith("soundcloud:playlists:") ? "/playlists/" : "/tracks/") + s);
               o = r.ok() ? r.json() : null;
            } else {
               String url = s.startsWith("http") ? s : "https://" + s;
               Http.Res r = this.api("GET", "/resolve?url=" + Http.enc(url));
               o = r.ok() ? r.json() : null;
            }

            this.loading = false;
            if (o == null) {
               this.status = Theme.tr("Link nicht gefunden (privat oder gelöscht?).", "Link not found (private or deleted?).");
            } else {
               String kind = Http.str(o, "kind");
               if (kind.equals("track")) {
                  Track t = track(o);
                  this.play(t, List.of(t), null);
               } else if (!kind.equals("playlist") && !kind.equals("system-playlist")) {
                  this.status = Theme.tr("Dieser Link ist weder Titel noch Playlist.", "This link is neither a track nor a playlist.");
               } else {
                  this.onLinkPlaylist.accept(playlist(o));
               }
            }
         });
      }
   }

   @Override
   public void play(Track t, List<Track> list, Library.Playlist from) {
      List<Track> q = list != null && !list.isEmpty() ? List.copyOf(list) : List.of(t);
      this.queue = q;
      this.index = Math.max(0, q.indexOf(t));
      this.failsInRow = 0;
      this.userPick = true;
      this.start(t);
   }

   @Override
   public void playPlaylist(Library.Playlist p) {
      Http.POOL.submit(() -> {
         List<Track> out = new ArrayList<>();

         for (JsonObject o : this.pages("/playlists/" + p.id() + "/tracks?limit=100&linked_partitioning=true&access=playable", 6)) {
            out.add(track(o));
         }

         out.removeIf(t -> !t.playable());
         if (out.isEmpty()) {
            this.status = Theme.tr("Keine abspielbaren Titel in dieser Playlist.", "No playable tracks in this playlist.");
         } else {
            Track first = this.shuffle ? out.get(this.rng.nextInt(out.size())) : out.get(0);
            this.play(first, out, p);
         }
      });
   }

   private void start(Track t) {
      if (this.now != t) {
         this.resumes = 0;
      }

      this.now = t;
      Config.D.source = 1;
      if (Config.D.announce) {
         MusicClient.nowPlaying(t);
      }

      if (!t.playable()) {
         this.status = Theme.tr("„" + t.title() + "“ gibt SoundCloud nur als Vorschau frei.", "SoundCloud only offers a preview of \"" + t.title() + "\".");
      }

      AudioPlayer.stop();
      SoundCloud.Stream pre = this.streams.get(t.id());
      if (pre != null && System.currentTimeMillis() - pre.at() < 90000L) {
         this.begin(t, pre);
      } else {
         Http.POOL.submit(() -> {
            SoundCloud.Stream st = this.resolve(t);
            if (st == null) {
               this.failed(t);
            } else if (this.now == t) {
               this.begin(t, st);
            }
         });
      }
   }

   private SoundCloud.Stream resolve(Track t) {
      Http.Res r = this.api("GET", "/tracks/" + t.id() + "/streams");
      if (!r.ok()) {
         if (this.now == t) {
            this.status = Theme.tr("Stream nicht verfügbar", "Stream unavailable") + " (HTTP " + r.code() + ")";
         }

         return null;
      } else {
         JsonObject s = r.json();
         String mp3 = Http.str(s, "http_mp3_128_url");
         if (mp3.isEmpty()) {
            mp3 = Http.str(s, "preview_mp3_128_url");
         }

         String url;
         AudioPlayer.Kind kind;
         if ((url = Http.str(s, "hls_aac_160_url")).isEmpty() && (url = Http.str(s, "hls_aac_96_url")).isEmpty()) {
            url = mp3;
            if (mp3.isEmpty()) {
               LoggerFactory.getLogger("SkyNet-Music").warn("SkyNet Music: kein Stream für {} – Felder: {}", t.id(), s.keySet());
               if (this.now == t) {
                  this.status = Theme.tr("Kein abspielbarer Stream für diesen Titel.", "No playable stream for this track.");
               }

               return null;
            }

            kind = AudioPlayer.Kind.MP3;
            mp3 = "";
            if (url.equals(Http.str(s, "preview_mp3_128_url")) && Config.D.skipPreviews && this.now == t && !this.userPick && this.queue.size() > 1) {
               this.status = Theme.tr("„" + t.title() + "“ nur als Vorschau – übersprungen.", "\"" + t.title() + "\" is preview only – skipped.");
               this.failsInRow = 0;
               return null;
            }
         } else {
            kind = AudioPlayer.Kind.HLS_AAC;
         }

         SoundCloud.Stream st = new SoundCloud.Stream(url, kind, mp3, System.currentTimeMillis());
         this.streams.put(t.id(), st);
         return st;
      }
   }

   private void begin(Track t, SoundCloud.Stream st) {
      this.streams.remove(t.id());
      this.status = "";
      AudioPlayer.play(st.url(), st.kind(), t.durationMs(), ok -> {
         if (this.now == t) {
            if (ok) {
               this.failsInRow = 0;
               this.advance(1, true);
            } else {
               long pos = AudioPlayer.position();
               if (!st.alt().isEmpty() && pos < 1000L) {
                  this.begin(t, new SoundCloud.Stream(st.alt(), AudioPlayer.Kind.MP3, "", System.currentTimeMillis()));
               } else if (pos >= 1000L && this.resumes++ < 3) {
                  SoundCloud.LoggerHolder.LOG.info("SkyNet Music: setze {} bei {} ms fort ({})", t.id(), pos, AudioPlayer.error());
                  Http.POOL.submit(() -> {
                     SoundCloud.Stream fresh = this.resolve(t);
                     if (fresh != null && this.now == t) {
                        this.begin(t, fresh);
                        AudioPlayer.seek(pos);
                     } else {
                        if (this.now == t) {
                           this.failed(t);
                        }
                     }
                  });
               } else {
                  this.status = Theme.tr("Wiedergabe-Fehler: ", "Playback error: ") + AudioPlayer.error();
                  this.failed(t);
               }
            }
         }
      });
      this.nextIdx = -1;
      this.lastPrefetch = 0L;
   }

   public void spinStart(Track t, long startMs) {
      if (!this.inSpin) {
         this.inSpin = true;
         this.spinBack = this.now;
         this.spinPos = this.positionMs();
         this.spinWasPlaying = this.playing();
         this.now = null;
         AudioPlayer.stop();
         Http.POOL.submit(() -> {
            SoundCloud.Stream st = this.resolve(t);
            if (st != null && this.inSpin) {
               AudioPlayer.play(st.url(), st.kind(), t.durationMs(), ok -> {});
               if (startMs > 0L) {
                  AudioPlayer.seek(startMs);
               }
            }
         });
      }
   }

   public void spinEnd() {
      if (this.inSpin) {
         this.inSpin = false;
         AudioPlayer.stop();
         Track b = this.spinBack;
         this.spinBack = null;
         if (b != null) {
            this.now = b;
            if (this.spinWasPlaying) {
               long pos = this.spinPos;
               Http.POOL.submit(() -> {
                  SoundCloud.Stream st = this.resolve(b);
                  if (st != null && this.now == b) {
                     this.begin(b, st);
                     if (pos > 0L) {
                        AudioPlayer.seek(pos);
                     }
                  }
               });
            }
         }
      }
   }

   private int peekNext() {
      List<Track> q = this.queue;
      if (q.size() < 2) {
         return -1;
      }

      if (this.nextIdx < 0 || this.nextIdx >= q.size()) {
         int i;
         if (this.shuffle) {
            do {
               i = this.rng.nextInt(q.size());
            } while (i == this.index);
         } else {
            i = this.index + 1 >= q.size() ? 0 : this.index + 1;
         }

         this.nextIdx = i;
      }

      return this.nextIdx;
   }

   @Override
   public void tick() {
      if (this.now != null && AudioPlayer.active() && System.currentTimeMillis() - this.lastPrefetch >= 60000L) {
         this.lastPrefetch = System.currentTimeMillis();
         int i = this.peekNext();
         if (i >= 0) {
            Track n = this.queue.get(i);
            if (n.playable()) {
               Http.POOL.submit(() -> this.resolve(n));
            }
         }
      }
   }

   private void failed(Track t) {
      if (this.now == t) {
         if (++this.failsInRow < Math.min(8, this.queue.size()) && this.queue.size() > 1) {
            this.advance(1, true);
         } else {
            this.failsInRow = 0;
         }
      }
   }

   private void advance(int dir, boolean auto) {
      List<Track> q = this.queue;
      if (!q.isEmpty()) {
         int i;
         if (dir <= 0 || this.peekNext() < 0 || auto && !this.shuffle && this.index + 1 >= q.size()) {
            if (this.shuffle && q.size() > 1) {
               do {
                  i = this.rng.nextInt(q.size());
               } while (i == this.index);
            } else {
               i = this.index + dir;
            }
         } else {
            i = this.peekNext();
         }

         if (i < 0) {
            i = 0;
         }

         if (i >= q.size()) {
            if (auto) {
               this.now = null;
               return;
            }

            i = 0;
         }

         if (Config.D.skipPreviews) {
            int step = dir < 0 ? -1 : 1;

            for (int n = 0; n < q.size() && !q.get(i).playable(); n++) {
               i = Math.floorMod(i + step, q.size());
            }

            if (!q.get(i).playable()) {
               this.status = Theme.tr("Nur Vorschau-Titel in dieser Liste.", "Only preview tracks in this list.");
               return;
            }
         }

         this.index = i;
         this.userPick = false;
         this.start(q.get(i));
      }
   }

   @Override
   public Track now() {
      return this.now;
   }

   @Override
   public boolean playing() {
      return this.now != null && AudioPlayer.active() && !AudioPlayer.paused();
   }

   @Override
   public long positionMs() {
      return this.now == null ? 0L : AudioPlayer.position();
   }

   @Override
   public void toggle() {
      if (this.now == null) {
         List<Track> l = this.liked.isEmpty() ? this.results : this.liked;
         if (!l.isEmpty()) {
            this.play(l.get(0), l, null);
         }
      } else if (!AudioPlayer.active()) {
         this.start(this.now);
      } else {
         AudioPlayer.setPaused(!AudioPlayer.paused());
      }
   }

   @Override
   public void next() {
      this.failsInRow = 0;
      this.advance(1, false);
   }

   @Override
   public void prev() {
      if (this.positionMs() > 4000L && this.now != null) {
         AudioPlayer.seek(0L);
      } else {
         this.failsInRow = 0;
         if (this.shuffle) {
            if (this.now != null) {
               this.start(this.now);
            }
         } else {
            this.advance(-1, false);
         }
      }
   }

   @Override
   public void seek(long ms) {
      if (AudioPlayer.active()) {
         AudioPlayer.seek(ms);
      }
   }

   @Override
   public int volume() {
      return Config.D.volume;
   }

   @Override
   public void setVolume(int v) {
      Config.D.volume = Math.max(0, Math.min(100, v));
   }

   @Override
   public boolean shuffle() {
      return this.shuffle;
   }

   @Override
   public void setShuffle(boolean on) {
      this.shuffle = on;
      this.nextIdx = -1;
      this.lastPrefetch = 0L;
   }

   @Override
   public String where() {
      int n = this.queue.size();
      return Theme.tr("im Spiel", "in game") + (n > 1 ? " · " + (this.index + 1) + "/" + n : "");
   }

   private static final class LoggerHolder {
      static final Logger LOG = LoggerFactory.getLogger("SkyNet-Music");
   }

   private record Stream(String url, AudioPlayer.Kind kind, String alt, long at) {
   }
}
