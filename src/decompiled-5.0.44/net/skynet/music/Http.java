package net.skynet.music;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpRequest.Builder;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.StringJoiner;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class Http {
   public static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).followRedirects(Redirect.NORMAL).build();
   public static final ExecutorService POOL = Executors.newFixedThreadPool(3, r -> {
      Thread t = new Thread(r, "SkyNet-Music-Web");
      t.setDaemon(true);
      return t;
   });
   static final String UA = "SkyNet-Music/1.0 (Minecraft mod)";

   private Http() {
   }

   public static String enc(String s) {
      return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
   }

   public static String form(Map<String, String> m) {
      StringJoiner j = new StringJoiner("&");
      m.forEach((k, v) -> j.add(enc(k) + "=" + enc(v)));
      return j.toString();
   }

   public static Http.Res send(String method, String url, String authHeader, String contentType, String body) {
      try {
         Builder b = HttpRequest.newBuilder(URI.create(url))
            .timeout(Duration.ofSeconds(20L))
            .header("User-Agent", "SkyNet-Music/1.0 (Minecraft mod)")
            .header("Accept", "application/json");
         if (authHeader != null) {
            b.header("Authorization", authHeader);
         }

         BodyPublisher pub = body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(body);
         if (body != null && contentType != null) {
            b.header("Content-Type", contentType);
         }

         b.method(method, pub);
         HttpResponse<String> r = CLIENT.send(b.build(), BodyHandlers.ofString());
         return new Http.Res(r.statusCode(), r.body());
      } catch (Exception e) {
         return new Http.Res(-1, e.getClass().getSimpleName() + ": " + e.getMessage());
      }
   }

   public static Http.Res postForm(String url, Map<String, String> params) {
      return send("POST", url, null, "application/x-www-form-urlencoded", form(params));
   }

   public static String str(JsonObject o, String k) {
      try {
         JsonElement e = o.get(k);
         return e != null && !e.isJsonNull() ? e.getAsString() : "";
      } catch (Exception ex) {
         return "";
      }
   }

   public static long num(JsonObject o, String k) {
      try {
         JsonElement e = o.get(k);
         return e != null && !e.isJsonNull() ? e.getAsLong() : 0L;
      } catch (Exception ex) {
         return 0L;
      }
   }

   public static boolean bool(JsonObject o, String k) {
      try {
         JsonElement e = o.get(k);
         return e != null && !e.isJsonNull() && e.getAsBoolean();
      } catch (Exception ex) {
         return false;
      }
   }

   public static JsonObject obj(JsonObject o, String k) {
      JsonElement e = o == null ? null : o.get(k);
      return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
   }

   public record Res(int code, String body) {
      public boolean ok() {
         return this.code >= 200 && this.code < 300;
      }

      public JsonObject json() {
         try {
            JsonElement e = JsonParser.parseString(this.body != null && !this.body.isEmpty() ? this.body : "{}");
            return e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
         } catch (Exception ex) {
            return new JsonObject();
         }
      }

      public JsonElement raw() {
         try {
            return JsonParser.parseString(this.body != null && !this.body.isEmpty() ? this.body : "null");
         } catch (Exception ex) {
            return null;
         }
      }
   }
}
