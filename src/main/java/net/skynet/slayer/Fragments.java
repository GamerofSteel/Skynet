package net.skynet.slayer;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

/**
 * Slayer-Fragments (seit 0.27.4, Drop von T4/T5-Minibossen mit Fragment Extract).
 * Kein RNG-Drop: nur ein kurzer Titel-Alert + eigener Zähler (zählt zum Profit).
 * Erkennung über Chat (tolerant, die genaue Hypixel-Nachricht ist unbekannt) und als Fallback
 * über den Inventar-Zähler.
 */
public final class Fragments {
   public record Frag(String name, SlayerType type, String icon) {
   }

   public static final List<Frag> ALL = List.of(
      new Frag("Revenant Fragment", SlayerType.REVENANT, "revenant_fragment"),
      new Frag("Tarantula Fragment", SlayerType.TARANTULA, "tarantula_fragment"),
      new Frag("Sven Fragment", SlayerType.SVEN, "sven_fragment"),
      new Frag("Voidgloom Fragment", SlayerType.VOIDGLOOM, "voidgloom_fragment"),
      new Frag("Inferno Fragment", SlayerType.INFERNO, "inferno_fragment")
   );
   private static final Pattern PLAYER_CHAT = Pattern.compile("^(?:Party|Guild|Co-op|Officer) >.*|^(?:From|To) .*|^\\[[^\\]]+\\] [A-Za-z0-9_]{1,16}: .*|^[A-Za-z0-9_]{1,16}: .*");
   private static final Pattern NOT_A_DROP = Pattern.compile(
      "(?i)\\[SkyNet\\]|bazaar|auction|\\bBIN\\b|bought|purchased|sold|listed|claimed|collected|trade|sack|withdr|deposit|crafted|salvag|upgraded|applied|combined"
   );
   private static final Pattern DROP_WORD = Pattern.compile("(?i)drop|found|obtain|got |received|loot|extract|\\+\\d|^\\S*!");
   private static final Map<String, Long> CHAT_AT = new HashMap<>();
   private static final Map<String, Integer> INV = new HashMap<>();
   private static Object invLevel = null;
   private static int ticks = 0;
   private static long lastContainerAt = 0L;
   private static long lastTradeAt = 0L;

   private Fragments() {
   }

   public static Frag of(SlayerType t) {
      for (Frag f : ALL) {
         if (f.type == t) {
            return f;
         }
      }

      return null;
   }

   private static Frag find(String text) {
      String lo = text.toLowerCase(Locale.ROOT);

      for (Frag f : ALL) {
         if (lo.contains(f.name.toLowerCase(Locale.ROOT))) {
            return f;
         }
      }

      return null;
   }

   /** @return true, wenn die Zeile ein Fragment-Drop war (dann nicht weiter als RNG-Drop behandeln). */
   static boolean onChat(String l) {
      if (NOT_A_DROP.matcher(l).find()) {
         if (find(l) != null) {
            lastTradeAt = System.currentTimeMillis();
         }

         return false;
      }

      Frag f = find(l);
      if (f == null || PLAYER_CHAT.matcher(l).matches()) {
         return false;
      }

      // Nur Zeilen, die nach Drop aussehen ("RARE DROP! Revenant Fragment", "You found a Revenant Fragment!", "+1 Revenant Fragment" …)
      if (!DROP_WORD.matcher(l).find() && !l.equalsIgnoreCase(f.name)) {
         return false;
      }

      long now = System.currentTimeMillis();
      Long last = CHAT_AT.get(f.name);
      CHAT_AT.put(f.name, now);
      if (last != null && now - last < 3000L) {
         return true;
      }

      register(f);
      return true;
   }

   static void tick(Minecraft mc) {
      if (mc.player == null) {
         return;
      }

      long now = System.currentTimeMillis();
      if (mc.gui.screen() instanceof AbstractContainerScreen) {
         lastContainerAt = now;
      }

      if (++ticks % 10 != 0) {
         return;
      }

      if (mc.level != invLevel) {
         invLevel = mc.level;
         INV.clear();
      }

      for (Frag f : ALL) {
         int n = 0;
         String lo = f.name.toLowerCase(Locale.ROOT);

         for (ItemStack st : mc.player.getInventory().getNonEquipmentItems()) {
            if (!st.isEmpty() && Theme.clean(st.getHoverName().getString()).toLowerCase(Locale.ROOT).equals(lo)) {
               n += st.getCount();
            }
         }

         Integer before = INV.put(f.name, n);
         if (before != null && n > before) {
            Long chat = CHAT_AT.get(f.name);
            boolean viaChat = chat != null && now - chat < 15000L;
            boolean trade = now - lastContainerAt < 4000L || now - lastTradeAt < 15000L || mc.gui.screen() != null;
            if (!viaChat && !trade && Slayer.recentlyActive()) {
               for (int i = 0; i < n - before; i++) {
                  register(f);
               }
            }
         }
      }
   }

   private static void register(Frag f) {
      Config.Drop d = new Config.Drop(f.name, SkyItems.idOf(f.name), f.type.name(), 0, 0.0);
      double v = price(f);
      if (!Double.isNaN(v) && v > 0.0) {
         d.value = v;
      }

      Config.D.fragments.add(d);
      Config.save();
      Session.add(Profit.unit(d.name, d.id, d.value));
      if (Config.D.fragmentAlert) {
         alert(f);
      }
   }

   public static void alert(Frag f) {
      Minecraft mc = Minecraft.getInstance();
      mc.execute(() -> {
         try {
            mc.gui.hud.setTimes(4, 40, 10);
            mc.gui.hud.setSubtitle(Component.literal("§f" + f.name + " §7(" + f.type.display + ")"));
            mc.gui.hud.setTitle(Component.literal("§d§lFRAGMENT DROP!"));
            if (mc.player != null) {
               mc.player.playSound((SoundEvent)SoundEvents.NOTE_BLOCK_PLING.value(), 1.0F, 1.2F);
            }
         } catch (Exception var2) {
         }
      });
   }

   public static double price(Frag f) {
      return SkyItems.price(f.name, SkyItems.idOf(f.name));
   }

   public static int count(SlayerType t) {
      int n = 0;

      for (Config.Drop d : Config.D.fragments) {
         if (d.slayer.equals(t.name())) {
            n++;
         }
      }

      return n;
   }

   /** Summe der Fragment-Werte (eingefrorener Preis beim Drop, sonst aktueller Preis). [Wert, ohne Preis] */
   public static double[] value(SlayerType t) {
      double sum = 0.0;
      int unpriced = 0;
      boolean froze = false;

      for (Config.Drop d : Config.D.fragments) {
         if (d.slayer.equals(t.name())) {
            if (d.value <= 0.0) {
               double v = SkyItems.price(d.name, d.id);
               if (!Double.isNaN(v) && v > 0.0) {
                  d.value = v;
                  froze = true;
               }
            }

            if (d.value > 0.0) {
               sum += d.value;
            } else {
               unpriced++;
            }
         }
      }

      if (froze) {
         Config.save();
      }

      return new double[]{sum, unpriced};
   }

   public static void adjust(SlayerType t, int delta) {
      Frag f = of(t);
      if (f == null) {
         return;
      }

      if (delta > 0) {
         Config.Drop d = new Config.Drop(f.name, SkyItems.idOf(f.name), t.name(), 0, 0.0);
         d.manual = true;
         d.at = 0L;
         Config.D.fragments.add(0, d);
      } else {
         int idx = -1;

         for (int i = 0; i < Config.D.fragments.size(); i++) {
            Config.Drop d = Config.D.fragments.get(i);
            if (d.slayer.equals(t.name())) {
               if (d.manual) {
                  idx = i;
                  break;
               }

               if (idx < 0) {
                  idx = i;
               }
            }
         }

         if (idx < 0) {
            return;
         }

         Config.D.fragments.remove(idx);
      }

      Config.save();
   }
}
