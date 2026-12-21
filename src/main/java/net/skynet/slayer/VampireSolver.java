package net.skynet.slayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.skynet.common.Fx;
import net.skynet.common.Overlays;
import net.skynet.qol.BarArt;

/**
 * Riftstalker Bloodfiend: Steak-Moment (҉ am Boss-Schild), Twinclaws-Countdown (Holy Ice), Mania (auf grünem Boden stehen).
 * Eine Zeile, eine Aktion, im gleichen Look wie der Blaze-Solver.
 */
public final class VampireSolver {
   private static final Pattern CLAWS = Pattern.compile("TWINCLAWS (\\d+(?:\\.\\d+)?)s");
   private static final Pattern MANIA = Pattern.compile("MANIA(?: (\\d+(?:\\.\\d+)?)s)?");

   /** Aktion, Zusatzzeile, Farbe, Restzeit (-1 = ohne Balken), Gesamtzeit */
   record Cue(String act, String sub, int color, double left, double total) {
   }

   static volatile Cue cue;
   private static String last = "";

   private VampireSolver() {
   }

   /** Aus den Schildern am Boss; green = Spieler steht auf grünem Block. */
   static Cue read(List<String> tags, boolean green) {
      boolean steak = false;
      Cue out = null;
      for (String t : tags) {
         if (t.contains("Bloodfiend") && t.contains("҉")) {
            steak = true;
         }
         Matcher m = CLAWS.matcher(t);
         if (m.find()) {
            double s = Double.parseDouble(m.group(1));
            out = new Cue(s <= 1.2 ? "HOLY ICE NOW!" : "TWINCLAWS", s <= 1.2 ? "Use it before he strikes" : "Get your Holy Ice ready", s <= 1.2 ? 0xFF55E6FF : 0xFFFFC23D, s, 3.0);
         }
         m = MANIA.matcher(t);
         if (m.find() && out == null) {
            double s = m.group(1) == null ? -1.0 : Double.parseDouble(m.group(1));
            out = new Cue(green ? "STAY HERE" : "GO TO GREEN", "Mania", green ? 0xFF4CF07A : 0xFFFF4B4B, s, 10.0);
         }
      }
      return steak ? new Cue("STEAK STAKE!", "Finish him with your stake", 0xFFFF4B4B, -1.0, 1.0) : out;
   }

   public static void tick(Minecraft mc) {
      Entities.Target b = Entities.ownBoss;
      if (!Config.D.vampireSolver || mc.level == null || mc.player == null || b == null || b.type != SlayerType.RIFTSTALKER) {
         cue = null;
         last = "";
         return;
      }
      List<String> tags = new ArrayList<>();
      for (Entity e : mc.level.entitiesForRendering()) {
         if (e instanceof ArmorStand && e.getCustomName() != null && e.distanceToSqr(b.stand) < 9.0) {
            tags.add(Theme.strip(e.getCustomName().getString()));
         }
      }
      boolean green = false;
      try {
         String id = BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(mc.player.blockPosition().below()).getBlock()).getPath();
         green = id.equals("green_terracotta") || id.equals("lime_terracotta");
      } catch (Throwable ignored) {
      }
      Cue c = read(tags, green);
      String a = c == null ? "" : c.act;
      if (!a.equals(last)) {
         last = a;
         if (a.startsWith("STEAK") || a.startsWith("HOLY")) {
            Fx.sound("block.note_block.pling", a.startsWith("STEAK") ? 1.8F : 1.2F, 1.0F);
         }
      }
      cue = c;
   }

   static void render(GuiGraphicsExtractor g) {
      Minecraft mc = Minecraft.getInstance();
      Cue c = cue;
      if (c == null || mc.player == null || Overlays.editing()) {
         return;
      }
      int sw = mc.getWindow().getGuiScaledWidth();
      int sh = mc.getWindow().getGuiScaledHeight();
      int[] r = rect(sw, sh);
      if (Overlays.begin(g, "slayer_vampire", 1.0F, r[0], r[1], r[2], r[3], sw, sh)) {
         g.pose().pushMatrix();
         g.pose().translate(r[0], r[1]);
         paint(g, mc.font, c);
         g.pose().popMatrix();
         Overlays.end(g);
      }
   }

   static int[] rect(int sw, int sh) {
      return new int[]{sw / 2 - 85, sh / 2 + 20, 170, 38};
   }

   static void paint(GuiGraphicsExtractor g, Font f, Cue c) {
      float p = (float)(0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 130.0));
      BarArt.rrect(g::fill, -2, -2, 174, 42, 7, BarArt.alpha(c.color, (int)(40 + 60 * p)));
      BarArt.rrect(g::fill, 0, 0, 170, 38, 5, c.color, BarArt.mix(c.color, 0xFF10141E, 0.6F));
      BarArt.rrect(g::fill, 1, 1, 168, 36, 4, 0xF0201522, 0xF0100B14);
      Theme.bigCentered(g, f, "§l" + c.act, 85, 5, 1.6F, BarArt.mix(c.color, 0xFFFFFFFF, 0.3F));
      String s = c.sub + (c.left < 0.0 ? "" : String.format(Locale.ROOT, " · %.1fs", c.left));
      g.text(f, s, 85 - f.width(s) / 2, 21, 0xFFB4BECF, true);
      if (c.left >= 0.0) {
         g.fill(8, 32, 162, 35, 0xFF0A0D14);
         g.fill(8, 32, 8 + (int)(154 * Math.max(0.0, Math.min(1.0, c.left / c.total))), 35, c.color);
      }
   }
}
