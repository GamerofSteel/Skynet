package net.skynet.dungeons;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class Terminals {
   private static final int OK = -1875586151;
   private static final int NEXT2 = -2130716822;
   private static final int NEXT3 = 1895800643;
   private static final Pattern STARTS = Pattern.compile("What starts with: '(\\w)'\\?");
   private static final Pattern COLOR = Pattern.compile("Select all the ([A-Z ]+) items!");
   private static final String[] RUBIX = new String[]{"red", "orange", "yellow", "green", "blue"};

   private Terminals() {
   }

   public static void draw(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, Font f) {
      if (Config.D.terminals) {
         String t = Gui.title(s);
         List<Slot> slots = Gui.chestSlots(s);
         if (t.startsWith("Correct all the panes")) {
            panes(s, g, slots);
         } else if (t.startsWith("Click in order")) {
            order(s, g, f, slots);
         } else if (t.startsWith("What starts with")) {
            Matcher m = STARTS.matcher(t);
            if (m.find()) {
               startsWith(s, g, slots, m.group(1).toLowerCase(Locale.ROOT));
            }
         } else if (t.startsWith("Select all the")) {
            Matcher m = COLOR.matcher(t);
            if (m.find()) {
               colors(s, g, slots, m.group(1).trim().toLowerCase(Locale.ROOT));
            }
         } else if (t.startsWith("Change all to same color")) {
            rubix(s, g, f, slots);
         } else if (t.startsWith("Click the button on time")) {
            melody(s, g, slots);
         }
      }
   }

   private static void panes(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, List<Slot> slots) {
      for (Slot sl : slots) {
         if (Gui.itemId(sl.getItem()).equals("red_stained_glass_pane")) {
            Gui.mark(g, s, sl, -1875586151);
         }
      }
   }

   private static void order(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, Font f, List<Slot> slots) {
      List<Slot> todo = new ArrayList<>();

      for (Slot sl : slots) {
         if (Gui.itemId(sl.getItem()).equals("red_stained_glass_pane")) {
            todo.add(sl);
         }
      }

      todo.sort(Comparator.comparingInt(slx -> slx.getItem().getCount()));
      int[] cols = new int[]{-1875586151, -2130716822, 1895800643};

      for (int i = 0; i < Math.min(3, todo.size()); i++) {
         Slot sl = todo.get(i);
         Gui.mark(g, s, sl, cols[i]);
         if (i == 0) {
            Gui.frame(g, s, sl, -13315175);
         }
      }
   }

   private static boolean clicked(ItemStack st) {
      return st.hasFoil();
   }

   private static void startsWith(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, List<Slot> slots, String letter) {
      for (Slot sl : slots) {
         ItemStack st = sl.getItem();
         if (!st.isEmpty() && !clicked(st) && !Gui.itemId(st).contains("glass_pane") && Gui.name(st).toLowerCase(Locale.ROOT).startsWith(letter)) {
            Gui.mark(g, s, sl, -1875586151);
         }
      }
   }

   static boolean colorMatch(String id, String color) {
      String c = color.replace(' ', '_');
      if (c.equals("silver")) {
         c = "light_gray";
      }

      switch (c) {
         case "white":
            if (id.equals("bone_meal")) {
               return true;
            }
            break;
         case "blue":
            if (id.equals("lapis_lazuli")) {
               return true;
            }
            break;
         case "black":
            if (id.equals("ink_sac")) {
               return true;
            }
            break;
         case "brown":
            if (id.equals("cocoa_beans")) {
               return true;
            }
      }

      return id.startsWith(c + "_");
   }

   private static void colors(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, List<Slot> slots, String color) {
      for (Slot sl : slots) {
         ItemStack st = sl.getItem();
         if (!st.isEmpty() && !clicked(st)) {
            String id = Gui.itemId(st);
            if (!id.equals("black_stained_glass_pane") && colorMatch(id, color)) {
               Gui.mark(g, s, sl, -1875586151);
            }
         }
      }
   }

   private static void rubix(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, Font f, List<Slot> slots) {
      List<Slot> cells = new ArrayList<>();
      List<Integer> colors = new ArrayList<>();

      for (Slot sl : slots) {
         String id = Gui.itemId(sl.getItem());
         if (id.endsWith("_stained_glass_pane")) {
            String c = id.replace("_stained_glass_pane", "");

            for (int k = 0; k < RUBIX.length; k++) {
               if (RUBIX[k].equals(c)) {
                  cells.add(sl);
                  colors.add(k);
               }
            }
         }
      }

      if (!cells.isEmpty()) {
         int best = 0;
         int bestCost = Integer.MAX_VALUE;

         for (int target = 0; target < 5; target++) {
            int cost = 0;

            for (int c : colors) {
               int d = Math.floorMod(target - c, 5);
               cost += Math.min(d, 5 - d);
            }

            if (cost < bestCost) {
               bestCost = cost;
               best = target;
            }
         }

         for (int i = 0; i < cells.size(); i++) {
            int d = Math.floorMod(best - colors.get(i), 5);
            if (d != 0) {
               boolean left = d <= 2;
               int n = left ? d : 5 - d;
               Slot sl = cells.get(i);
               Gui.mark(g, s, sl, left ? 1614074777 : 1627086703);
               String txt = String.valueOf(left ? n : -n);
               int x = Gui.left(s) + sl.x + 8 - f.width(txt) / 2;
               int y = Gui.top(s) + sl.y + 4;
               g.nextStratum();
               g.text(f, txt, x, y, left ? -13315175 : -303249, true);
            }
         }
      }
   }

   private static void melody(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, List<Slot> slots) {
      int target = -1;

      for (Slot sl : slots) {
         if (sl.index > 8) {
            break;
         }

         if (Gui.itemId(sl.getItem()).equals("magenta_stained_glass_pane") || Gui.itemId(sl.getItem()).equals("purple_stained_glass_pane")) {
            target = sl.index % 9;
         }
      }

      if (target >= 0) {
         for (Slot sl : slots) {
            if (sl.index % 9 == target && sl.index > 8 && sl.index < 45) {
               Gui.mark(g, s, sl, 816286714);
            }
         }

         for (Slot sl : slots) {
            if (Gui.itemId(sl.getItem()).equals("lime_stained_glass_pane")) {
               int row = sl.index / 9;
               if (sl.index % 9 == target) {
                  Slot button = row * 9 + 7 < slots.size() ? slots.get(row * 9 + 7) : null;
                  if (button != null) {
                     Gui.mark(g, s, button, -1875586151);
                     Gui.frame(g, s, button, -13315175);
                  }
               }
            }
         }
      }
   }
}
