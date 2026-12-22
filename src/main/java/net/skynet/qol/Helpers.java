package net.skynet.qol;

import com.mojang.blaze3d.platform.InputConstants;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.skynet.common.Fx;
import net.skynet.Safe;
import net.skynet.compat.After;
import net.skynet.gui.Theme;

/** Kleine Menue-Helfer: Rechner in Eingabe-Schildern, Wardrobe-Tasten, New Year Cakes, Amboss, Uhrzeiten, Anruf-Knoepfe. */
public final class Helpers {
   private static final Pattern WARDROBE = Pattern.compile("^(?:Wardrobe \\(\\d+/\\d+\\)|(?:\\(\\d+/\\d+\\) )?(?:Armor|Equipment) Sets)$");
   private static final Pattern CAKE_BOUGHT = Pattern.compile("^You purchased New Year Cake \\(Year (\\d+)\\) for .+ coins!$");
   private static final Pattern COMMISSION = Pattern.compile("^([\\w' ]+) Commission Complete! Visit the King to claim your rewards!$");
   private static final Pattern NPC = Pattern.compile("^\\[NPC] (Fred): .*$");
   static final Pattern IN = Pattern.compile("^(?:Starts|Ends|Next|Begins|Opens|Closes)[A-Za-z ]* in:? (?=\\d)(?:(\\d+)d ?)?(?:(\\d+)h ?)?(?:(\\d+)m ?)?(?:(\\d+)s)?$");
   private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH);
   /** Item -> Zaehler (Sekunden) */
   private static final Map<String, String> AGE = Map.of("DARK_CACAO_TRUFFLE", "seconds_held", "MOBY_DUCK", "seconds_held", "ROSEWATER_FLASK", "seconds_held", "NOT_VERY_MOLDY_BREAD", "seconds_held",
      "DISCRITE", "rift_discrite_seconds", "NEW_BOTTLE_OF_JYRRE", "bottle_of_jyrre_seconds", "TRAINING_WEIGHTS", "trainingWeightsHeldTime");
   public static String[] sign;
   private static long pressedAt;

   private Helpers() {
   }

   static void register() {
      ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
         if (screen instanceof AbstractSignEditScreen) {
            sign = null;
            After.draw(screen, g -> Safe.run("sign calc", () -> preview(g, screen.width)));
            ScreenKeyboardEvents.allowKeyPress(screen).register((sc, e) -> Safe.get("sign enter", () -> !enter(sc, e), true));
         } else if (screen instanceof AbstractContainerScreen<?> s && !Gui.foreign(screen)) {
            ScreenKeyboardEvents.allowKeyPress(screen).register((sc, e) -> Safe.get("wardrobe key", () -> !wardrobe(s, e), true));
         }
      });
   }

   // ---------- Rechner ----------

   /** Hypixels Eingabe-Schild: Zeile 2 besteht aus Pfeilen. */
   private static boolean input(String[] m) {
      return m != null && m.length > 1 && m[1] != null && m[1].startsWith("^^^") && Gui.inSkyBlock();
   }

private static final Pattern BUY_MAX = Pattern.compile("Buy up to ([\\d,]+)x\\.");
private static long buyMax;
private static long buyMaxAt;

/** Bazaar: groesste erlaubte Menge aus dem Menü vor dem Schild merken */
static void seen(AbstractContainerScreen<?> s) {
   if (Gui.title(s).startsWith("How many do you want?")) {
      for (Slot sl : s.getMenu().slots) {
         Matcher m = sl.index < 54 ? BUY_MAX.matcher(String.join(" ", Gui.lore(sl.getItem()))) : null;
         if (m != null && m.find()) {
            buyMax = Long.parseLong(m.group(1).replace(",", ""));
            buyMaxAt = System.currentTimeMillis();
         }
      }
   }
}

/** Rechnung auf dem Schild, dazu "max" direkt nach dem Bazaar-Menü */
static String solve(String in) {
   return withMax(in, System.currentTimeMillis() - buyMaxAt < 30_000L ? buyMax : 0);
}

static String withMax(String in, long max) {
   String t = in.trim().toLowerCase(Locale.ROOT);
   if (max > 0 && t.contains("max")) {
      return t.equals("max") ? String.valueOf(max) : CalcMath.solve(t.replace("max", String.valueOf(max)));
   }
   return CalcMath.solve(in);
}

public static void signDone(String[] m) {
      Safe.run("sign done", () -> {
         if (QolConfig.D.signCalculator && input(m)) {
            String r = solve(m[0]);
            if (r != null) {
               m[0] = r;
            }
         }
      });
      sign = null;
   }

   private static boolean enter(net.minecraft.client.gui.screens.Screen s, KeyEvent e) {
      if (!QolConfig.D.signCalculator || !input(sign) || e.key() != InputConstants.KEY_RETURN && e.key() != InputConstants.KEY_NUMPADENTER) {
         return false;
      }
      s.onClose();
      return true;
   }

   private static void preview(GuiGraphicsExtractor g, int w) {
      if (!QolConfig.D.signCalculator || !input(sign)) {
         return;
      }
      String r = solve(sign[0]);
      if (r == null) {
         return;
      }
      String t = "§7= §a" + String.format(Locale.ROOT, "%,.1f", Double.parseDouble(r)).replaceAll("\\.0$", "") + " §8· Enter";
      var f = Minecraft.getInstance().font;
      int tw = f.width(t);
      Theme.box(g, w / 2 - tw / 2 - 8, 52, tw + 16, 18, 0xF0140E2A, 0xFFB57CFF);
      g.text(f, t, w / 2 - tw / 2, 57, -1, false);
   }

   // ---------- Wardrobe ----------

   /** Hotbar-Tasten 1-9 druecken den Knopf unter dem Outfit. */
   private static boolean wardrobe(AbstractContainerScreen<?> s, KeyEvent e) {
      Minecraft mc = Minecraft.getInstance();
      if (!QolConfig.D.wardrobeKeys || InvSearch.active() || !Gui.inSkyBlock() || !WARDROBE.matcher(Gui.title(s)).matches() || mc.gameMode == null || mc.player == null) {
         return false;
      }
      for (int i = 0; i < 9; i++) {
         if (!mc.options.keyHotbarSlots[i].matches(e)) {
            continue;
         }
         long now = System.currentTimeMillis();
         ItemStack b = s.getMenu().slots.size() > 36 + i ? s.getMenu().slots.get(36 + i).getItem() : ItemStack.EMPTY;
         if (now - pressedAt > 250L && (b.is(Items.DYE.gray()) || b.is(Items.DYE.pink()))) { // gruen = schon angezogen
            pressedAt = now;
            mc.gameMode.handleContainerInput(s.getMenu().containerId, 36 + i, 0, ContainerInput.PICKUP, mc.player);
         }
         return true;
      }
      return false;
   }

   // ---------- Slots ----------

   private static CompoundTag tag(ItemStack st) {
      CustomData cd = st.get(DataComponents.CUSTOM_DATA);
      return cd == null ? new CompoundTag() : cd.copyTag();
   }

   static int cake(ItemStack st) {
      return st.is(Items.CAKE) && "NEW_YEAR_CAKE".equals(Gui.sbId(st)) ? tag(st).getIntOr("new_years_cake", -1) : -1;
   }

   static void slot(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, Slot sl) {
      ItemStack st = sl.getItem();
      if (QolConfig.D.cakeHelper && st.is(Items.CAKE)) {
         int year = cake(st);
         if (year > 0) {
            String t = Gui.title(s);
            if (t.startsWith("New Year Cake Bag")) {
               if (QolConfig.D.cakes.add(year)) {
                  QolConfig.save();
               }
            } else if (t.startsWith("Auctions") || t.equals("Auctions Browser")) {
               g.fill(sl.x, sl.y, sl.x + 16, sl.y + 16, QolConfig.D.cakes.contains(year) ? 0x90FF4040 : 0x9040FF60);
            }
         }
      }
      if (QolConfig.D.anvilHelper && st.is(Items.ENCHANTED_BOOK) && sl.index >= 54 && Gui.title(s).equals("Anvil") && s.getMenu().slots.size() > 54) {
         ItemStack a = s.getMenu().slots.get(29).getItem();
         ItemStack b = s.getMenu().slots.get(33).getItem();
         ItemStack one = a.is(Items.ENCHANTED_BOOK) && b.isEmpty() ? a : b.is(Items.ENCHANTED_BOOK) && a.isEmpty() ? b : null;
         if (one != null) {
            CompoundTag want = tag(one).getCompoundOrEmpty("enchantments");
            if (!want.isEmpty() && want.equals(tag(st).getCompoundOrEmpty("enchantments"))) {
               g.fill(sl.x, sl.y, sl.x + 16, sl.y + 16, 0x9040FF60);
            }
         }
      }
   }

   // ---------- Tooltips ----------

   /** "Starts in: 3d 2h" -> Zeitpunkt in Ortszeit, -1 = keine solche Zeile */
   static long at(String line, long now) {
      Matcher m = IN.matcher(line.trim());
      if (!m.matches()) {
         return -1L;
      }
      long[] u = {86400L, 3600L, 60L, 1L};
      long t = 0;
      for (int i = 0; i < 4; i++) {
         t += m.group(i + 1) == null ? 0 : Long.parseLong(m.group(i + 1)) * u[i];
      }
      return now + t * 1000L;
   }

   private static final Pattern MISSING = Pattern.compile("([\\d,]+)x (?:missing )?items\\.");

   /** Bazaar, Order options: fehlende Menge einer Order oder null. */
   static String missing(AbstractContainerScreen<?> s, Slot sl) {
      if (!QolConfig.D.reorderCopy || sl == null || !Gui.title(s).startsWith("Order options") || !Gui.name(sl.getItem()).equals("Cancel Order")) {
         return null;
      }
      Matcher m = MISSING.matcher(String.join(" ", Gui.lore(sl.getItem())));
      return m.find() ? m.group(1).replace(",", "") : null;
   }

   /** immer true: der Klick geht normal weiter */
   static boolean click(AbstractContainerScreen<?> s, boolean ctrl) {
      String n = ctrl ? missing(s, WikiLookup.hovered(s)) : null;
      if (n != null) {
         Minecraft.getInstance().keyboardHandler.setClipboard(n);
         Fx.msg("§6[SkyNet]", "§7Copied §e" + n + "§7. Paste it as the amount of your new order.");
      }
      return true;
   }

   /** Endermen-Geraeusche im End (nicht beim Slayer-Boss, der klingt anders) */
   public static boolean mute(net.minecraft.client.resources.sounds.SoundInstance s) {
      try {
         String p = s.getIdentifier().getPath();
         boolean end = QolConfig.D.muteEndermen && p.startsWith("entity.enderman.") && !p.endsWith("teleport"), ph = QolConfig.D.mutePhantoms && p.startsWith("entity.phantom.");
         if (!end && !ph || !Gui.inSkyBlock()) {
            return false;
         }
         String i = net.skynet.common.World.island();
         return end && i.equals("The End") || ph && (i.equals("Galatea") || i.contains("Safari"));
      } catch (Throwable t) {
         return false;
      }
   }

   static void tooltip(ItemStack st, List<Component> lines) {
      if (st == null || st.isEmpty() || !Gui.inSkyBlock()) {
         return;
      }
      if (QolConfig.D.reorderCopy && Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> b && Gui.name(st).equals("Cancel Order")) {
         for (Slot sl : b.getMenu().slots) {
            if (sl.getItem() == st && missing(b, sl) != null) {
               lines.add(Component.literal("§6SkyNet §7Ctrl + click copies the amount"));
            }
         }
      }
      if (QolConfig.D.localTimes && Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?>) {
         for (int i = 1; i < lines.size(); i++) {
            long t = at(Gui.strip(lines.get(i).getString()), System.currentTimeMillis());
            if (t > 0) {
               lines.add(++i, Component.literal("§6SkyNet §7= §f" + WHEN.format(Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()))));
            }
         }
      }
      String key = QolConfig.D.evolvingItems ? AGE.get(Gui.sbId(st)) : null;
      if (key != null) {
         int sec = tag(st).getIntOr(key, 0);
         if (sec > 0) {
            double max = key.startsWith("training") ? 330_000.0 : 1_080_000.0;
            lines.add(Component.literal("§6SkyNet §7Age: §f" + String.format(Locale.ROOT, "%,.1f§8/§7%.0f h §d(%.1f%%)", sec / 3600.0, max / 3600.0, Math.min(100, sec * 100.0 / max))));
         }
      }
   }

   // ---------- Chat ----------

   static void onChat(String s, Component msg) {
      Matcher c = CAKE_BOUGHT.matcher(s);
      if (c.matches()) {
         QolConfig.D.cakes.add(Integer.parseInt(c.group(1)));
         QolConfig.save();
         return;
      }
      if (!QolConfig.D.callButtons) {
         return;
      }
      if (COMMISSION.matcher(s).matches()) {
         button("§aCall Queen Mismyla to claim", "/call mismyla");
         return;
      }
      Matcher n = NPC.matcher(s);
      if (n.matches() && garbled(msg)) {
         button("§eBad signal. Call " + n.group(1) + " again", "/call " + n.group(1).toLowerCase(Locale.ROOT));
      }
   }

   private static boolean garbled(Component c) {
      if (c.getStyle().isObfuscated() || c.getString().contains("§k")) {
         return true;
      }
      for (Component p : c.getSiblings()) {
         if (garbled(p)) {
            return true;
         }
      }
      return false;
   }

   /** Nur ein Knopf: der Befehl geht erst mit dem Klick raus. */
   private static void button(String text, String cmd) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         mc.player.sendSystemMessage(Component.literal("§d[SkyNet] " + text + " §b§l[CALL]").withStyle(st -> st.withClickEvent(new ClickEvent.RunCommand(cmd))));
      }
   }
}
