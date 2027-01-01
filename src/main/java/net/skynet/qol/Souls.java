package net.skynet.qol;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;
import net.skynet.common.Marks;
import net.skynet.common.World;

/** Fairy Souls, Enigma Souls und Relikte als Wegpunkte (gefundene je Profil gemerkt), dazu die unsichtbaren Wege im Mirrorverse. */
public final class Souls {
   /** Insel in der Tab-Liste → Schlüssel in souls.txt */
   private static final Map<String, String> ISLAND = Map.ofEntries(Map.entry("Hub", "hub"), Map.entry("Spider's Den", "combat_1"), Map.entry("Crimson Isle", "crimson_isle"),
      Map.entry("The End", "combat_3"), Map.entry("The Park", "foraging_1"), Map.entry("Galatea", "foraging_2"), Map.entry("The Farming Islands", "farming_1"),
      Map.entry("Golemforge", "mining_1"), Map.entry("Gold Mine", "mining_1"), Map.entry("Deep Caverns", "mining_2"), Map.entry("Dwarven Mines", "mining_3"), Map.entry("Jerry's Workshop", "winter"),
      Map.entry("Dungeon Hub", "dungeon_hub"), Map.entry("Backwater Bayou", "fishing_1"), Map.entry("Lotus Atoll", "lotus_atoll"), Map.entry("Torrhus Canyon", "foraging_3"),
      Map.entry("Safari", "safari"), Map.entry("The Rift", "rift"));
   private static final Map<String, List<BlockPos>> ALL = new HashMap<>();
   private static final double REACH = 16;
   private static int ticks;
   private static String key = "";
   private static String profile = "";

   private Souls() {
   }

   /** Art und Insel, z. B. "fairy hub" */
   static List<BlockPos> of(String kind, String island) {
      if (ALL.isEmpty()) {
         ALL.put("", List.of());
         try (BufferedReader r = new BufferedReader(new InputStreamReader(Souls.class.getResourceAsStream("/assets/skynet/souls.txt"), StandardCharsets.UTF_8))) {
            for (String l; (l = r.readLine()) != null; ) {
               String[] p = l.trim().split(" ");
               if (l.startsWith("#") || p.length < 3) {
                  continue;
               }
               List<BlockPos> out = new ArrayList<>();
               for (int i = 2; i < p.length; i++) {
                  out.add(pos(p[i]));
               }
               ALL.put(p[0] + " " + p[1], out);
            }
         } catch (Exception e) {
            System.err.println("[SkyNet] souls: " + e);
         }
      }
      return ALL.getOrDefault(kind + " " + island, List.of());
   }

   static BlockPos pos(String s) {
      String[] c = s.split(",");
      return new BlockPos(Integer.parseInt(c[0].trim()), Integer.parseInt(c[1].trim()), Integer.parseInt(c[2].trim()));
   }

   static String text(BlockPos p) {
      return p.getX() + "," + p.getY() + "," + p.getZ();
   }

   static String island(String area) {
      String k = ISLAND.get(area);
      return k != null ? k : area.startsWith("Torrhus") ? "foraging_3" : area.contains("Safari") ? "safari" : "";
   }

   static Set<String> found(String kind) {
      return QolConfig.D.soulsFound.computeIfAbsent(profile + "/" + kind, k -> new LinkedHashSet<>());
   }

   static void tick(Minecraft mc) {
      if (mc.level == null || mc.player == null) {
         key = "";
         return;
      }
      if (ticks++ % 20 == 0) {
         key = Gui.inSkyBlock() ? island(World.island()) : "";
         for (String l : World.tab()) {
            if (l.startsWith("Profile: ")) {
               profile = l.substring(9).replaceAll("[^A-Za-z ]", "").trim();
            }
         }
         if (!QolConfig.D.soulsImported) {
            QolConfig.D.soulsImported = true;
            load(FabricLoader.getInstance().getConfigDir().resolve("skyblocker").resolve("found_fairy_souls.json"));
            QolConfig.save();
         }
      }
      if (key.isEmpty() || !QolConfig.D.soulWaypoints && !QolConfig.D.mirrorverse) {
         return;
      }
      try (Gizmos.TemporaryCollection c = mc.collectPerTickGizmos()) {
         if (QolConfig.D.soulWaypoints) {
            boolean rift = key.equals("rift");
            show(mc, rift ? "enigma" : "fairy", rift ? "Enigma Soul" : "Fairy Soul", rift ? 0xB050FF : 0xFF70D8);
            show(mc, "relic", "Relic", 0xFFC040);
         }
         if (QolConfig.D.mirrorverse && key.equals("rift")) {
            for (BlockPos p : of("mirror", key)) {
               if (p.closerToCenterThan(mc.player.position(), 20)) {
                  Marks.block(p, 0x40FF80, false);
               }
            }
         }
      } catch (Throwable ignored) {
      }
   }

   private static void show(Minecraft mc, String kind, String label, int color) {
      List<BlockPos> l = of(kind, key);
      if (l.isEmpty()) {
         return;
      }
      Set<String> done = found(kind);
      BlockPos near = null;
      double best = Double.MAX_VALUE;
      int left = 0; // gefundene sind je Profil gemerkt, hier zählt nur diese Insel
      for (BlockPos p : l) {
         double d = p.distToCenterSqr(mc.player.position());
         if (done.contains(text(p))) {
            continue;
         }
         left++;
         if (d < 96 * 96) {
            Marks.block(p, color, true);
         }
         if (d < best) {
            best = d;
            near = p;
         }
      }
      if (near != null) { // nur der naechste ist beschriftet
         Marks.label(mc, Vec3.atCenterOf(near).add(0, 1.2, 0), label + " (" + left + " left)", color);
      }
   }

   static String kind(String l) {
      return l.equals("SOUL! You found a Fairy Soul!") || l.equals("You have already found that Fairy Soul!") ? "fairy"
         : l.equals("SOUL! You unlocked an Enigma Soul!") || l.equals("You have already found that Enigma Soul!") ? "enigma"
         : l.equals("You've already found this relic!") || l.startsWith("+10,000 Coins! (") && l.endsWith("/28 Relics)") ? "relic" : null;
   }

   static void onChat(String l) {
      String kind = kind(l.trim());
      Minecraft mc = Minecraft.getInstance();
      if (kind == null || mc.player == null || key.isEmpty()) {
         return;
      }
      BlockPos p = nearest(of(kind, key), mc.player.position());
      if (p != null && found(kind).add(text(p))) {
         QolConfig.save();
      }
   }

   static BlockPos nearest(List<BlockPos> l, Vec3 at) {
      BlockPos r = null;
      double best = REACH * REACH;
      for (BlockPos p : l) {
         double d = p.distToCenterSqr(at);
         if (d < best) {
            best = d;
            r = p;
         }
      }
      return r;
   }

   /** bisher gemerkte Seelen einmalig uebernehmen: {Profil: {Insel: ["x,y,z"]}} */
   static void load(Path f) {
      try {
         if (Files.exists(f)) {
            for (Map.Entry<String, JsonElement> p : JsonParser.parseString(Files.readString(f)).getAsJsonObject().entrySet()) {
               for (Map.Entry<String, JsonElement> i : p.getValue().getAsJsonObject().entrySet()) {
                  for (JsonElement e : i.getValue().getAsJsonArray()) {
                     QolConfig.D.soulsFound.computeIfAbsent(p.getKey() + "/fairy", k -> new LinkedHashSet<>()).add(text(pos(e.getAsString())));
                  }
               }
            }
         }
      } catch (Exception e) {
         System.err.println("[SkyNet] souls import: " + e);
      }
   }

   public static String debug() {
      return "souls " + key + "/" + profile + ", found " + found("fairy").size();
   }
}
