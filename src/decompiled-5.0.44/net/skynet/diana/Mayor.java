package net.skynet.diana;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;

public final class Mayor {
   private static volatile Boolean ritual = null;
   private static volatile long checkedAt = 0L;

   private Mayor() {
   }

   public static boolean dianaActive() {
      check();
      Boolean r = ritual;
      return r != null ? r : Burrows.burrowChatAt > 0L && System.currentTimeMillis() - Burrows.burrowChatAt < 1800000L;
   }

   private static void check() {
      long now = System.currentTimeMillis();
      if (now - checkedAt >= 1800000L) {
         checkedAt = now;
         Thread t = new Thread(
            () -> {
               try {
                  HttpClient hc = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8L)).build();
                  HttpRequest rq = HttpRequest.newBuilder(URI.create("https://api.hypixel.net/v2/resources/skyblock/election"))
                     .timeout(Duration.ofSeconds(10L))
                     .header("User-Agent", "SkyNet-Diana")
                     .build();
                  String body = hc.send(rq, BodyHandlers.ofString()).body();
                  JsonObject o = JsonParser.parseString(body).getAsJsonObject();
                  boolean found = false;
                  JsonObject mayor = o.getAsJsonObject("mayor");
                  if (mayor != null) {
                     found = ritual(mayor);
                     JsonObject min = mayor.getAsJsonObject("minister");
                     if (!found && min != null) {
                        found = ritual(min);
                     }
                  }

                  ritual = found;
               } catch (Exception e) {
                  checkedAt = System.currentTimeMillis() - 1500000L;
               }
            },
            "SkyNet-Diana-Mayor"
         );
         t.setDaemon(true);
         t.start();
      }
   }

   private static boolean ritual(JsonObject m) {
      if (m.get("name") != null && "Diana".equalsIgnoreCase(m.get("name").getAsString())) {
         JsonElement perks = m.get("perks");
         if (perks != null) {
            for (JsonElement e : perks.getAsJsonArray()) {
               if (e.getAsJsonObject().get("name") != null && e.getAsJsonObject().get("name").getAsString().contains("Mythological Ritual")) {
                  return true;
               }
            }

            return false;
         } else {
            JsonObject p = m.getAsJsonObject("perk");
            return p != null && p.get("name") != null && p.get("name").getAsString().contains("Mythological Ritual");
         }
      } else {
         return false;
      }
   }
}
