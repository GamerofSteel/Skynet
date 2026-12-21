package net.skynet.hoppity;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Items;
import net.skynet.common.Fx;
import net.skynet.common.HudCard;
import net.skynet.common.ItemSession;
import net.skynet.common.World;

/** Rift: Restzeit aus der Aktionsleiste, Motes aus der Sidebar. */
public final class Rift {
   /** „12m30sф Left“, „45sф Left“, mit oder ohne Symbol. */
   static final Pattern TIME = Pattern.compile("(?:(\\d+)m)?\\s?(\\d+)s\\s?[^\\p{L}\\d\\s]?ф?\\s?Left");
   private static long endAt = 0L;
   private static double most = 1.0;
   private static long motesStart = -1L;
   private static long motes = -1L;
   private static int warned = 0;
   private static int ticks = 0;
   private static boolean in = false;

   private Rift() {
   }

   /** Sekunden oder -1. */
   static int seconds(String bar) {
      Matcher m = TIME.matcher(bar);
      return m.find() ? (m.group(1) == null ? 0 : Integer.parseInt(m.group(1)) * 60) + Integer.parseInt(m.group(2)) : -1;
   }

   public static void onBar(String bar) {
      int s = seconds(bar);
      if (s < 0) {
         return;
      }
      long now = System.currentTimeMillis();
      endAt = now + s * 1000L;
      most = Math.max(most, s);
      if (s > 60) {
         warned = 0;
      } else if (HoppityConfig.D.riftWarning && in && (s <= 60 && warned < 1 || s <= 20 && warned < 2)) {
         warned = s <= 20 ? 2 : 1;
         Fx.title("§5§lRIFT TIME", "§d" + s + "s left", 30);
         Fx.sound("block.note_block.bell", warned == 2 ? 1.6F : 1.0F, 1.0F);
      }
   }

   static void tick(Minecraft mc) {
      if (++ticks % 20 != 0) {
         return;
      }
      boolean r = World.island().contains("Rift");
      if (r && !in) {
         motesStart = -1L;
         most = 1.0;
         warned = 0;
      }
      in = r;
      if (!r) {
         return;
      }
      for (String l : World.sidebar()) {
         if (l.startsWith("Motes: ")) {
            String n = l.substring(7).replaceAll("\\(.*", "").replaceAll("[^0-9]", "");
            if (!n.isEmpty() && n.length() < 16) {
               motes = Long.parseLong(n);
               if (motesStart < 0L) {
                  motesStart = motes;
               }
            }
         }
      }
   }

   static boolean visible() {
      return HoppityConfig.D.riftHud && in;
   }

   static HudCard card(boolean preview) {
      long now = System.currentTimeMillis();
      long left = preview && !in ? 754_000L : Math.max(0L, endAt - now);
      double max = preview && !in ? 1200.0 : most;
      long have = preview && !in ? 48_210L : motes;
      long gain = preview && !in ? 6_400L : motes - motesStart;
      HudCard c = new HudCard("Rift", HudCard.item("RIFT_PRISM", Items.AMETHYST_SHARD), 0xFFB45CFF).live(true);
      if (left > 0L) {
         c.progress("Time left", left / 60_000L + ":" + String.format("%02d", left / 1000L % 60L), left / 1000.0 / max, left < 60_000L ? 0xFFFF5B5B : 0xFFB45CFF);
      }
      if (have >= 0L) {
         c.row(HudCard.Glyph.COIN, "Motes", 0xFFF2F5FA, gain > 0L ? "+" + ItemSession.num(gain) : "", ItemSession.num(have), 0xFFE58CFF);
      }
      if (left <= 0L && have < 0L) {
         c.note("Waiting for the action bar…");
      }
      return c;
   }
}
