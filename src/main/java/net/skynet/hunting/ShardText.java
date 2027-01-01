package net.skynet.hunting;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.skynet.Fmt;
import net.skynet.SkyNetClient;
import net.skynet.gui.Theme;

/** Texte und Klick zu einem Attribut: gleich im Fenster und im Menü. */
final class ShardText {
   private static final String[] ROMAN = {"0", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

   private ShardText() {
   }

   static String roman(int level) {
      return ROMAN[Math.max(0, Math.min(Shards.MAX, level))];
   }

   /** „III → IV“ oder „MAX“ */
   static String step(ShardBook.Goal g) {
      return g.maxed() ? "MAX" : roman(g.level()) + " → " + roman(g.level() + 1);
   }

   static String shards(int n) {
      return Fmt.num(n) + (n == 1 ? " Shard" : " Shards");
   }

   /** Preis mit Farbe: bereit, gesperrt, Coins oder kein Angebot. */
   static String cost(ShardBook.Goal g, boolean max) {
      if (g.maxed()) {
         return "§aMAX";
      }
      if (g.locked()) {
         return Fmt.tr("§cgesperrt", "§clocked");
      }
      if (g.missing(max) == 0) {
         return Fmt.tr("§a✔ bereit", "§a✔ ready");
      }
      double c = g.cost(max);
      return c < 0.0 ? "§8–" : "§6" + Fmt.coins(c);
   }

   /** Zweite Zeile: „Grove · 1/3 Shards · 12.4k je Shard“, bei wenig Platz ohne den Preis. */
   static String line(ShardBook.Goal g, boolean max, Font f, int w) {
      String s = "§7" + g.shard().name() + " §8· §f" + Fmt.num(g.own()) + "§7" + (g.maxed() ? "" : "/" + Fmt.num(max ? g.toMax() : g.left())) + " Shards";
      if (g.price() <= 0.0) {
         return s;
      }
      String price = s + " §8· §6" + Fmt.coins(g.price());
      String full = price + Fmt.tr(" §8je", " §8each");
      return f.width(full) <= w ? full : f.width(price) <= w ? price : s;
   }

   static List<Component> tip(ShardBook.Goal g) {
      List<Component> l = new ArrayList<>();
      l.add(Component.literal(g.shard().ability() + " " + (g.level() > 0 ? roman(g.level()) : "")).withColor(Theme.rarity(g.shard().rarity())));
      l.add(Component.literal("§7" + g.shard().name() + " Shard §8· §7" + g.shard().side() + (g.shard().family().isEmpty() ? "" : " §8· §7" + g.shard().family())));
      if (g.maxed()) {
         l.add(Component.literal(Fmt.tr("§aStufe 10 erreicht", "§aLevel 10 reached")));
      } else {
         l.add(Component.literal((g.level() == 0 ? Fmt.tr("§7Freischalten: §f", "§7Unlock: §f") : Fmt.tr("§7Nächste Stufe: §f", "§7Next level: §f")) + shards(g.left()) + need(g, false)));
         l.add(Component.literal(Fmt.tr("§7Bis Stufe 10: §f", "§7To level 10: §f") + shards(g.toMax()) + need(g, true)));
      }
      l.add(Component.literal(Fmt.tr("§7Du hast §f", "§7You have §f") + shards(g.own()) + (!g.maxed() && g.reach() > g.level() ? Fmt.tr("§7, reicht bis Stufe §a", "§7, enough for level §a") + roman(g.reach()) : "")));
      if (g.spare() > 0) {
         l.add(Component.literal(Fmt.tr("§eÜbrig: §f", "§eLeft over: §f") + shards(g.spare()) + " §8(§6" + Fmt.coins(g.spare() * ShardBook.price(g.shard(), true)) + "§8)"));
      }
      if (g.price() > 0.0) {
         l.add(Component.literal(Fmt.tr("§7Sofortkauf §6", "§7Instant buy §6") + Fmt.coins(ShardBook.price(g.shard(), false)) + Fmt.tr(" §8· §7Kauf-Order §6", " §8· §7Buy order §6") + Fmt.coins(ShardBook.price(g.shard(), true))));
      } else {
         l.add(Component.literal(Fmt.tr("§8Gerade kein Angebot im Bazaar", "§8No Bazaar offer right now")));
      }
      if (g.locked()) {
         l.add(Component.literal("§c" + g.req()));
      } else if (g.ready()) {
         l.add(Component.literal(Fmt.tr("§aGenug Shards: in der Hunting Box aufsteigen", "§aEnough shards: level it up in the Hunting Box")));
      }
      return l;
   }

   private static String need(ShardBook.Goal g, boolean max) {
      int n = g.missing(max);
      double c = g.cost(max);
      return n == 0 ? " §a✔" : Fmt.tr("§7, fehlen §f", "§7, missing §f") + Fmt.num(n) + (c > 0.0 ? " §8= §6" + Fmt.coins(c) : "");
   }

   static boolean tradable(ShardBook.Goal g) {
      return !g.shard().id().isEmpty();
   }

   /** Klick des Spielers: den Shard im Bazaar suchen. */
   static void act(ShardBook.Goal g) {
      if (tradable(g)) {
         SkyNetClient.run("bz " + g.shard().name() + " Shard");
      }
   }
}