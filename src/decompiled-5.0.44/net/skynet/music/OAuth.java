package net.skynet.music;

import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import net.minecraft.util.Util;

public final class OAuth {
   public static final int PORT = 43819;
   public static final String REDIRECT = "http://127.0.0.1:43819/callback";
   private static final SecureRandom RNG = new SecureRandom();
   private static HttpServer running;
   private static CompletableFuture<String> pending;
   private static int session = 0;

   private OAuth() {
   }

   public static OAuth.Pkce pkce() {
      try {
         byte[] v = new byte[48];
         RNG.nextBytes(v);
         String verifier = Base64.getUrlEncoder().withoutPadding().encodeToString(v);
         byte[] h = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
         byte[] s = new byte[16];
         RNG.nextBytes(s);
         return new OAuth.Pkce(verifier, Base64.getUrlEncoder().withoutPadding().encodeToString(h), Base64.getUrlEncoder().withoutPadding().encodeToString(s));
      } catch (Exception e) {
         throw new IllegalStateException(e);
      }
   }

   public static synchronized void begin(String authorizeUrl, OAuth.Pkce p, String serviceName, Consumer<String> onCode) {
      stop();
      if (pending != null) {
         pending.cancel(false);
      }

      int mySession = ++session;
      CompletableFuture<String> result = new CompletableFuture<>();
      pending = result;

      try {
         HttpServer srv = createOnDaemonThread();
         srv.createContext(
            "/callback",
            ex -> {
               Map<String, String> q = query(ex.getRequestURI().getRawQuery());
               boolean good = p.state().equals(q.get("state")) && q.containsKey("code");
               String html = "<!doctype html><meta charset=utf-8><title>SkyNet Music</title><body style=\"background:#07090f;color:#e9edf7;font-family:sans-serif;text-align:center;padding-top:80px\">"
                  + (
                     good
                        ? "<h1 style=\"color:#ffb627\">&#10004; "
                           + serviceName
                           + " verbunden</h1><p>Du kannst dieses Fenster schließen und zu Minecraft zurück.</p>"
                        : "<h1 style=\"color:#fb5f6f\">Anmeldung abgebrochen</h1><p>" + esc(q.getOrDefault("error", "unbekannter Fehler")) + "</p>"
                  )
                  + "</body>";
               byte[] b = html.getBytes(StandardCharsets.UTF_8);
               ex.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
               ex.sendResponseHeaders(200, b.length);
               ex.getResponseBody().write(b);
               ex.close();
               result.complete(good ? q.get("code") : null);
            }
         );
         startOnDaemonThread(srv);
         running = srv;
      } catch (Exception e) {
         MusicClient.msg(Theme.tr("§cPort 43819 ist belegt – läuft eine zweite Anmeldung?", "§cPort 43819 is busy – is another login running?"));
         onCode.accept(null);
         return;
      }

      Util.getPlatform().openUri(authorizeUrl);
      MusicClient.msg(Theme.tr("§7Browser geöffnet – melde dich bei " + serviceName + " an.", "§7Browser opened – log in to " + serviceName + "."));
      Thread waiter = new Thread(() -> {
         String code = null;

         try {
            code = result.get(5L, TimeUnit.MINUTES);
         } catch (Exception var7x) {
         }

         try {
            Thread.sleep(300L);
         } catch (InterruptedException var6x) {
         }

         synchronized (OAuth.class) {
            if (session != mySession) {
               return;
            }

            stop();
            pending = null;
         }

         onCode.accept(code);
      }, "SkyNet-Music-OAuth-Wait");
      waiter.setDaemon(true);
      waiter.start();
   }

   private static void stop() {
      if (running != null) {
         running.stop(0);
         running = null;
      }
   }

   public static synchronized void shutdown() {
      session++;
      if (pending != null) {
         pending.cancel(false);
         pending = null;
      }

      stop();
   }

   private static HttpServer createOnDaemonThread() throws Exception {
      return HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 43819), 0);
   }

   private static void startOnDaemonThread(HttpServer srv) throws Exception {
      Thread t = new Thread(srv::start, "SkyNet-Music-OAuth-Start");
      t.setDaemon(true);
      t.start();
      t.join(5000L);
   }

   private static Map<String, String> query(String raw) {
      Map<String, String> m = new HashMap<>();
      if (raw == null) {
         return m;
      }

      for (String part : raw.split("&")) {
         int i = part.indexOf(61);
         if (i > 0) {
            m.put(URLDecoder.decode(part.substring(0, i), StandardCharsets.UTF_8), URLDecoder.decode(part.substring(i + 1), StandardCharsets.UTF_8));
         }
      }

      return m;
   }

   private static String esc(String s) {
      return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
   }

   public record Pkce(String verifier, String challenge, String state) {
   }
}
