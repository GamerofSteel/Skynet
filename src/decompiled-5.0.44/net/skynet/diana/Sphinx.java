package net.skynet.diana;

import java.lang.reflect.Field;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.Slot;

public final class Sphinx {
   private static final Map<String, String> QA = Map.ofEntries(
      Map.entry("how do you obtain the dark purple dye", "Dark Auction"),
      Map.entry("how many floors are there in the catacombs", "7"),
      Map.entry("what does junker joel collect", "Junk"),
      Map.entry("what is the first type of slayer maddox offers", "Zombie"),
      Map.entry("what item do you use to kill pests", "Vacuum"),
      Map.entry("what type of mob is exclusive to the fishing festival", "Shark"),
      Map.entry("where is the titanoboa found", "Backwater Bayou"),
      Map.entry("where is trevor the trapper found", "Mushroom Desert"),
      Map.entry("which item rarity comes after mythic", "Divine"),
      Map.entry("which of these is not a pet", "Slime"),
      Map.entry("which of these is not a type of gemstone", "Prismite"),
      Map.entry("which type of gemstone has the lowest breaking power", "Ruby"),
      Map.entry("who helps you apply rod parts", "Roddy"),
      Map.entry("who owns the gold essence shop", "Marigold"),
      Map.entry("who runs the chocolate factory", "Hoppity")
   );
   public static volatile String answer = null;
   public static volatile long askedAt = 0L;
   public static volatile long rightAt = 0L;
   private static Field leftF;
   private static Field topF;

   private Sphinx() {
   }

   public static boolean active() {
      return answer != null && System.currentTimeMillis() - askedAt < 60000L;
   }

   public static boolean rewardWindow() {
      return System.currentTimeMillis() - rightAt < 12000L;
   }

   private static String norm(String s) {
      return Theme.clean(s).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim();
   }

   public static void onChat(String raw) {
      String s = Theme.strip(raw);
      if (s.contains("Right answer!") && s.contains("Sphinx")) {
         rightAt = System.currentTimeMillis();
         answer = null;
      } else if (s.contains("Wrong answer!") && s.contains("Sphinx")) {
         answer = null;
      } else {
         String n = norm(s);

         for (Entry<String, String> e : QA.entrySet()) {
            if (n.contains(e.getKey())) {
               boolean fresh = !e.getValue().equals(answer) || !active();
               answer = e.getValue();
               askedAt = System.currentTimeMillis();
               if (fresh) {
                  announce();
               }

               return;
            }
         }
      }
   }

   private static void announce() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         try {
            mc.gui.hud.setTimes(3, 60, 10);
            mc.gui.hud.setSubtitle(Component.literal("§a§l" + answer));
            mc.gui.hud.setTitle(Component.literal(Theme.tr("§6§lSPHINX-ANTWORT", "§6§lSPHINX ANSWER")));
         } catch (Exception var2) {
         }

         mc.player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 1.0F, 2.0F);
         DianaClient.msg(Theme.tr("§7Sphinx: richtige Antwort ist §a§l", "§7Sphinx: the right answer is §a§l") + answer);
      }
   }

   public static boolean isAnswer(String text) {
      if (!active()) {
         return false;
      } else {
         String n = norm(text);
         String a = norm(answer);
         if (n.isEmpty()) {
            return false;
         } else {
            return n.length() > a.length() + 12 ? false : (" " + n + " ").contains(" " + a + " ");
         }
      }
   }

   private static int field(AbstractContainerScreen<?> s, String name, int fallback) {
      try {
         Field f = name.equals("leftPos") ? leftF : topF;
         if (f == null) {
            f = AbstractContainerScreen.class.getDeclaredField(name);
            f.setAccessible(true);
            if (name.equals("leftPos")) {
               leftF = f;
            } else {
               topF = f;
            }
         }

         return f.getInt(s);
      } catch (Exception e) {
         return fallback;
      }
   }

   public static void drawMenu(AbstractContainerScreen<?> s, GuiGraphicsExtractor g) {
      if (active()) {
         int left = field(s, "leftPos", (s.width - 176) / 2);
         int top = field(s, "topPos", (s.height - 166) / 2);
         float pulse = (float)(0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 160.0));
         int a = 128 + (int)(127.0F * pulse);
         int c = -11141291;
         g.nextStratum();

         for (Slot sl : s.getMenu().slots) {
            if (!sl.getItem().isEmpty() && isAnswer(sl.getItem().getHoverName().getString())) {
               int x = left + sl.x;
               int y = top + sl.y;
               g.fill(x - 2, y - 2, x + 18, y + 18, Theme.alpha(c, a / 3));
               g.fill(x - 2, y - 2, x + 18, y - 1, Theme.alpha(c, a));
               g.fill(x - 2, y + 17, x + 18, y + 18, Theme.alpha(c, a));
               g.fill(x - 2, y - 2, x - 1, y + 18, Theme.alpha(c, a));
               g.fill(x + 17, y - 2, x + 18, y + 18, Theme.alpha(c, a));
            }
         }
      }
   }

   public static Component modify(Component msg) {
      if (!active() || System.currentTimeMillis() - askedAt > 30000L) {
         return msg;
      } else if (!Theme.strip(msg.getString()).toLowerCase(Locale.ROOT).contains(answer.toLowerCase(Locale.ROOT))) {
         return msg;
      } else {
         return norm(msg.getString()).length() > 120 && !containsOption(msg) ? msg : recolor(msg);
      }
   }

   private static boolean containsOption(Component c) {
      if (isAnswer(c.getContents() instanceof PlainTextContents p ? p.text() : "")) {
         return true;
      }

      for (Component s : c.getSiblings()) {
         if (containsOption(s)) {
            return true;
         }
      }

      return false;
   }

   private static MutableComponent recolor(Component c) {
      MutableComponent out = c.plainCopy().setStyle(c.getStyle());
      String own = c.getContents() instanceof PlainTextContents p ? p.text() : "";
      if (!own.isBlank() && isAnswer(own)) {
         out.setStyle(c.getStyle().withColor(ChatFormatting.GREEN).withBold(true).withUnderlined(true));
      }

      for (Component s : c.getSiblings()) {
         out.append(recolor(s));
      }

      if (c.getSiblings().isEmpty() && own.isBlank() && isAnswer(c.getString())) {
         out.setStyle(c.getStyle().withColor(ChatFormatting.GREEN).withBold(true));
      }

      return out;
   }
}
