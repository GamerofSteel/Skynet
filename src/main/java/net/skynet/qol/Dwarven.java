package net.skynet.qol;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.skynet.common.Fx;

/** Dwarven Mines: Fetchur-Rätsel (was er heute will) und Puzzler-Pfeile (welcher Block der richtige ist). */
public final class Dwarven {
   static final Pattern FETCHUR = Pattern.compile("^\\[NPC] Fetchur: (?:it's|its|they're|theyre) ([a-zA-Z, \\-]*)$");
   static final Pattern PUZZLER = Pattern.compile("^\\[NPC] Puzzler: ([▲▼◀▶]{10})$");
   static final Map<String, String> ANSWERS = new LinkedHashMap<>();

   static {
      ANSWERS.put("yellow and see through", "20x Yellow Stained Glass");
      ANSWERS.put("circular and sometimes moves", "1x Compass");
      ANSWERS.put("expensive minerals", "20x Mithril");
      ANSWERS.put("useful during celebrations", "1x Firework Rocket");
      ANSWERS.put("hot and gives energy", "1x Cheap / Decent / Black Coffee");
      ANSWERS.put("tall and can be opened", "1x Wooden Door / Iron Door");
      ANSWERS.put("brown and fluffy", "3x Rabbit's Foot");
      ANSWERS.put("explosive but more than usual", "1x Superboom TNT");
      ANSWERS.put("wearable and grows", "1x Pumpkin");
      ANSWERS.put("shiny and makes sparks", "1x Flint and Steel");
      ANSWERS.put("green and some dudes trade stuff for it", "50x Emerald");
      ANSWERS.put("red and soft", "50x Red Wool");
   }

   static BlockPos puzzle = null;
   static long puzzleAt = 0L;

   private Dwarven() {
   }

   /** Rätsel → Antwort (oder null). */
   static String fetchur(String riddle) {
      String r = riddle.toLowerCase(java.util.Locale.ROOT).replace("'", "").trim();
      for (Map.Entry<String, String> e : ANSWERS.entrySet()) {
         if (r.contains(e.getKey())) {
            return e.getValue();
         }
      }
      return null;
   }

   /** Pfeile → Zielblock (Puzzler steht bei 181/195/135). */
   static BlockPos puzzler(String arrows) {
      int x = 181;
      int z = 135;
      for (char c : arrows.toCharArray()) {
         switch (c) {
            case '▲' -> z++;
            case '▼' -> z--;
            case '◀' -> x++;
            case '▶' -> x--;
            default -> {
            }
         }
      }
      return new BlockPos(x, 195, z);
   }

   static void onChat(String s) {
      if (QolConfig.D.fetchurSolver) {
         Matcher m = FETCHUR.matcher(s);
         if (m.matches()) {
            String a = fetchur(m.group(1));
            Fx.msg("§d[SkyNet]", a != null ? "§7Fetchur wants: §e" + a : "§7Unknown Fetchur riddle: §f" + m.group(1));
         }
      }
      if (QolConfig.D.puzzlerSolver) {
         Matcher m = PUZZLER.matcher(s);
         if (m.matches()) {
            puzzle = puzzler(m.group(1));
            puzzleAt = System.currentTimeMillis();
            Fx.msg("§d[SkyNet]", "§7Puzzler: mine the marked block §8(" + puzzle.getX() + " " + puzzle.getY() + " " + puzzle.getZ() + ")");
         }
      }
      if (puzzle != null && s.startsWith("[NPC] Puzzler: Nice")) {
         puzzle = null;
      }
   }

   /** Zielblock markieren (Client-Tick, Vanilla-Gizmos). */
   static void tick(Minecraft mc) {
      if (puzzle == null || mc.player == null || mc.level == null) {
         return;
      }
      if (System.currentTimeMillis() - puzzleAt > 5 * 60_000L || mc.player.distanceToSqr(Vec3.atCenterOf(puzzle)) > 120 * 120) {
         puzzle = null;
         return;
      }
      try (Gizmos.TemporaryCollection c = mc.collectPerTickGizmos()) {
         Gizmos.cuboid(new AABB(puzzle).inflate(0.02), GizmoStyle.strokeAndFill(0xFFFFC938, 3.0F, 0x60FFC938)).setAlwaysOnTop();
         Gizmos.line(Vec3.atCenterOf(puzzle), Vec3.atCenterOf(puzzle).add(0, 12, 0), 0xFFB57CFF, 6.0F).setAlwaysOnTop();
      } catch (Throwable ignored) {
      }
   }
}
