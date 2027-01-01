package net.skynet.accessory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.SkyNetClient;
import net.skynet.common.HudCard;
import net.skynet.common.ItemTex;
import net.skynet.common.SbItems;
import net.skynet.gui.Theme;

/** Texte, Icons und Klick zu einem Vorschlag: gleich im Fenster neben der Tasche, im Menü und auf der Profilseite. */
public final class AccText {
   private static final Map<String, String> MONEY = Map.ofEntries(Map.entry("SKYBLOCK_COIN", "Coins"), Map.entry("SKYBLOCK_BIT", "Bits"),
      Map.entry("SKYBLOCK_NORTH_STAR", "North Stars"), Map.entry("SKYBLOCK_KERNEL", "Kernels"), Map.entry("SKYBLOCK_BINGO_POINT", "Bingo Points"),
      Map.entry("SKYBLOCK_PEST", "Pests"), Map.entry("SKYBLOCK_COPPER", "Copper"), Map.entry("SKYBLOCK_BRONZE_MEDAL", "Bronze Medals"),
      Map.entry("SKYBLOCK_SILVER_MEDAL", "Silver Medals"), Map.entry("SKYBLOCK_GOLD_MEDAL", "Gold Medals"), Map.entry("SKYBLOCK_MOTE", "Motes"),
      Map.entry("SKYBLOCK_CARNIVAL_POINT", "Carnival Tokens"), Map.entry("SKYBLOCK_PELT", "Pelts"));
   /** Original-Textur, sonst Kopf, Modell oder Grunditem aus den Item-Daten */
   private static final ItemTex TEX = new ItemTex(n -> null, Map::of, () -> {
   }, null, List::of);
   private static final Map<String, Object> ICONS = new HashMap<>();
   private static long iconsAt;

   private AccText() {
   }

   /** Original-Item, sonst ein Bild, nie null. Fehlende Icons werden alle paar Sekunden neu versucht. */
   static Object icon(String id) {
      long now = System.currentTimeMillis();
      if (now - iconsAt > 5000L) {
         iconsAt = now;
         ICONS.values().removeIf(o -> !(o instanceof ItemStack));
      }
      return ICONS.computeIfAbsent(id, k -> {
         ItemStack st = null;
         try {
            st = TEX.stack(k, Data.name(k));
            if (st == null || st.isEmpty()) {
               st = SbItems.forId(k);
            }
         } catch (Throwable ignored) {
         }
         return st == null || st.isEmpty() ? HudCard.named(Data.name(k)) : st;
      });
   }

   static String item(String id) {
      String m = MONEY.get(id);
      return m != null ? m : Data.name(id);
   }

   static String amount(double n) {
      return Fmt.num(n);
   }

   /** Kurz: was es kostet. */
   public static String price(AccCalc.Step s) {
      AccCalc.Cost c = s.cost();
      if (c == null) {
         return "–";
      }
      if (c.known()) {
         return c.coins() > 0.0 ? Fmt.coins(c.coins()) : Fmt.tr("gratis", "free");
      }
      Map.Entry<String, Double> e = c.extra().entrySet().iterator().next();
      int more = c.extra().size() - 1 + (c.coins() > 0.0 ? 1 : 0);
      return amount(e.getValue()) + " " + item(e.getKey()) + (more > 0 ? " + " + more : "");
   }

   public static String perMp(AccCalc.Step s) {
      double v = s.perMp();
      return Double.isNaN(v) ? "" : v > 0.0 ? Fmt.coins(v) : "0";
   }

   private static boolean bazaar(String id) {
      return Data.bazaar.containsKey(id);
   }

   /** Kurz: woher. */
   public static String how(AccCalc.Step s) {
      AccCalc.Cost c = s.cost();
      if (c == null) {
         return AccData.info(s.id()).soulbound() ? Fmt.tr("nicht kaufbar", "not for sale") : Fmt.tr("gerade kein Angebot", "no offer right now");
      }
      return switch (c.how()) {
         case 'i' -> Fmt.tr("im Inventar", "in your inventory");
         case 'r' -> "Recombobulator";
         case 'b' -> (bazaar(s.id()) ? "Bazaar" : Fmt.tr("Auktionshaus", "Auction House")) + (c.recomb() ? " + Recomb" : "");
         case 'c' -> Fmt.tr("Werkbank", "Craft");
         case 'f' -> "Forge";
         case 'a' -> s.kind() == AccCalc.Kind.CHARGE ? Fmt.tr("aufladen", "charge it") : Fmt.tr("Amboss", "Anvil");
         case 't' -> Fmt.tr("Tausch", "Trade");
         default -> c.who().isEmpty() ? "NPC" : c.who();
      };
   }

   /** Was man für den Weg braucht (Sammlung, Slayer-Stufe …), leer = nichts bekannt. */
   public static String need(AccCalc.Step s) {
      AccData.Info i = AccData.info(s.id());
      boolean craft = s.cost() != null && "cfa".indexOf(s.cost().how()) >= 0 && s.kind() != AccCalc.Kind.CHARGE;
      if ((s.kind() == AccCalc.Kind.NEW || s.kind() == AccCalc.Kind.UPGRADE) && i.quest()) {
         return Fmt.tr("Quest-Fortschritt", "quest progress");
      }
      return craft ? i.req() : "";
   }

   static String title(AccCalc.Step s) {
      return (s.kind() == AccCalc.Kind.RECOMB ? "✦ " : s.kind() == AccCalc.Kind.UPGRADE || s.kind() == AccCalc.Kind.CHARGE ? "▲ " : "") + s.name();
   }

   /** Eine Zeile je Zutat: links Menge und Name, rechts der Preis. */
   static String[] part(AccCalc.Part p) {
      String l = p.id().equals("SKYBLOCK_COIN") ? "Coins" : (p.have() ? "§a✔ " : "§7") + amount(p.count()) + "x " + (p.have() ? "§a" : "§f") + item(p.id());
      return new String[]{l, p.have() ? Fmt.tr("§ahast du", "§ayou have it") : p.coins() > 0.0 ? "§6" + Fmt.coins(p.coins()) : p.coins() < 0.0 ? "§8–" : "§80"};
   }

   /** Zutatenliste; leer, wenn sie nur den Preis wiederholen würde. */
   static List<AccCalc.Part> parts(AccCalc.Cost c) {
      return c == null || c.parts().size() == 1 && c.parts().get(0).id().equals("SKYBLOCK_COIN") ? List.of() : c.parts();
   }

   public static List<Component> tip(AccCalc.Step s) {
      List<Component> l = new ArrayList<>();
      l.add(Component.literal(title(s)).withColor(Theme.rarity(s.tier())));
      int from = s.from() == null ? 0 : s.from().mp();
      l.add(Component.literal("§7Accessory Power §b+" + s.gain() + " §8(" + from + " → " + (from + s.gain()) + ")"));
      AccCalc.Cost c = s.cost();
      switch (s.kind()) {
         case FREE -> l.add(Component.literal(Fmt.tr("§aHast du schon: leg es in die Tasche.", "§aYou have it already: put it into the bag.")));
         case UPGRADE -> l.add(Component.literal(Fmt.tr("§7Ersetzt §f", "§7Replaces §f") + Data.name(s.from().id())));
         default -> {
         }
      }
      if (c == null) {
         l.add(Component.literal("§8" + how(s)));
      } else if (s.kind() != AccCalc.Kind.FREE) {
         l.add(Component.literal("§6" + price(s) + (s.priced() && c.coins() > 0.0 ? " §8· §e" + perMp(s) + Fmt.tr(" pro MP", " per MP") : "") + " §8· §7" + how(s)));
         if (c.how() != 'b' && c.how() != 'r' || c.recomb()) {
            for (AccCalc.Part p : parts(c)) {
               String[] t = part(p);
               l.add(Component.literal(" " + t[0] + " " + t[1]));
            }
         }
      }
      String need = need(s);
      if (!need.isEmpty()) {
         l.add(Component.literal(Fmt.tr("§7Braucht: §f", "§7Needs: §f") + need));
      }
      String or = other(s);
      if (!or.isEmpty()) {
         l.add(Component.literal("§8" + or));
      }
      return l;
   }

   /** Tooltip samt Zeile, was der Klick öffnet. */
   public static List<Component> tipClick(AccCalc.Step s) {
      List<Component> l = tip(s);
      String b = button(s);
      if (!b.isEmpty()) {
         l.add(Component.literal(Fmt.tr("§eKlick: ", "§eClick: ") + b));
      }
      return l;
   }

   /** Der andere Weg, wenn es einen gibt: Auktionshaus-Preis beim Herstellen, Händler beim Kaufen. */
   static String other(AccCalc.Step s) {
      if (s.cost() == null || s.kind() != AccCalc.Kind.NEW && s.kind() != AccCalc.Kind.UPGRADE) {
         return "";
      }
      if (s.cost().how() != 'b') {
         double b = AccBag.MARKET.buy(s.id());
         return b > 0.0 ? Fmt.tr("oder fertig kaufen: ", "or buy it finished: ") + Fmt.coins(b) : "";
      }
      for (AccData.Way w : AccData.info(s.id()).ways()) {
         if (w.kind() == 'n') {
            StringBuilder sb = new StringBuilder();
            w.needs().forEach((k, n) -> sb.append(sb.isEmpty() ? "" : " + ").append(amount(n)).append(' ').append(item(k)));
            return Fmt.tr("oder bei ", "or from ") + w.who() + ": " + sb;
         }
      }
      return "";
   }

   /** Beschriftung des Klicks, leer = es gibt nichts zu öffnen. */
   static String button(AccCalc.Step s) {
      String c = command(s);
      return c.isEmpty() ? "" : c.startsWith("bz ") ? "Bazaar" : c.startsWith("ahs ") ? Fmt.tr("Auktionshaus", "Auction House") : Fmt.tr("Rezept", "Recipe");
   }

   private static String command(AccCalc.Step s) {
      switch (s.kind()) {
         case FREE:
            return "";
         case RECOMB:
            return "bz Recombobulator 3000";
         case CHARGE:
            return (bazaar(AccCalc.THUNDER) ? "bz " : "ahs ") + Data.name(AccCalc.THUNDER);
         default:
      }
      if (s.cost() != null && "cfa".indexOf(s.cost().how()) >= 0) {
         return "viewrecipe " + s.id();
      }
      if (bazaar(s.id())) {
         return "bz " + s.name();
      }
      return AccData.info(s.id()).soulbound() ? "" : "ahs " + s.name();
   }

   /** Klick des Spielers: öffnet Auktionshaus, Bazaar oder Rezept. */
   public static void act(AccCalc.Step s) {
      String c = command(s);
      if (!c.isEmpty()) {
         SkyNetClient.run(c);
      }
   }
}