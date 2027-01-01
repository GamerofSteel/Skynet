package net.skynet.crimson;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Items;
import net.skynet.common.Chat;
import net.skynet.common.HudCard;
import net.skynet.common.Theme;
import net.skynet.common.World;
import net.skynet.qol.Gui;
import net.skynet.qol.SidePanel;

/** Crimson Isle: Ashfang-Uhr, Trophy Fish und Dojo-Punkte; das Fenster zeigt immer nur, was gerade zählt. */
public final class Crimson {
   static final String[] TIER = {"BRONZE", "SILVER", "GOLD", "DIAMOND"};
   private static final int[] TIER_COL = {0xFFC77B3E, 0xFFC9D2DE, 0xFFFFD23F, 0xFF55E6FF};
   static final Pattern TROPHY = Pattern.compile("TROPHY FISH! You caught (?:an? )?(.+?) (BRONZE|SILVER|GOLD|DIAMOND)(?: x(\\d{1,3}))?[!.]");
   static final Pattern MENU = Pattern.compile("^(Bronze|Silver|Gold|Diamond) (?:✖|✔ \\(([\\d,]+)\\))");
   static final Pattern RANK = Pattern.compile("^Your Rank: (\\S+)(?: \\(([\\d,]+)\\))?");
   private static final String[] BELT = {"White", "Yellow", "Green", "Blue", "Brown", "Black"};
   private static final int[] BELT_AT = {0, 1000, 2000, 4000, 6000, 7000};
   private static final double RESET = 46.1;

   private static final Map<String, int[]> SESSION = new LinkedHashMap<>();
   private static long lastFish = 0L;
   private static String lastName = "";
   private static final Set<Integer> ORBS = new HashSet<>();
   private static long ashSeen = 0L;
   private static long ashReset = 0L;
   private static String ashHp = "";
   private static int ticks = 0;

   private Crimson() {
   }

   static void tick(Minecraft mc) {
      if (++ticks % 5 != 0 || mc.level == null || mc.player == null) {
         return;
      }
      String area = World.area();
      if (area.startsWith("Kuudra's Hollow")) {
         Kuudra.tick(mc, area);
         return;
      }
      if (Kuudra.phase >= 0 && Kuudra.doneAt == 0L && ticks % 100 == 0 && !area.isEmpty()) {
         Kuudra.reset(); // Run verlassen
      }
      if (CrimsonConfig.D.ashfangTimer && World.island().equals("Crimson Isle")) {
         ashfang(mc);
      }
   }

   private static void ashfang(Minecraft mc) {
      long now = System.currentTimeMillis();
      boolean fresh = false;
      Set<Integer> live = new HashSet<>();
      for (Entity e : mc.level.entitiesForRendering()) {
         if (!(e instanceof ArmorStand) || e.getCustomName() == null) {
            continue;
         }
         String n = Theme.strip(e.getCustomName().getString());
         if (!n.contains("Ashfang")) {
            continue;
         }
         if (n.contains("Ashfang Follower") || n.contains("Ashfang Underling") || n.contains("Ashfang Acolyte")) {
            live.add(e.getId());
            fresh |= !ORBS.contains(e.getId());
         } else if (n.contains("❤")) {
            ashSeen = now;
            int i = n.lastIndexOf('❤');
            ashHp = n.substring(n.lastIndexOf(' ', i) + 1, i + 1);
         }
      }
      if (fresh && (ashReset == 0L || now - ashReset > 20_000L)) {
         ashReset = now;
      }
      ORBS.clear();
      ORBS.addAll(live);
      if (now - ashSeen > 15_000L) {
         ashReset = 0L;
      }
   }

   static void onChat(String l) {
      if (Chat.isPlayer(l)) {
         return;
      }
      Matcher m = TROPHY.matcher(l);
      if (m.find()) {
         int t = Arrays.asList(TIER).indexOf(m.group(2));
         int n = m.group(3) == null ? 1 : Integer.parseInt(m.group(3));
         lastName = m.group(1).trim();
         lastFish = System.currentTimeMillis();
         SESSION.computeIfAbsent(lastName, k -> new int[4])[t] += n;
         CrimsonConfig.D.trophy.computeIfAbsent(lastName, k -> new int[4])[t] += n;
         CrimsonConfig.save();
      }
   }

   static boolean visible() {
      long now = System.currentTimeMillis();
      return CrimsonConfig.D.hud && (kuudra(now) || ash(now) || fish(now));
   }

   private static boolean kuudra(long now) {
      return CrimsonConfig.D.kuudraSplits && Kuudra.phase >= 0 && (Kuudra.doneAt == 0L || now - Kuudra.doneAt < 60_000L);
   }

   private static boolean ash(long now) {
      return CrimsonConfig.D.ashfangTimer && now - ashSeen < 10_000L;
   }

   private static boolean fish(long now) {
      return CrimsonConfig.D.trophyFish && now - lastFish < 600_000L && World.island().equals("Crimson Isle");
   }

   static HudCard card(boolean preview) {
      long now = System.currentTimeMillis();
      boolean k = kuudra(now);
      boolean a = !k && ash(now);
      HudCard c = new HudCard(k || preview ? "Kuudra" + (Kuudra.tier > 0 ? " T" + Kuudra.tier : "") : a ? "Ashfang" : "Trophy Fish",
         k || preview ? HudCard.item("KUUDRA_TIER_KEY", Items.MAGMA_CREAM) : a ? HudCard.item("ASHFANG_FOLLOWER", Items.BLAZE_POWDER) : HudCard.item("BLOBFISH_DIAMOND", Items.PUFFERFISH),
         0xFFFF7A3C).live(true);
      if (k) {
         Kuudra.card(c, now);
      } else if (a) {
         c.row(null, "Health", 0xFFF2F5FA, "", ashHp, 0xFFFF5B5B);
         if (ashReset > 0L) {
            double left = Math.max(0.0, RESET - (now - ashReset) / 1000.0);
            c.progress("Blazes return", String.format(Locale.ROOT, "%.1fs", left), left / RESET, left < 6.0 ? 0xFFFF5B5B : 0xFFFFC23D);
         }
      } else if (fish(now)) {
         int[] sum = new int[4];
         SESSION.values().forEach(v -> {
            for (int i = 0; i < 4; i++) {
               sum[i] += v[i];
            }
         });
         c.sub(sum[0] + sum[1] + sum[2] + sum[3] + " this session");
         for (int i = 3; i >= 0; i--) {
            if (sum[i] > 0) {
               c.row(null, TIER[i].charAt(0) + TIER[i].substring(1).toLowerCase(Locale.ROOT), TIER_COL[i], "", String.valueOf(sum[i]), 0xFFF2F5FA);
            }
         }
         int[] all = CrimsonConfig.D.trophy.getOrDefault(lastName, new int[4]);
         c.section("Last: " + lastName);
         List<String> miss = new ArrayList<>();
         for (int i = 0; i < 4; i++) {
            if (all[i] == 0) {
               miss.add(TIER[i].charAt(0) + TIER[i].substring(1).toLowerCase(Locale.ROOT));
            }
         }
         c.row(null, "Caught in total", 0xFFB4BECF, "", String.valueOf(all[0] + all[1] + all[2] + all[3]), 0xFFF2F5FA);
         c.note(miss.isEmpty() ? "All four tiers done" : "Missing: " + String.join(", ", miss));
      } else {
         c.row(null, "Supplies", 0xFFB4BECF, "-1.2s", "28.4s", 0xFF4CF07A).row(null, "▶ Build", 0xFFFFFFFF, "", "14.9s", 0xFF4CF07A)
            .row(null, "Fuel & Stun", 0xFFB4BECF, "", "best 41.0s", 0xFF8D99AE).progress("Ballista · 3 helping", "62%", 0.62, 0xFF6FD8FF);
      }
      return c;
   }

   // ---- Menüs: Dojo und Odger ----

   private static final net.skynet.common.Weak seen = new net.skynet.common.Weak();
   private static long seenAt = 0L;
   private static SidePanel panel;

   static void menu(AbstractContainerScreen<?> s, GuiGraphicsExtractor g) {
      long now = System.currentTimeMillis();
      if (!seen.is(s) || now - seenAt > 1000L) {
         seen.set(s);
         seenAt = now;
         panel = null;
         if (Gui.inSkyBlock()) {
            Map<String, List<String>> lore = new LinkedHashMap<>();
            for (Slot sl : s.getMenu().slots) {
               if (!(sl.container instanceof Inventory) && !sl.getItem().isEmpty()) {
                  lore.put(Gui.name(sl.getItem()), Gui.lore(sl.getItem()));
               }
            }
            if (CrimsonConfig.D.dojoPoints) {
               panel = dojo(lore);
            }
            if (panel == null && Gui.title(s).startsWith("Trophy Fish")) {
               panel = odger(lore);
            }
         }
      }
      if (panel != null) {
         panel.draw(s, g);
      }
   }

   static SidePanel dojo(Map<String, List<String>> menu) {
      int sum = 0;
      int n = 0;
      String worst = "";
      int low = Integer.MAX_VALUE;
      SidePanel p = new SidePanel("Dojo", 0xFFFF7A3C);
      for (Map.Entry<String, List<String>> e : menu.entrySet()) {
         if (!e.getKey().startsWith("Test of ")) {
            continue;
         }
         for (String l : e.getValue()) {
            Matcher m = RANK.matcher(l);
            if (m.find()) {
               int pts = m.group(2) == null ? 0 : Integer.parseInt(m.group(2).replace(",", ""));
               n++;
               sum += pts;
               if (pts < low) {
                  low = pts;
                  worst = e.getKey();
               }
               p.row(e.getKey(), (pts >= 1000 ? "§6" : pts >= 800 ? "§a" : "§f") + pts + " §7" + m.group(1));
               break;
            }
         }
      }
      if (n == 0) {
         return null;
      }
      int b = 0;
      while (b + 1 < BELT_AT.length && sum >= BELT_AT[b + 1]) {
         b++;
      }
      p.section("Total");
      p.row("Points", "§6" + String.format(Locale.ROOT, "%,d", sum) + "§7/7,000");
      p.row("Belt", "§f" + BELT[b]);
      if (b + 1 < BELT_AT.length) {
         p.row(BELT[b + 1] + " belt in", "§e" + String.format(Locale.ROOT, "%,d", BELT_AT[b + 1] - sum));
         p.row("Most to gain", "§b" + worst.substring(8) + " §7+" + (1000 - low));
      }
      return p;
   }

   static SidePanel odger(Map<String, List<String>> menu) {
      int[] have = new int[4];
      int fish = 0;
      boolean changed = false;
      List<String> miss = new ArrayList<>();
      for (Map.Entry<String, List<String>> e : menu.entrySet()) {
         int[] v = new int[4];
         boolean hit = false;
         for (String l : e.getValue()) {
            Matcher m = MENU.matcher(l);
            if (m.find()) {
               hit = true;
               int t = Arrays.asList(TIER).indexOf(m.group(1).toUpperCase(Locale.ROOT));
               v[t] = m.group(2) == null ? 0 : Integer.parseInt(m.group(2).replace(",", ""));
            }
         }
         if (!hit) {
            continue;
         }
         fish++;
         changed |= !Arrays.equals(CrimsonConfig.D.trophy.put(e.getKey(), v), v);
         for (int i = 0; i < 4; i++) {
            if (v[i] > 0) {
               have[i]++;
            }
         }
         if (v[2] == 0) {
            miss.add(e.getKey());
         }
      }
      if (fish == 0) {
         return null;
      }
      if (changed) {
         CrimsonConfig.save();
      }
      SidePanel p = new SidePanel("Trophy Fish", 0xFFFF7A3C);
      for (int i = 3; i >= 0; i--) {
         p.row(TIER[i].charAt(0) + TIER[i].substring(1).toLowerCase(Locale.ROOT), (have[i] == fish ? "§a" : "§f") + have[i] + "§7/" + fish);
      }
      if (!miss.isEmpty()) {
         p.section("Missing Gold");
         for (int i = 0; i < Math.min(8, miss.size()); i++) {
            p.row("§7" + miss.get(i), "");
         }
      }
      return p;
   }
}
