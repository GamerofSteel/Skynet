package net.skynet;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.SemanticVersion;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

public final class ModUpdater {
   private static final String[][] MODS = new String[][]{
      {"fabric-api", "fabric-api", "Fabric API"},
      {"fabric-language-kotlin", "fabric-language-kotlin", "Fabric Language Kotlin"},
      {"skyblocker", "skyblocker-liap", "Skyblocker"}
   };
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).followRedirects(Redirect.NORMAL).build();
   private static final ConcurrentLinkedQueue<String> NOTES = new ConcurrentLinkedQueue<>();
   private static boolean started = false;

   private ModUpdater() {
   }

   public static void register() {
      ClientTickEvents.END_CLIENT_TICK.register(mc -> {
         if (!started) {
            started = true;
            if (Store.S.autoUpdateMods) {
               Thread t = new Thread(ModUpdater::run, "SkyNet-ModUpdater");
               t.setDaemon(true);
               t.start();
            }
         }

         String n;
         if (mc.player != null && !NOTES.isEmpty()) {
            while ((n = NOTES.poll()) != null) {
               mc.player.sendSystemMessage(Component.literal("§6[SkyNet] §r" + n));
            }
         }
      });
   }

   private static void run() {
      if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
         if (!Boolean.getBoolean("skynet.selftest")) {
            try {
               Thread.sleep(8000L);
            } catch (InterruptedException var11) {
            }

            FabricLoader fl = FabricLoader.getInstance();
            Path mods = fl.getGameDir().resolve("mods");
            String mcVer = fl.getModContainer("minecraft").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse(null);
            if (mcVer != null && Files.isDirectory(mods)) {
               Map<String, Version> effective = new HashMap<>();
               fl.getAllMods().forEach(m -> effective.put(m.getMetadata().getId(), m.getMetadata().getVersion()));
               List<String> updated = new ArrayList<>();

               for (String[] mod : MODS) {
                  try {
                     String r = update(mod, mods, mcVer, effective);
                     if (r != null) {
                        updated.add(r);
                     }
                  } catch (Exception e) {
                     LoggerFactory.getLogger("SkyNet").warn("Auto-update of {} failed: {}", mod[2], e.toString());
                  }
               }

               if (!updated.isEmpty()) {
                  NOTES.add(
                     Fmt.tr("§aMods aktualisiert: §f", "§aMods updated: §f")
                        + String.join("§7, §f", updated)
                        + Fmt.tr(" §7– aktiv nach dem nächsten Neustart.", " §7– active after the next restart.")
                  );
               }
            }
         }
      }
   }

   private static String update(String[] mod, Path mods, String mcVer, Map<String, Version> effective) throws Exception {
      String id = mod[0];
      Version current = effective.get(id);
      if (current == null) {
         return null;
      }

      String q = "?loaders=" + enc("[\"fabric\"]") + "&game_versions=" + enc("[\"" + mcVer + "\"]");
      JsonArray versions = JsonParser.parseString(get("https://api.modrinth.com/v2/project/" + mod[1] + "/version" + q)).getAsJsonArray();
      JsonObject pick = null;

      for (JsonElement e : versions) {
         JsonObject v = e.getAsJsonObject();
         if ("release".equals(str(v, "version_type"))) {
            pick = v;
            break;
         }
      }

      if (pick == null) {
         return null;
      }

      String vn = str(pick, "version_number");
      if (vn == null) {
         return null;
      }

      if (vn.startsWith("v") || vn.startsWith("V")) {
         vn = vn.substring(1);
      }

      Version latest;
      try {
         latest = Version.parse(vn);
      } catch (Exception e) {
         return null;
      }

      if (latest instanceof SemanticVersion && current instanceof SemanticVersion) {
         if (latest.compareTo(current) <= 0) {
            return null;
         }

         JsonObject file = null;

         for (JsonElement e : pick.getAsJsonArray("files")) {
            JsonObject f = e.getAsJsonObject();
            if (file == null || f.has("primary") && f.get("primary").getAsBoolean()) {
               file = f;
            }
         }

         if (file == null) {
            return null;
         }

         String name = str(file, "filename");
         String sha = file.getAsJsonObject("hashes").get("sha512").getAsString();
         if (name != null && !name.contains("/") && !name.contains("\\") && name.endsWith(".jar")) {
            Path target = mods.resolve(name);
            if (Files.exists(target)) {
               return null;
            }

            byte[] data = download(str(file, "url"));
            String got = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-512").digest(data));
            if (!got.equalsIgnoreCase(sha)) {
               throw new IllegalStateException("checksum mismatch");
            }

            Path part = mods.resolve(name + ".part");
            Files.write(part, data);

            Version newVer;
            try (ZipFile z = new ZipFile(part.toFile())) {
               JsonObject fmj = fmj(z);
               if (fmj == null || !id.equals(str(fmj, "id"))) {
                  Files.deleteIfExists(part);
                  return null;
               }

               newVer = Version.parse(str(fmj, "version"));
               Map<String, Version> provided = nested(z, fmj);
               if (!depsOk(fmj, effective, provided)) {
                  Files.deleteIfExists(part);
                  LoggerFactory.getLogger("SkyNet").info("Skipped {} {}: needs newer Minecraft/Loader/mods", mod[2], latest.getFriendlyString());
                  return null;
               }
            }

            ArrayList var40 = new ArrayList();

            try (Stream var41 = Files.list(mods)) {
               for (Path p : var41.filter(px -> px.getFileName().toString().endsWith(".jar")).toList()) {
                  try (ZipFile z = new ZipFile(p.toFile())) {
                     JsonObject o = fmj(z);
                     if (o != null && id.equals(str(o, "id"))) {
                        var40.add(p);
                     }
                  } catch (Exception var31) {
                  }
               }
            }

            Files.move(part, target, StandardCopyOption.REPLACE_EXISTING);
            if (!var40.isEmpty()) {
               deleteAfterExit(var40);
            }

            effective.put(id, newVer);
            LoggerFactory.getLogger("SkyNet").info("Auto-updated {} {} -> {}", mod[2], current.getFriendlyString(), newVer.getFriendlyString());
            return mod[2] + " " + current.getFriendlyString() + " → " + newVer.getFriendlyString();
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   private static boolean depsOk(JsonObject fmj, Map<String, Version> effective, Map<String, Version> provided) {
      if (fmj.has("depends") && fmj.get("depends").isJsonObject()) {
         for (Entry<String, JsonElement> d : fmj.getAsJsonObject("depends").entrySet()) {
            String dep = d.getKey();
            if (!dep.equals("java")) {
               Version have = provided.containsKey(dep) ? provided.get(dep) : effective.get(dep);
               if (have == null && dep.equals("fabric")) {
                  have = effective.get("fabric-api");
               }

               if (have == null) {
                  return false;
               }

               List<String> preds = new ArrayList<>();
               if (d.getValue().isJsonArray()) {
                  d.getValue().getAsJsonArray().forEach(e -> preds.add(e.getAsString()));
               } else {
                  preds.add(d.getValue().getAsString());
               }

               boolean any = false;

               for (String p : preds) {
                  try {
                     if (VersionPredicate.parse(p).test(have)) {
                        any = true;
                        break;
                     }
                  } catch (Exception var12) {
                  }
               }

               if (!any) {
                  return false;
               }
            }
         }

         return true;
      } else {
         return true;
      }
   }

   private static Map<String, Version> nested(ZipFile z, JsonObject fmj) {
      Map<String, Version> m = new HashMap<>();
      if (!fmj.has("jars")) {
         return m;
      }

      for (JsonElement e : fmj.getAsJsonArray("jars")) {
         try {
            ZipEntry ze = z.getEntry(e.getAsJsonObject().get("file").getAsString());
            if (ze != null) {
               byte[] inner = z.getInputStream(ze).readAllBytes();

               ZipEntry ie;
               try (ZipInputStream zi = new ZipInputStream(new ByteArrayInputStream(inner))) {
                  while ((ie = zi.getNextEntry()) != null) {
                     if (ie.getName().equals("fabric.mod.json")) {
                        JsonObject o = JsonParser.parseString(new String(zi.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                        m.put(str(o, "id"), Version.parse(str(o, "version")));
                        if (o.has("provides")) {
                           for (JsonElement p : o.getAsJsonArray("provides")) {
                              m.put(p.getAsString(), Version.parse(str(o, "version")));
                           }
                        }
                        break;
                     }
                  }
               }
            }
         } catch (Exception var14) {
         }
      }

      return m;
   }

   private static JsonObject fmj(ZipFile z) throws Exception {
      ZipEntry e = z.getEntry("fabric.mod.json");
      if (e == null) {
         return null;
      }

      try (InputStream in = z.getInputStream(e)) {
         return JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
      }
   }

   private static void deleteAfterExit(List<Path> files) {
      try {
         long pid = ProcessHandle.current().pid();
         StringBuilder cmd = new StringBuilder("Wait-Process -Id " + pid + " -ErrorAction SilentlyContinue; Start-Sleep 1; ");

         for (Path p : files) {
            cmd.append("Remove-Item -LiteralPath '")
               .append(p.toAbsolutePath().toString().replace("'", "''"))
               .append("' -Force -ErrorAction SilentlyContinue; ");
         }

         new ProcessBuilder("powershell", "-NoProfile", "-WindowStyle", "Hidden", "-Command", cmd.toString()).start();
      } catch (Exception e) {
         LoggerFactory.getLogger("SkyNet").warn("Could not schedule removal of old mod files", e);
      }
   }

   private static String get(String url) throws Exception {
      HttpResponse<String> r = HTTP.send(
         HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15L)).header("User-Agent", "SkyNet-Mod/2.0 (auto-update)").GET().build(),
         BodyHandlers.ofString()
      );
      if (r.statusCode() != 200) {
         throw new IllegalStateException("HTTP " + r.statusCode());
      } else {
         return r.body();
      }
   }

   private static byte[] download(String url) throws Exception {
      if (url != null && url.startsWith("https://cdn.modrinth.com/")) {
         HttpResponse<byte[]> r = HTTP.send(
            HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60L)).header("User-Agent", "SkyNet-Mod/2.0 (auto-update)").GET().build(),
            BodyHandlers.ofByteArray()
         );
         if (r.statusCode() != 200) {
            throw new IllegalStateException("HTTP " + r.statusCode());
         } else {
            return r.body();
         }
      } else {
         throw new IllegalStateException("unexpected download host");
      }
   }

   private static String enc(String s) {
      return URLEncoder.encode(s, StandardCharsets.UTF_8);
   }

   private static String str(JsonObject o, String k) {
      return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : null;
   }
}
