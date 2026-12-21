package net.skynet;

import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.skynet.gui.Theme;

public final class Alerts {
   public static final String ALL_FIRESALES = "firesale:*";
   private static final Set<String> FIRED = new HashSet<>();
   private static volatile String title;
   private static volatile String sub;
   private static volatile long until = 0L;

   private Alerts() {
   }

   public static void register() {
      HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skynet", "alert"), (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); Safe.run("alerts hud", () -> render(g)); });
   }

   public static void show(String t, String s) {
      title = t;
      sub = s;
      until = System.currentTimeMillis() + 8000L;
      SkyNetClient.msg("§e\ud83d\udd14 " + t + (s != null && !s.isEmpty() ? " §7– " + s : ""));
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 0.6F);
         mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 1.2F);
      }
   }

   public static boolean wants(String key) {
      return Store.S.alarms.contains(key) || key.startsWith("firesale:") && Store.S.alarms.contains("firesale:*");
   }

   public static void check(Minecraft mc) {
      if (mc.player != null) {
         long now = System.currentTimeMillis();
         long lead = Store.S.alarmLead * 60000L;
         if (!Store.S.alarms.isEmpty()) {
            for (Events.Ev e : Events.list(now)) {
               if (wants(e.key())) {
                  long dt = e.start() - now;
                  if (dt > 0L && dt <= lead && FIRED.add(e.key() + "@" + e.start())) {
                     show(e.name() + Fmt.tr(" startet in ", " starts in ") + Fmt.dur(dt), e.sub());
                  }
               }
            }
         }

         boolean changed = false;

         for (Store.PriceAlert a : Store.S.priceAlerts) {
            if (a.active) {
               double p = currentPrice(a.id);
               if (p > 0.0 && (a.above ? p >= a.price : p <= a.price)) {
                  a.active = false;
                  changed = true;
                  show(
                     Data.name(a.id) + (a.above ? Fmt.tr(" ist über ", " rose above ") : Fmt.tr(" ist unter ", " fell below ")) + Fmt.coins(a.price),
                     Fmt.tr("Jetzt ", "Now ") + Fmt.coins(p) + " Coins"
                  );
               }
            }
         }

         if (changed) {
            Store.save();
         }
      }
   }

   public static double currentPrice(String id) {
      Data.Bz b = Data.bazaar.get(id);
      if (b != null && b.buy() > 0.0) {
         return b.buy();
      }

      Double l = Data.lbin.get(id);
      return l == null ? Double.NaN : l;
   }

   private static void render(GuiGraphicsExtractor g) {
      long now = System.currentTimeMillis();
      if (now <= until && title != null) {
         Minecraft mc = Minecraft.getInstance();
         Font f = mc.font;
         int sw = mc.getWindow().getGuiScaledWidth();
         String t = "\ud83d\udd14  " + title;
         String s = sub == null ? "" : sub;
         int w = Math.max(f.width(t), f.width(s)) + 28;
         int h = s.isEmpty() ? 22 : 34;
         int x = (sw - w) / 2;
         int y = 12;
         if (!net.skynet.common.Overlays.begin(g, "alert", 1.0F, x, y, w, h, sw, mc.getWindow().getGuiScaledHeight())) {
            return;
         }
         float a = Math.min(1.0F, (float)(until - now) / 600.0F);
         int alpha = (int)(240.0F * a);
         Theme.box(g, x, y, w, h, Theme.alpha(-15789022, alpha), Theme.alpha(-18905, alpha));
         g.fill(x + 1, y + 1, x + 4, y + h - 1, Theme.alpha(-18905, alpha));
         g.text(f, t, x + 14, y + 7, Theme.alpha(-11410, Math.max(16, alpha)), true);
         if (!s.isEmpty()) {
            g.text(f, s, x + 14, y + 20, Theme.alpha(-1446409, Math.max(16, alpha)), false);
         }
         net.skynet.common.Overlays.end(g);
      }
   }
}
