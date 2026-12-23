package net.skynet.music;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Spotify extends Library {
   public static final Spotify I = new Spotify();
   private static final String API = "https://api.spotify.com/v1";
   private static final String SCOPES = "user-read-playback-state user-modify-playback-state user-read-currently-playing user-library-read playlist-read-private playlist-read-collaborative";
   private volatile Track now;
   private volatile boolean playing;
   private volatile boolean shuffle;
   private volatile long progress;
   private volatile long progressAt;
   private volatile long lastPoll;
   /** bis dahin nicht von selbst abfragen (HTTP 429) */
   private volatile long limited = 0L;
   private volatile int volume = -1;
   private volatile String device = "";
   private final AtomicBoolean polling = new AtomicBoolean();
   private final AtomicBoolean queueing = new AtomicBoolean();
   public volatile String contextUri = "";
   public volatile List<Track> upNext = List.of();
   public volatile String queueFor = "";
   private volatile long lastQueue = 0L;
   private String lastId = "";
   private static final Pattern LINK = Pattern.compile(
      "(?:open\\.spotify\\.com/(?:intl-[a-z]{2}/)?(playlist|album|track)/|spotify:(playlist|album|track):)([A-Za-z0-9]{10,40})"
   );
   private volatile boolean inSpin;
   private volatile boolean spinWasPlaying;
   private volatile String spinCtx = "";
   private volatile Track spinBack;
   private volatile long spinPos;
   private volatile boolean spinQueued;
   private volatile Future<?> spinTask;
   private volatile long volHold = 0L;
   private final AtomicBoolean volSending = new AtomicBoolean();

   private Spotify() {
   }

   @Override
   public String name() {
      return "Spotify";
   }

   @Override
   public int color() {
      return -14756000;
   }

   @Override
   public boolean connected() {
      return !Config.D.spRefresh.isEmpty();
   }

   @Override
   public void connect() {
      String cid = Config.D.spClientId.trim();
      if (cid.isEmpty()) {
         this.status = Theme.tr("Trage zuerst deine Spotify Client ID ein (Einstellungen).", "Enter your Spotify Client ID first (settings).");
      } else if (!cid.matches("[0-9a-fA-F]{32}")) {
         this.status = Theme.tr(
            "Das ist keine Spotify Client ID ("
               + cid.length()
               + " Zeichen). Sie hat genau 32 Zeichen aus 0-9 und a-f – im Dashboard unter Settings → Basic Information.",
            "That is not a Spotify Client ID ("
               + cid.length()
               + " chars). It has exactly 32 characters of 0-9 and a-f – dashboard → Settings → Basic Information."
         );
         MusicClient.msg("§c" + this.status);
      } else {
         OAuth.Pkce p = OAuth.pkce();
         String url = "https://accounts.spotify.com/authorize?response_type=code&client_id="
            + Http.enc(cid)
            + "&scope="
            + Http.enc(
               "user-read-playback-state user-modify-playback-state user-read-currently-playing user-library-read playlist-read-private playlist-read-collaborative"
            )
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
            "Spotify",
            code -> {
               if (code == null) {
                  this.status = Theme.tr("Anmeldung abgebrochen.", "Login cancelled.");
               } else {
                  Map<String, String> f = new LinkedHashMap<>();
                  f.put("grant_type", "authorization_code");
                  f.put("code", code);
                  f.put("redirect_uri", "http://127.0.0.1:43819/callback");
                  f.put("client_id", cid);
                  f.put("code_verifier", p.verifier());
                  if (this.takeTokens(Http.postForm("https://accounts.spotify.com/api/token", f))) {
                     Http.Res me = this.api("GET", "/me", null);
                     Config.D.spUser = me.ok() ? firstNonEmpty(Http.str(me.json(), "display_name"), Http.str(me.json(), "id")) : "";
                     Config.save();
                     this.status = "";
                     MusicClient.msg(
                        Theme.tr("§a✔ Spotify verbunden", "§a✔ Spotify connected") + (Config.D.spUser.isEmpty() ? "" : " §7(" + Config.D.spUser + ")")
                     );
                     this.loadLiked();
                     this.loadPlaylists();
                  }
               }
            }
         );
      }
   }

   @Override
   public void disconnect() {
      Config.D.spAccess = Config.D.spRefresh = Config.D.spUser = "";
      Config.D.spExpires = 0L;
      Config.save();
      this.now = null;
      this.playing = false;
      this.liked = this.results = this.opened = List.of();
      this.playlists = List.of();
      this.status = Theme.tr("Abgemeldet.", "Logged out.");
   }

   private boolean takeTokens(Http.Res r) {
      if (!r.ok()) {
         String err = Http.str(r.json(), "error_description");
         this.status = "Spotify: " + (err.isEmpty() ? "HTTP " + r.code() : err);
         if (r.code() == 400 && Http.str(r.json(), "error").equals("invalid_grant") && !Config.D.spRefresh.isEmpty()) {
            Config.D.spRefresh = "";
            Config.save();
            this.status = Theme.tr("Spotify-Anmeldung abgelaufen – bitte neu verbinden.", "Spotify login expired – please reconnect.");
         }

         return false;
      } else {
         JsonObject j = r.json();
         Config.D.spAccess = Http.str(j, "access_token");
         String rt = Http.str(j, "refresh_token");
         if (!rt.isEmpty()) {
            Config.D.spRefresh = rt;
         }

         Config.D.spExpires = System.currentTimeMillis() + Math.max(60L, Http.num(j, "expires_in")) * 1000L;
         Config.save();
         return true;
      }
   }

   private synchronized boolean ensureToken(boolean force) {
      if (Config.D.spRefresh.isEmpty()) {
         return false;
      }

      if (!force && !Config.D.spAccess.isEmpty() && System.currentTimeMillis() < Config.D.spExpires - 60000L) {
         return true;
      }

      Map<String, String> f = new LinkedHashMap<>();
      f.put("grant_type", "refresh_token");
      f.put("refresh_token", Config.D.spRefresh);
      f.put("client_id", Config.D.spClientId.trim());
      return this.takeTokens(Http.postForm("https://accounts.spotify.com/api/token", f));
   }

   private Http.Res api(String method, String path, String json) {
      if (!this.ensureToken(false)) {
         return new Http.Res(401, "");
      }

      Http.Res r = Http.send(
         method,
         path.startsWith("http") ? path : "https://api.spotify.com/v1" + path,
         "Bearer " + Config.D.spAccess,
         "application/json",
         json == null && !method.equals("GET") ? "" : json
      );
      if (r.code() == 401 && this.ensureToken(true)) {
         r = Http.send(
            method,
            path.startsWith("http") ? path : "https://api.spotify.com/v1" + path,
            "Bearer " + Config.D.spAccess,
            "application/json",
            json == null && !method.equals("GET") ? "" : json
         );
      }

      if (r.code() == 429) {
         this.limited = System.currentTimeMillis() + 30000L;
         this.status = Theme.tr("Spotify: zu viele Anfragen – kurz warten.", "Spotify: too many requests – wait a moment.");
      }

      return r;
   }

   private void control(String method, String path, String json) {
      Http.POOL.submit(() -> {
         Http.Res r = this.api(method, path, json);
         if (r.code() == 404 && this.transferToAnyDevice()) {
            r = this.api(method, path, json);
         }

         this.explain(r);

         try {
            Thread.sleep(350L);
         } catch (InterruptedException var6) {
         }

         this.poll();
      });
   }

   private void explain(Http.Res r) {
      if (!r.ok() && r.code() != 429) {
         String reason = Http.str(Http.obj(r.json(), "error") == null ? new JsonObject() : Http.obj(r.json(), "error"), "reason");
         if (r.code() == 403 && reason.contains("PREMIUM")) {
            this.status = Theme.tr("Spotify erlaubt Steuern nur mit Premium.", "Spotify only allows control with Premium.");
         } else if (r.code() == 403) {
            this.status = Theme.tr(
               "Spotify: nicht erlaubt (Premium? Im Dashboard als Nutzer eingetragen?)", "Spotify: not allowed (Premium? Added as user in the dashboard?)"
            );
         } else if (r.code() == 404) {
            this.status = Theme.tr("Kein Spotify-Gerät gefunden – öffne Spotify auf PC oder Handy.", "No Spotify device found – open Spotify on PC or phone.");
         } else if (r.code() == 401) {
            this.status = Theme.tr("Spotify: bitte neu verbinden.", "Spotify: please reconnect.");
         } else {
            this.status = "Spotify: HTTP " + r.code();
         }
      } else {
         if (r.ok()) {
            this.status = "";
         }
      }
   }

   private boolean transferToAnyDevice() {
      Http.Res d = this.api("GET", "/me/player/devices", null);
      if (!d.ok()) {
         return false;
      }

      JsonArray arr = d.json().getAsJsonArray("devices");
      if (arr != null && !arr.isEmpty()) {
         JsonObject best = arr.get(0).getAsJsonObject();

         for (JsonElement e : arr) {
            if (Http.str(e.getAsJsonObject(), "type").equalsIgnoreCase("Computer")) {
               best = e.getAsJsonObject();
               break;
            }
         }

         Http.Res t = this.api("PUT", "/me/player", "{\"device_ids\":[\"" + Http.str(best, "id") + "\"],\"play\":false}");

         try {
            Thread.sleep(600L);
         } catch (InterruptedException var6) {
         }

         return t.ok();
      } else {
         return false;
      }
   }

   @Override
   public void tick() {
      if (this.connected() && System.currentTimeMillis() >= this.limited) {
         long iv = MusicScreen.isOpen() ? 1000L : (Config.D.hud && Config.D.source == 0 ? 3000L : 8000L);
         if (System.currentTimeMillis() - this.lastPoll >= iv && this.polling.compareAndSet(false, true)) {
            this.lastPoll = System.currentTimeMillis();
            Http.POOL.submit(() -> {
               try {
                  this.poll();
               } finally {
                  this.polling.set(false);
               }
            });
         }

         if (MusicScreen.isOpen()
            && !this.queueFor.isEmpty()
            && this.queueFor.equals(this.contextUri)
            && System.currentTimeMillis() - this.lastQueue >= 4000L
            && this.queueing.compareAndSet(false, true)) {
            this.lastQueue = System.currentTimeMillis();
            Http.POOL.submit(() -> {
               try {
                  this.loadQueue();
               } finally {
                  this.queueing.set(false);
               }
            });
         }
      }
   }

   private void loadQueue() {
      Http.Res r = this.api("GET", "/me/player/queue", null);
      if (r.ok()) {
         List<Track> out = new ArrayList<>();
         JsonObject cur = Http.obj(r.json(), "currently_playing");
         if (cur != null) {
            out.add(track(cur));
         }

         JsonArray q = r.json().getAsJsonArray("queue");
         if (q != null) {
            for (JsonElement e : q) {
               if (e.isJsonObject()) {
                  out.add(track(e.getAsJsonObject()));
               }
            }
         }

         this.upNext = out;
      }
   }

   private void poll() {
      Http.Res r = this.api("GET", "/me/player?additional_types=episode", null);
      if (r.code() != 204 && (!r.ok() || !r.body().isBlank())) {
         if (r.ok()) {
            JsonObject j = r.json();
            this.playing = Http.bool(j, "is_playing");
            this.shuffle = Http.bool(j, "shuffle_state");
            this.progress = Http.num(j, "progress_ms");
            this.progressAt = System.currentTimeMillis();
            JsonObject ctx = Http.obj(j, "context");
            String cu = ctx == null ? "" : Http.str(ctx, "uri");
            if (!cu.equals(this.contextUri)) {
               this.contextUri = cu;
               this.upNext = List.of();
               this.lastQueue = 0L;
            }

            JsonObject dev = Http.obj(j, "device");
            if (dev != null && System.currentTimeMillis() < this.volHold) {
               this.device = Http.str(dev, "name");
            } else if (dev != null) {
               this.device = Http.str(dev, "name");
               this.volume = dev.has("volume_percent") && !dev.get("volume_percent").isJsonNull() ? (int)Http.num(dev, "volume_percent") : -1;
            }

            JsonObject item = Http.obj(j, "item");
            Track t = item == null ? null : track(item);
            this.now = t;
            if (t != null && !t.id().equals(this.lastId)) {
               this.lastId = t.id();
               if (Config.D.announce && Config.D.source == 0) {
                  MusicClient.nowPlaying(t);
               }
            }
         }
      } else {
         this.playing = false;
         this.device = "";
      }
   }

   private static Track track(JsonObject o) {
      StringBuilder sb = new StringBuilder();
      JsonArray as = o.getAsJsonArray("artists");
      if (as != null) {
         for (JsonElement e : as) {
            if (sb.length() > 0) {
               sb.append(", ");
            }

            sb.append(Http.str(e.getAsJsonObject(), "name"));
         }
      }

      String artist = sb.toString();
      String art = "";
      JsonObject album = Http.obj(o, "album");
      JsonArray imgs = album != null ? album.getAsJsonArray("images") : o.getAsJsonArray("images");
      if (album == null) {
         JsonObject show = Http.obj(o, "show");
         if (show != null) {
            artist = Http.str(show, "name");
            imgs = show.getAsJsonArray("images");
         }
      }

      if (imgs != null && !imgs.isEmpty()) {
         art = Http.str(imgs.get(0).getAsJsonObject(), "url");

         for (JsonElement e : imgs) {
            JsonObject im = e.getAsJsonObject();
            if (Http.num(im, "width") >= 64L) {
               art = Http.str(im, "url");
            }
         }
      }

      return new Track(
         0, Http.str(o, "uri"), Http.str(o, "name"), artist, Http.num(o, "duration_ms"), art, !o.has("is_playable") || Http.bool(o, "is_playable")
      );
   }

   private static String firstNonEmpty(String a, String b) {
      return a != null && !a.isEmpty() ? a : b;
   }

   @Override
   public void loadLiked() {
      if (this.connected()) {
         this.loading = true;
         Http.POOL.submit(() -> {
            List<Track> out = new ArrayList<>();
            String next = "/me/tracks?limit=50";

            for (int page = 0; page < 4 && next != null && !next.isEmpty(); page++) {
               Http.Res r = this.api("GET", next, null);
               if (!r.ok()) {
                  this.explain(r);
                  break;
               }

               JsonArray items = r.json().getAsJsonArray("items");
               if (items != null) {
                  for (JsonElement e : items) {
                     JsonObject tr = itemOf(e.getAsJsonObject());
                     if (tr != null) {
                        out.add(track(tr));
                     }
                  }
               }

               next = Http.str(r.json(), "next");
            }

            this.liked = out;
            this.loading = false;
         });
      }
   }

   private static JsonObject itemOf(JsonObject it) {
      JsonObject t = Http.obj(it, "track");
      if (t == null) {
         t = Http.obj(it, "item");
      }

      return t != null && t.has("uri") ? t : null;
   }

   @Override
   public void loadPlaylists() {
      if (this.connected()) {
         this.loading = true;
         Http.POOL
            .submit(
               () -> {
                  List<Library.Playlist> out = new ArrayList<>();
                  String next = "/me/playlists?limit=50";

                  for (int page = 0; page < 4 && next != null && !next.isEmpty(); page++) {
                     Http.Res r = this.api("GET", next, null);
                     if (!r.ok()) {
                        this.explain(r);
                        break;
                     }

                     JsonArray items = r.json().getAsJsonArray("items");
                     if (items != null) {
                        for (JsonElement e : items) {
                           if (e.isJsonObject()) {
                              JsonObject p = e.getAsJsonObject();
                              JsonObject cnt = Http.obj(p, "items") != null ? Http.obj(p, "items") : Http.obj(p, "tracks");
                              JsonArray imgs = p.getAsJsonArray("images");
                              String art = imgs != null && !imgs.isEmpty() ? Http.str(imgs.get(imgs.size() - 1).getAsJsonObject(), "url") : "";
                              out.add(
                                 new Library.Playlist(
                                    Http.str(p, "uri") + "|" + Http.str(p, "id"), Http.str(p, "name"), cnt == null ? 0 : (int)Http.num(cnt, "total"), art
                                 )
                              );
                           }
                        }
                     }

                     next = Http.str(r.json(), "next");
                  }

                  this.playlists = out;
                  this.loading = false;
               }
            );
      }
   }

   @Override
   public void openPlaylist(Library.Playlist p) {
      this.openedName = p.name();
      this.openedId = p.id();
      this.opened = List.of();
      this.loading = true;
      String id = p.id().substring(p.id().indexOf(124) + 1);
      boolean album = p.id().startsWith("spotify:album:");
      Http.POOL.submit(() -> {
         List<Track> out = new ArrayList<>();
         if (album) {
            String nxt = "/albums/" + id + "/tracks?limit=50";

            for (int page = 0; page < 4 && nxt != null && !nxt.isEmpty(); page++) {
               Http.Res r = this.api("GET", nxt, null);
               if (!r.ok()) {
                  this.explain(r);
                  break;
               }

               JsonArray items = r.json().getAsJsonArray("items");
               if (items != null) {
                  for (JsonElement e : items) {
                     Track t = track(e.getAsJsonObject());
                     out.add(new Track(t.source(), t.id(), t.title(), t.artist(), t.durationMs(), p.art(), t.playable()));
                  }
               }

               nxt = Http.str(r.json(), "next");
            }

            if (p.id().equals(this.openedId)) {
               this.opened = out;
            }

            this.loading = false;
         } else {
            String next = "/playlists/" + id + "/items?limit=50";

            for (int page = 0; page < 6 && next != null && !next.isEmpty(); page++) {
               Http.Res r = this.api("GET", next, null);
               if (r.code() == 404 && page == 0) {
                  r = this.api("GET", "/playlists/" + id + "/tracks?limit=50", null);
               }

               if (!r.ok()) {
                  if (r.code() != 403 && r.code() != 404) {
                     this.explain(r);
                  }
                  break;
               }

               JsonArray items = r.json().getAsJsonArray("items");
               if (items != null) {
                  for (JsonElement e : items) {
                     JsonObject tr = itemOf(e.getAsJsonObject());
                     if (tr != null) {
                        out.add(track(tr));
                     }
                  }
               }

               next = Http.str(r.json(), "next");
            }

            if (p.id().equals(this.openedId)) {
               this.opened = out;
            }

            this.loading = false;
         }
      });
   }

   @Override
   public void search(String q) {
      if (this.connected() && !q.isBlank()) {
         this.loading = true;
         Http.POOL.submit(() -> {
            List<Track> out = new ArrayList<>();

            for (int off = 0; off < 20; off += 10) {
               Http.Res r = this.api("GET", "/search?type=track&limit=10&offset=" + off + "&q=" + Http.enc(q), null);
               if (!r.ok()) {
                  this.explain(r);
                  break;
               }

               JsonObject tracks = Http.obj(r.json(), "tracks");
               JsonArray items = tracks == null ? null : tracks.getAsJsonArray("items");
               if (items == null || items.isEmpty()) {
                  break;
               }

               for (JsonElement e : items) {
                  if (e.isJsonObject()) {
                     out.add(track(e.getAsJsonObject()));
                  }
               }
            }

            this.results = out;
            List<Library.Playlist> pls = new ArrayList<>();

            for (int off = 0; off < 20; off += 10) {
               Http.Res r = this.api("GET", "/search?type=playlist&limit=10&offset=" + off + "&q=" + Http.enc(q), null);
               if (!r.ok()) {
                  break;
               }

               JsonObject pl = Http.obj(r.json(), "playlists");
               JsonArray items = pl == null ? null : pl.getAsJsonArray("items");
               if (items == null || items.isEmpty()) {
                  break;
               }

               for (JsonElement e : items) {
                  if (e.isJsonObject()) {
                     pls.add(playlist(e.getAsJsonObject()));
                  }
               }
            }

            this.foundPlaylists = pls;
            this.loading = false;
         });
      }
   }

   private static Library.Playlist playlist(JsonObject p) {
      JsonObject cnt = Http.obj(p, "items") != null ? Http.obj(p, "items") : Http.obj(p, "tracks");
      JsonArray imgs = p.has("images") && p.get("images").isJsonArray() ? p.getAsJsonArray("images") : null;
      String art = imgs != null && !imgs.isEmpty() ? Http.str(imgs.get(imgs.size() - 1).getAsJsonObject(), "url") : "";
      String name = Http.str(p, "name");
      JsonObject owner = Http.obj(p, "owner");
      String by = owner == null ? "" : firstNonEmpty(Http.str(owner, "display_name"), Http.str(owner, "id"));
      if (!by.isEmpty() && !by.equals(Config.D.spUser)) {
         name = name + " · " + by;
      }

      return new Library.Playlist(Http.str(p, "uri") + "|" + Http.str(p, "id"), name, cnt == null ? 0 : (int)Http.num(cnt, "total"), art);
   }

   @Override
   public boolean isLink(String q) {
      return LINK.matcher(q.trim()).find();
   }

   @Override
   public void openLink(String q) {
      Matcher m = LINK.matcher(q.trim());
      if (m.find() && this.connected()) {
         String type = m.group(1) != null ? m.group(1) : m.group(2);
         String id = m.group(3);
         String uri = "spotify:" + type + ":" + id;
         if (type.equals("track")) {
            this.loading = true;
            Http.POOL.submit(() -> {
               Http.Res r = this.api("GET", "/tracks/" + id, null);
               this.loading = false;
               if (!r.ok()) {
                  this.explain(r);
               } else {
                  Track t = track(r.json());
                  this.play(t, List.of(t), null);
               }
            });
         } else {
            this.loading = true;
            Http.POOL.submit(() -> {
               Http.Res r = this.api("GET", "/" + type + "s/" + id, null);
               Library.Playlist p;
               if (r.ok()) {
                  p = playlist(r.json());
                  if (type.equals("album")) {
                     JsonObject album = r.json();
                     p = new Library.Playlist(uri + "|" + id, Http.str(album, "name"), (int)Http.num(album, "total_tracks"), p.art());
                  }
               } else {
                  p = new Library.Playlist(uri + "|" + id, type.equals("album") ? "Album" : "Playlist", 0, "");
               }

               this.loading = false;
               this.onLinkPlaylist.accept(p);
            });
         }
      }
   }

   @Override
   public void play(Track t, List<Track> list, Library.Playlist from) {
      if (from != null && from.id().startsWith("spotify:")) {
         String ctx = from.id().substring(0, from.id().indexOf(124));
         this.control("PUT", "/me/player/play", "{\"context_uri\":\"" + ctx + "\",\"offset\":{\"uri\":\"" + t.id() + "\"}}");
      } else {
         StringBuilder sb = new StringBuilder("{\"uris\":[");
         int start = Math.max(0, list.indexOf(t));
         int n = 0;

         for (int i = start; i < list.size() && n < 50; n++) {
            if (n > 0) {
               sb.append(',');
            }

            sb.append('"').append(list.get(i).id()).append('"');
            i++;
         }

         if (n == 0) {
            sb.append('"').append(t.id()).append('"');
         }

         sb.append("]}");
         this.control("PUT", "/me/player/play", sb.toString());
      }

      this.now = t;
      this.playing = true;
      this.progress = 0L;
      this.progressAt = System.currentTimeMillis();
      this.lastQueue = 0L;
   }

   public void spinStart(String uri, long startMs) {
      if (!this.inSpin && this.connected()) {
         this.inSpin = true;
         this.spinBack = this.now;
         this.spinCtx = this.contextUri;
         this.spinPos = this.positionMs();
         this.spinWasPlaying = this.playing;
         this.spinQueued = false;
         this.spinTask = Http.POOL.submit(() -> {
            Http.Res q = this.now == null ? new Http.Res(0, "") : this.api("POST", "/me/player/queue?uri=" + Http.enc(uri), null);
            if (q.ok()) {
               this.spinQueued = true;
               this.api("POST", "/me/player/next", null);
               if (startMs > 0L) {
                  sleepMs(450L);
                  this.api("PUT", "/me/player/seek?position_ms=" + startMs, null);
               }
            } else {
               this.api("PUT", "/me/player/play", "{\"uris\":[\"" + uri + "\"],\"position_ms\":" + Math.max(0L, startMs) + "}");
            }
         });
         this.playing = true;
         this.progress = startMs;
         this.progressAt = System.currentTimeMillis();
      }
   }

   private static void sleepMs(long ms) {
      try {
         Thread.sleep(ms);
      } catch (InterruptedException var3) {
      }
   }

   public void spinEnd() {
      if (this.inSpin) {
         this.inSpin = false;
         Track b = this.spinBack;
         if (b == null) {
            this.control("PUT", "/me/player/pause", null);
            this.playing = false;
         } else {
            String body = !this.spinCtx.isEmpty()
               ? "{\"context_uri\":\"" + this.spinCtx + "\",\"offset\":{\"uri\":\"" + b.id() + "\"},\"position_ms\":" + this.spinPos + "}"
               : "{\"uris\":[\"" + b.id() + "\"],\"position_ms\":" + this.spinPos + "}";
            String plain = "{\"uris\":[\"" + b.id() + "\"],\"position_ms\":" + this.spinPos + "}";
            boolean resume = this.spinWasPlaying;
            long pos = this.spinPos;
            this.now = b;
            this.progress = pos;
            this.progressAt = System.currentTimeMillis();
            this.playing = resume;
            Future<?> before = this.spinTask;
            Http.POOL.submit(() -> {
               try {
                  if (before != null) {
                     before.get(8L, TimeUnit.SECONDS);
                  }
               } catch (Exception var12) {
               }

               if (this.spinQueued) {
                  this.api("PUT", "/me/player/seek?position_ms=0", null);
                  sleepMs(200L);
                  Http.Res r = this.api("POST", "/me/player/previous", null);
                  if (r.ok()) {
                     sleepMs(450L);
                     this.api("PUT", "/me/player/seek?position_ms=" + Math.max(0L, pos), null);
                     if (!resume) {
                        sleepMs(250L);
                        this.api("PUT", "/me/player/pause", null);
                     }

                     sleepMs(300L);
                     this.poll();
                     return;
                  }
               }

               Http.Res r = this.api("PUT", "/me/player/play", body);
               if (!r.ok() && !body.equals(plain)) {
                  r = this.api("PUT", "/me/player/play", plain);
               }

               this.explain(r);

               try {
                  Thread.sleep(450L);
               } catch (InterruptedException var11) {
               }

               this.api("PUT", "/me/player/seek?position_ms=" + Math.max(0L, pos), null);
               if (!resume) {
                  try {
                     Thread.sleep(250L);
                  } catch (InterruptedException var10) {
                  }

                  this.api("PUT", "/me/player/pause", null);
               }

               try {
                  Thread.sleep(300L);
               } catch (InterruptedException var9) {
               }

               this.poll();
            });
         }
      }
   }

   @Override
   public void playPlaylist(Library.Playlist p) {
      this.control("PUT", "/me/player/play", "{\"context_uri\":\"" + p.id().substring(0, p.id().indexOf(124)) + "\"}");
   }

   @Override
   public Track now() {
      return this.now;
   }

   @Override
   public boolean playing() {
      return this.playing;
   }

   @Override
   public long positionMs() {
      long p = this.progress + (this.playing ? System.currentTimeMillis() - this.progressAt : 0L);
      return this.now == null ? 0L : Math.min(p, this.now.durationMs());
   }

   @Override
   public void toggle() {
      if (this.playing) {
         this.progress = this.positionMs(); // vor dem Umschalten: danach zählt die Zeit nicht mehr mit
         this.playing = false;
         this.control("PUT", "/me/player/pause", null);
      } else {
         this.playing = true;
         this.progressAt = System.currentTimeMillis();
         this.control("PUT", "/me/player/play", null);
      }
   }

   @Override
   public void next() {
      this.lastQueue = 0L;
      List<Track> q = this.upNext;
      Track cur = this.now;
      if (cur != null && q.size() > 1 && q.get(0).id().equals(cur.id())) {
         this.now = q.get(1);
         this.upNext = q.subList(1, q.size());
      }

      this.progress = 0L;
      this.progressAt = System.currentTimeMillis();
      this.control("POST", "/me/player/next", null);
   }

   @Override
   public void prev() {
      this.lastQueue = 0L;
      this.progress = 0L;
      this.progressAt = System.currentTimeMillis();
      this.control("POST", "/me/player/previous", null);
   }

   @Override
   public void seek(long ms) {
      this.progress = ms;
      this.progressAt = System.currentTimeMillis();
      this.control("PUT", "/me/player/seek?position_ms=" + Math.max(0L, ms), null);
   }

   @Override
   public int volume() {
      return this.volume;
   }

   @Override
   public void setVolume(int v) {
      this.volume = Math.max(0, Math.min(100, v));
      this.volHold = System.currentTimeMillis() + 2500L;
      if (this.volSending.compareAndSet(false, true)) {
         Http.POOL.submit(() -> {
            try {
               int sent = -1;

               while (sent != this.volume) {
                  sent = this.volume;
                  Http.Res r = this.api("PUT", "/me/player/volume?volume_percent=" + sent, null);
                  this.explain(r);

                  try {
                     Thread.sleep(200L);
                  } catch (InterruptedException var7) {
                  }
               }
            } finally {
               this.volSending.set(false);
            }
         });
      }
   }

   @Override
   public boolean shuffle() {
      return this.shuffle;
   }

   @Override
   public void setShuffle(boolean on) {
      this.shuffle = on;
      this.control("PUT", "/me/player/shuffle?state=" + on, null);
   }

   @Override
   public String where() {
      return this.device.isEmpty() ? Theme.tr("kein Gerät aktiv", "no active device") : Theme.tr("auf ", "on ") + this.device;
   }
}
