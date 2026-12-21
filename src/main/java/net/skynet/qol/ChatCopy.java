package net.skynet.qol;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.skynet.common.Fx;
import net.skynet.mixin.ChatAccess;

/** Rechtsklick im offenen Chat: ganze Nachricht (mit Shift nur die Zeile) in die Zwischenablage. */
public final class ChatCopy {
   private ChatCopy() {
   }

   /** Zeile unter der Maus von unten gezählt, -1 = daneben. */
   static int line(double my, int screenH, double scale, int lineHeight, int shown) {
      double y = (screenH - 40 - my) / scale;
      int i = (int)Math.floor(y / lineHeight);
      return y < 0.0 || i >= shown ? -1 : i;
   }

   public static boolean click(double mx, double my) {
      Minecraft mc = Minecraft.getInstance();
      if (!QolConfig.D.copyChat || !((Object)mc.gui.hud.getChat() instanceof ChatAccess a)) {
         return false;
      }
      List<GuiMessage.Line> lines = a.skynet$lines();
      int shown = Math.min(lines.size() - a.skynet$scroll(), mc.gui.hud.getChat().getLinesPerPage());
      int i = line(my, mc.getWindow().getGuiScaledHeight(), a.skynet$scale(), a.skynet$lineHeight(), shown);
      if (i < 0 || mx < 0.0 || mx > (a.skynet$width() + 12) * a.skynet$scale()) {
         return false;
      }
      GuiMessage.Line l = lines.get(i + a.skynet$scroll());
      String s;
      if (mc.hasShiftDown()) {
         StringBuilder b = new StringBuilder();
         l.content().accept((k, style, cp) -> {
            b.appendCodePoint(cp);
            return true;
         });
         s = b.toString();
      } else {
         s = l.parent().content().getString();
      }
      s = Gui.strip(s);
      if (s.isEmpty()) {
         return false;
      }
      mc.keyboardHandler.setClipboard(s);
      Fx.sound("ui.button.click", 1.4F, 0.4F);
      Fx.title("", "§aCopied to clipboard", 15);
      return true;
   }
}
