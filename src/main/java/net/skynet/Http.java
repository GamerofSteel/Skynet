package net.skynet;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.zip.GZIPInputStream;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.skynet.common.ItemData;

public final class Http {
   private static final ExecutorService POOL = Executors.newFixedThreadPool(6, r -> {
      Thread t = new Thread(r, "SkyNet-Http");
      t.setDaemon(true);
      t.setPriority(5);
      return t;
   });
   private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15L)).followRedirects(Redirect.NORMAL).build();

   private Http() {
   }

   public static CompletableFuture<JsonElement> json(String url) {
      return read(url, JsonParser::parseReader);
   }

   public static <T> CompletableFuture<T> read(String url, Http.ReadFn<T> fn) {
      if (ItemData.URL.equals(url)) {
         // Item-Liste (5 MB) liegt meist schon da und ändert sich selten: nicht alle 30 min neu laden
         return CompletableFuture.supplyAsync(() -> {
            try (JsonReader r = new JsonReader(new StringReader(ItemData.body()))) {
               return fn.apply(r);
            } catch (RuntimeException e) {
               throw e;
            } catch (Exception e) {
               throw new RuntimeException(e.getMessage(), e);
            }
         }, POOL);
      }
      HttpRequest req = HttpRequest.newBuilder(URI.create(url))
         .header("User-Agent", "SkyNet-Mod/2.0")
         .header("Accept", "application/json")
         .header("Accept-Encoding", "gzip")
         .timeout(Duration.ofSeconds(60L))
         .GET()
         .build();
      return CLIENT.sendAsync(req, BodyHandlers.ofInputStream()).thenApplyAsync(res -> {
         try (
            InputStream in = unzip(res);
            JsonReader r = new JsonReader(new InputStreamReader(in, StandardCharsets.UTF_8));
         ) {
            if (res.statusCode() != 200) {
               throw new RuntimeException("HTTP " + res.statusCode() + " (" + url + ")");
            } else {
               return fn.apply(r);
            }
         } catch (IOException e) {
            throw new UncheckedIOException(e);
         }
      }, POOL);
   }

   private static InputStream unzip(HttpResponse<InputStream> res) throws IOException {
      // Fehlerantworten nicht entpacken, sonst verdeckt ein leerer Body den HTTP-Status
      boolean gz = res.statusCode() == 200 && "gzip".equalsIgnoreCase(res.headers().firstValue("Content-Encoding").orElse(""));
      return gz ? new GZIPInputStream(res.body()) : res.body();
   }

   @FunctionalInterface
   public interface ReadFn<T> {
      T apply(JsonReader var1) throws IOException;
   }
}
