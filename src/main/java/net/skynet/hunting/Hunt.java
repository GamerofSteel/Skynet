package net.skynet.hunting;

import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.skynet.Fmt;
import net.skynet.common.Fx;
import net.skynet.common.HudCard;
import net.skynet.common.ItemSession;
import net.skynet.gui.Theme;
import net.skynet.slayer.Slayer;

/**
 * Hunting-Session: gefangene Shards pro Stunde und in Coins, dazu der Weg zur nächsten Stufe des letzten Shards.
 * Gekauftes und Fusioniertes zählt nicht mit.
 */
public final class Hunt {
   static final String ID = "hunting";
   private static final long IDLE = 180_000L;
   public static final ItemSession SESSION = new ItemSession(ID, n -> true, IDLE);
   private static Shards.Shard last;
   /** Fänge ohne lange Pause dazwischen; das Fenster kommt erst beim zweiten, ein Zufallsfund blendet nichts ein */
   private static int streak;

   static {
      SESSION.inventory = false;
   }

   private Hunt() {
   }

   private static String item(Shards.Shard s) {
      return s.name() + " Shard";
   }

   /** Shard zu einem Eintrag der Session, null = unbekannt. */
   static Shards.Shard shard(String item) {
      return Shards.name(item.substring(0, item.length() - " Shard".length()));
   }

   static void caught(Shards.Shard s, int n) {
      streak = System.currentTimeMillis() - SESSION.lastGain > IDLE ? 1 : streak + 1; // nach der Uhr: ein Lobby-Wechsel zählt nicht als Pause
      if (SESSION.gain(item(s), n) > 0L) {
         last = s;
      }
   }

   static long count(Shards.Shard s) {
      return SESSION.counts.getOrDefault(item(s), 0L);
   }

   static double value(Shards.Shard s) {
      double p = ItemSession.price(item(s));
      return Double.isNaN(p) ? 0.0 : p * count(s);
   }

   static void reset() {
      SESSION.reset();
      last = null;
      streak = 0;
   }

   static boolean visible() {
      return ShardConfig.D.hud && streak > 1 && !SESSION.idle() && (ShardConfig.D.hudDuringSlayer || !Slayer.recentlyActive());
   }

   static HudCard card(boolean preview) {
      ItemSession s = SESSION;
      double coins = s.coins();
      long n = s.items();
      HudCard c = new HudCard("Hunting", new ItemStack(Items.PRISMARINE_SHARD), ShardPanel.AC)
         .sub(ItemSession.num(n) + (n == 1 ? " shard · " : " shards · ") + ItemSession.time(s.activeMs)).live(!s.idle());
      c.tiles(HudCard.Glyph.COIN, ItemSession.coinsFmt(s.perHour(coins)), "Coins/h", HudCard.GOLD, HudCard.Glyph.GEM, ItemSession.num(s.perHour(n)), "Shards/h", 0xFF8FB8FF);
      ShardBook.Goal g = last == null ? null : ShardBook.view().of(last.ability());
      if (g != null && !g.locked()) {
         int col = Theme.rarity(last.rarity());
         if (g.maxed()) {
            c.row(ShardIcons.of(last), last.ability(), col, "", "MAX", HudCard.GREEN);
         } else {
            c.progress(last.ability() + " → " + ShardText.roman(g.level() + 1), Fmt.num(g.own()) + "/" + Fmt.num(g.left()) + eta(g), g.own() / (double)Math.max(1, g.left()), g.ready() ? HudCard.GREEN : col);
            if (g.ready()) {
               c.note(Fmt.tr("§aBereit: in der Hunting Box aufsteigen", "§aReady: level it up in the Hunting Box"));
            }
         }
      }
      var top = s.top(Math.max(0, Math.min(10, ShardConfig.D.topShards)));
      if (!top.isEmpty()) {
         c.section("Session " + ItemSession.coinsFmt(coins));
      } else if (n == 0L) {
         c.note(Fmt.tr("Fang einen Shard, um zu starten…", "Catch a shard to start…"));
      }
      for (Map.Entry<String, Long> e : top) {
         Shards.Shard x = shard(e.getKey());
         double p = ItemSession.price(e.getKey());
         c.row(x == null ? HudCard.Glyph.GEM : ShardIcons.of(x), x == null ? e.getKey() : x.name(), x == null ? 0xFFF2F5FA : Theme.rarity(x.rarity()), "x" + ItemSession.num(e.getValue()),
            Double.isNaN(p) ? "" : ItemSession.coinsFmt(p * e.getValue()), HudCard.GOLD);
      }
      return c;
   }

   /** So lange dauert es beim bisherigen Tempo noch bis zur nächsten Stufe, leer = zu früh für eine Schätzung. */
   static String eta(ShardBook.Goal g) {
      long n = count(g.shard());
      if (g.ready() || n < 2L || SESSION.activeMs < 60_000L) {
         return "";
      }
      long min = Math.max(1L, Math.round(g.missing(false) * (double)SESSION.activeMs / n / 60_000.0));
      return min >= 1440L ? "" : " §7~" + (min < 60L ? min + "m" : min / 60L + "h " + min % 60L + "m");
   }

   /** Mit diesem Fang reicht es für die nächste Stufe. Klick öffnet die Hunting Box. */
   static void ready(Shards.Shard s, int level) {
      Minecraft mc = Minecraft.getInstance();
      if (!ShardConfig.D.readyMessage || mc.player == null || ShardConfig.D.hidden.contains(s.ability())) {
         return;
      }
      mc.player.sendSystemMessage(Component.literal("§9[SkyNet Hunting] §f" + s.ability() + (level == 1 ? Fmt.tr(" §7kann freigeschaltet werden", " §7can be unlocked")
         : Fmt.tr(" §7kann auf Stufe §b", " §7can go to level §b") + ShardText.roman(level)) + " §9§l[HUNTING BOX]").withStyle(st -> st.withClickEvent(new ClickEvent.RunCommand("/hb"))
         .withHoverEvent(new HoverEvent.ShowText(Component.literal(Fmt.tr("§7Genug ", "§7Enough ") + s.name() + Fmt.tr(" Shards. §eKlick öffnet die Hunting Box", " shards. §eClick opens the Hunting Box"))))));
      Fx.sound("block.note_block.chime", 1.5F, 0.5F);
   }
}