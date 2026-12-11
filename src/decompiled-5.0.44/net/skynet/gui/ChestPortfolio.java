package net.skynet.gui;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.PfPrices;
import net.skynet.Skins;
import net.skynet.SkyNetClient;
import net.skynet.Store;
import net.skynet.Store.Pos;

public final class ChestPortfolio {
   private static volatile boolean armed = false;

   private ChestPortfolio() {
   }

   public static void register() {
      ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
         if (armed && screen instanceof ContainerScreen cs) {
            int[] waited = new int[]{0};
            ScreenEvents.afterTick(cs).register(sc -> {
               if (armed && waited[0]++ <= 40) {
                  List<ChestPortfolio.Found> list = skins(cs);
                  if (!list.isEmpty() || waited[0] >= 20) {
                     armed = false;
                     addAll(list);
                  }
               }
            });
         }
      });
   }

   static List<ChestPortfolio.Found> skins(ContainerScreen cs) {
      List<ChestPortfolio.Found> out = new ArrayList<>();
      Container c = cs.getMenu().getContainer();

      for (int i = 0; i < c.getContainerSize(); i++) {
         ItemStack st = c.getItem(i);
         if (!st.isEmpty()) {
            String id = SkyNetClient.skyblockId(st);
            if (Skins.isSkin(st, id)) {
               CustomData cd = st.get(DataComponents.CUSTOM_DATA);
               out.add(new ChestPortfolio.Found(id, cd == null ? "" : cd.copyTag().getStringOr("uuid", "")));
            }
         }
      }

      return out;
   }

   private static void addAll(List<ChestPortfolio.Found> list) {
      int added = 0;
      int dup = 0;

      for (ChestPortfolio.Found f : list) {
         if (Store.addUnique(f.id(), f.uuid())) {
            added++;
         } else {
            dup++;
         }
      }

      done();
      SkyNetClient.msg(
         "§a"
            + added
            + Fmt.tr(" Skin(s) aus der Kiste zum Portfolio hinzugefügt", " skin(s) from the chest added to your portfolio")
            + (dup > 0 ? " §7(" + dup + Fmt.tr(" schon drin", " already in it") + ")" : "")
      );
   }

   private static void done() {
      Store.save();
      PfPrices.refresh(false);
   }

   private static void addQty(String id, int n) {
      for (Pos p : Store.S.portfolio) {
         if (p.id.equals(id)) {
            p.qty += n;
            done();
            return;
         }
      }

      Store.S.portfolio.add(new Pos(id, n));
      done();
   }

   public static void command(String args) {
      args = args == null ? "" : args.trim();
      if (args.isEmpty()) {
         armed = true;
         SkyNetClient.msg(
            Fmt.tr("§eÖffne jetzt eine Kiste – alle Skins darin kommen ins Portfolio.", "§eOpen a chest now – all skins in it go into your portfolio.")
         );
      } else {
         int n = 1;
         String name = args;
         int sp = args.lastIndexOf(32);
         String last = sp < 0 ? args : args.substring(sp + 1);
         if (last.matches("\\d{1,5}")) {
            n = Math.max(1, Integer.parseInt(last));
            name = sp < 0 ? "" : args.substring(0, sp).trim();
         }

         if (name.isEmpty()) {
            Minecraft mc = Minecraft.getInstance();
            ItemStack st = mc.player == null ? ItemStack.EMPTY : mc.player.getMainHandItem();
            String id = SkyNetClient.skyblockId(st);
            if (id != null && Skins.isSkin(st, id)) {
               addQty(id, n);
               SkyNetClient.msg("§a" + n + "× " + Data.name(id) + Fmt.tr(" zum Portfolio hinzugefügt", " added to your portfolio"));
            } else {
               SkyNetClient.msg(
                  Fmt.tr(
                     "§cHalte einen Skin in der Hand oder gib den Namen an: /skynet portfolio add <Skin> [Anzahl]",
                     "§cHold a skin or give its name: /skynet portfolio add <skin> [amount]"
                  )
               );
            }
         } else {
            String id = Data.findId(name);
            if (id == null) {
               SkyNetClient.msg(Fmt.tr("§cSkin nicht gefunden: §f", "§cSkin not found: §f") + name);
            } else {
               addQty(id, n);
               SkyNetClient.msg("§a" + n + "× " + Data.name(id) + Fmt.tr(" zum Portfolio hinzugefügt", " added to your portfolio"));
            }
         }
      }
   }

   record Found(String id, String uuid) {
   }
}
