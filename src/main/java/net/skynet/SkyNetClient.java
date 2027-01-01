package net.skynet;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.component.CustomData;
import net.skynet.gui.ChestPortfolio;
import net.skynet.gui.CraftPanel;
import net.skynet.gui.SkyBlockJoin;
import net.skynet.gui.SkyNetScreen;
import net.skynet.gui.TitleSkin;

public class SkyNetClient implements ClientModInitializer {
   public static final String MOD_ID = "skynet";
   private static KeyMapping openKey;
   private static volatile int pendingTab = -1;
   private static int ticks = 0;
   private static final Set<String> fired = new HashSet<>();
   private static final Set<String> ALLOWED = Set.of("bz", "ahs", "viewrecipe", "ec", "bp", "accessories", "wardrobe", "equipment", "potionbag", "quiver", "hb", "attributemenu");
   private static long lastCommand = 0L;
   private static KeyMapping settingsKey;
   private static volatile boolean pendingSettings = false;
   private static volatile boolean pendingOverlay = false;
   private static KeyMapping overlayKey;

   public void onInitializeClient() {
      Store.load();
      Data.refresh();
      Category cat = Category.register(Identifier.fromNamespaceAndPath("skynet", "main"));
      openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet.open", InputConstants.KEY_O, cat));
      settingsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet.settings", InputConstants.KEY_RSHIFT, cat));
      // Overlay-Editor (alle Overlays verschieben), ohne Vorbelegung
      overlayKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet.overlay", InputConstants.UNKNOWN.getValue(), cat));
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> {
         for (String root : new String[]{"sns", "skynetsettings"}) {
            d.register(ClientCommands.literal(root).executes(c -> {
               pendingSettings = true;
               return 1;
            }));
         }
      });
      ClientCommandRegistrationCallback.EVENT
         .register(
            (ClientCommandRegistrationCallback)(d, access) -> d.register(
               (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal("skynet").executes(c -> {
                     open(Store.S.lastTab);
                     return 1;
                  })).then(ClientCommands.literal("portfolio").then(((LiteralArgumentBuilder)ClientCommands.literal("add").executes(c -> {
                     ChestPortfolio.command("");
                     return 1;
                  })).then(ClientCommands.argument("skin", StringArgumentType.greedyString()).executes(c -> {
                     ChestPortfolio.command(StringArgumentType.getString(c, "skin"));
                     return 1;
                  })))))
                  .then(viewNode("view"))
                  .then(viewNode("View"))
                  .then(viewNode("profil"))
                  .then(viewNode("profile").executes(c -> {
                     open(SkyNetScreen.TAB_KEYS.indexOf("profil"));
                     return 1;
                  }))
            )
         );
      // Bereiche als eigene Literals (ein Argument daneben gab Brigadier-Mehrdeutigkeits-Warnungen bei view/portfolio)
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> {
         for (int i = 0; i < SkyNetScreen.TAB_KEYS.size(); i++) {
            String k = SkyNetScreen.TAB_KEYS.get(i);
            if (k.equals("view") || k.equals("portfolio")) {
               continue;
            }
            int idx = i;
            d.register(ClientCommands.literal("skynet").then(ClientCommands.literal(k).executes(c -> {
               open(idx);
               return 1;
            })));
         }
      });
      // universelle Suche: /skynet search [text], /skynet help
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> {
         for (String k : new String[]{"search", "help", "find"}) {
            d.register(ClientCommands.literal("skynet").then(ClientCommands.literal(k).executes(c -> {
               net.skynet.gui.UniSearch.request("");
               return 1;
            }).then(ClientCommands.argument("text", StringArgumentType.greedyString()).executes(c -> {
               net.skynet.gui.UniSearch.request(StringArgumentType.getString(c, "text"));
               return 1;
            }))));
         }
      });
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> {
         for (String k : new String[]{"overlay", "Overlay"}) {
            d.register(ClientCommands.literal("skynet").then(ClientCommands.literal(k).executes(c -> {
               pendingOverlay = true;
               return 1;
            })));
         }
      });
      ItemTooltipCallback.EVENT.register(SkyNetClient::tooltip);
      ChestPortfolio.register();
      Alerts.register();
      FindNav.register();
      TitleSkin.register();
      net.skynet.gui.ViewButton.register();
      SkyBlockJoin.register();
      ModUpdater.register();
      SelfTest.register();
      net.skynet.common.Clip.register();
      CraftPanel.register();
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)mc -> Safe.run("save", net.skynet.common.JsonFile::tick));
      net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> net.skynet.common.JsonFile.close());
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)mc -> Safe.run("core tick", () -> {
         while (openKey.consumeClick()) {
            if (mc.gui.screen() == null) {
               open(Store.S.lastTab);
            }
         }

         while (settingsKey.consumeClick()) {
            if (mc.gui.screen() == null) {
               pendingSettings = true;
            }
         }

         while (overlayKey.consumeClick()) {
            if (mc.gui.screen() == null) {
               pendingOverlay = true;
            }
         }

         net.skynet.gui.UniSearch.tick(mc);
         if (pendingOverlay) {
            pendingOverlay = false;
            mc.gui.setScreen(new net.skynet.common.OverlayScreen(null));
         }

         if (pendingSettings) {
            pendingSettings = false;
            mc.gui.setScreen(new net.skynet.gui.SkyNetSettings(null, null));
         }

         int t = pendingTab;
         if (t >= 0) {
            pendingTab = -1;
            mc.gui.setScreen(SkyNetScreen.TAB_KEYS.indexOf("stats") == t ? new net.skynet.common.StatsScreen() : new SkyNetScreen(t));
         }

         if (++ticks % 6000 == 0) {
            Data.refresh();
         }

         if (ticks % 20 == 0) {
            checkAlarms(mc);
         }

         Perf.tick(mc);
      }));
   }

   private static LiteralArgumentBuilder<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource> viewNode(String lit) {
      return ClientCommands.literal(lit).then(ClientCommands.argument("name", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(onlineNames(), b)).executes(c -> {
         viewPlayer(StringArgumentType.getString(c, "name"));
         return 1;
      }));
   }

   public static java.util.List<String> onlineNames() {
      java.util.List<String> out = new java.util.ArrayList<>();
      try {
         var con = Minecraft.getInstance().getConnection();
         if (con != null) {
            for (var pi : con.getOnlinePlayers()) {
               out.add(pi.getProfile().name());
            }
         }
      } catch (Throwable t) {
      }
      return out;
   }

   /** SkyNet View: Profil (inkl. 3D-Skin) eines Spielers oeffnen. */
   public static void viewPlayer(String name) {
      Profiles.view(name);
      open(SkyNetScreen.TAB_KEYS.indexOf("profil"));
   }

   public static void open(int tab) {
      pendingTab = Math.max(0, tab);
   }

   public static void run(String command) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.player.connection != null && command != null) {
         String cmd = Fmt.stripColor(command).trim().replaceAll("[\\r\\n]", ""); // § in einem Befehl wirft einen vom Server
         String root = cmd.split(" ", 2)[0].toLowerCase(Locale.ROOT);
         if (ALLOWED.contains(root) && cmd.length() <= 100) {
            long now = System.currentTimeMillis();
            if (now - lastCommand < 1500L) {
               msg(Fmt.tr("§7Kurz warten – ein Befehl pro Klick.", "§7Wait a moment – one command per click."));
            } else {
               lastCommand = now;
               if (!Store.S.directCommands) {
                  mc.gui.setScreen(new ChatScreen("/" + cmd, false));
               } else {
                  mc.gui.setScreen(null);
                  mc.player.connection.sendCommand(cmd);
               }
            }
         }
      }
   }

   public static void msg(String text) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         mc.player.sendSystemMessage(Component.literal("§6[SkyNet] §r" + text));
      }
   }

   private static void checkAlarms(Minecraft mc) {
      Alerts.check(mc);
   }

   public static String skyblockId(ItemStack stack) {
      CustomData cd = (CustomData)stack.get(DataComponents.CUSTOM_DATA);
      return cd == null ? null : idFromTag(cd.copyTag());
   }

   public static String idFromTag(CompoundTag tag) {
      String id = tag.getStringOr("id", "");
      if (id.isEmpty()) {
         return null;
      }

      if (id.equals("PET")) {
         try {
            JsonObject pi = JsonParser.parseString(tag.getStringOr("petInfo", "{}")).getAsJsonObject();
            String type = pi.get("type").getAsString();
            String tier = pi.get("tier").getAsString();
            int idx = List.of(Data.PET_TIERS).indexOf(tier);
            if (idx >= 0) {
               return type + ";" + idx;
            }
         } catch (Exception var6) {
         }

         return null;
      } else {
         if (id.equals("RUNE") || id.equals("UNIQUE_RUNE")) {
            CompoundTag runes = tag.getCompoundOrEmpty("runes");
            return runes.size() >= 1 ? "RUNE_" + ((String)runes.keySet().iterator().next()).toUpperCase(Locale.ROOT) : id;
         }

         if (id.equals("ENCHANTED_BOOK")) {
            CompoundTag ench = tag.getCompoundOrEmpty("enchantments");
            if (ench.size() == 1) {
               String k = (String)ench.keySet().iterator().next();
               return "ENCHANTMENT_" + k.toUpperCase(Locale.ROOT) + "_" + ench.getIntOr(k, 1);
            } else {
               return null;
            }
         } else {
            return id;
         }
      }
   }

   /** Preis-ID; Shards und Bazaar-Bücher werden über den Namen aufgelöst. */
   private static String priceId(ItemStack stack, List<Component> lines) {
      String id = skyblockId(stack);
      List<String> texts = lines.stream().limit(2).map(Component::getString).toList();
      return net.skynet.bazaar.ItemId.resolve(id, stack.is(net.minecraft.world.item.Items.ENCHANTED_BOOK), texts);
   }

   private static void multiBook(ItemStack stack, List<Component> lines) {
      CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
      if (cd == null) {
         return;
      }
      CompoundTag en = cd.copyTag().getCompoundOrEmpty("enchantments");
      java.util.Map<String, Integer> m = new java.util.HashMap<>();
      for (String k : en.keySet()) {
         m.put(k, en.getIntOr(k, 1));
      }
      if (m.size() < 2) {
         return;
      }
      double[] v = net.skynet.bazaar.ItemId.books(m);
      if (v[2] > 0.0) {
         lines.add(Component.literal("§6SkyNet §7Books: §f" + Fmt.coins(v[0]) + Fmt.tr(" Kauf", " buy") + " §8· §f" + Fmt.coins(v[1]) + Fmt.tr(" Verkauf", " sell")
            + " §8(" + (int)v[2] + "/" + m.size() + Fmt.tr(" Verzauberungen)", " enchants)")));
      }
   }

   private static void tooltip(ItemStack stack, TooltipContext ctx, TooltipFlag flag, List<Component> lines) {
      if (Store.S.tooltips) {
         String id = priceId(stack, lines);
         if (id == null && stack.is(net.minecraft.world.item.Items.ENCHANTED_BOOK)) {
            multiBook(stack, lines);
         }
         if (id != null) {
            int n = Math.max(1, stack.getCount());
            boolean shift = Minecraft.getInstance().hasShiftDown();
            int mul = shift ? n : 1;
            String suffix = n > 1 ? (shift ? " §8(×" + n + ")" : " §8(" + Fmt.tr("Shift: ×", "Shift: ×") + n + ")") : "";
            Data.Bz bz = Data.bazaar.get(id);
            Double lb = Data.lbin.get(id);
            double npc = Data.npc(id);
            boolean any = false;
            if (bz != null && bz.buy() > 0.0) {
               lines.add(
                  Component.literal(
                     "§6SkyNet §7Bazaar: §f"
                        + Fmt.coins(bz.buy() * mul)
                        + Fmt.tr(" Kauf", " buy")
                        + " §8· §f"
                        + Fmt.coins(bz.sell() * mul)
                        + Fmt.tr(" Verkauf", " sell")
                        + suffix
                  )
               );
               any = true;
            } else if (bz != null) {
               // im Bazaar gelistet, aber gerade verkauft es niemand (viele Bücher)
               lines.add(
                  Component.literal(
                     "§6SkyNet §7Bazaar: §8" + Fmt.tr("kein Angebot", "no offers")
                        + (bz.sell() > 0.0 ? " · §f" + Fmt.coins(bz.sell() * mul) + Fmt.tr(" Verkauf", " sell") + suffix : "")
                  )
               );
               any = true;
            }

            PriceStats.Stats ps = PriceStats.get(id);
            if (lb != null && lb > 0.0) {
               lines.add(Component.literal("§6SkyNet §7Lowest BIN: §e" + Fmt.coins(lb * mul) + suffix));
               any = true;
               if (ps == null) {
                  if (PriceStats.supported(id)) {
                     lines.add(Component.literal("§6SkyNet §8" + Fmt.tr("lädt AH-Statistik…", "loading AH stats…")));
                  }
               } else {
                  StringBuilder avg = new StringBuilder();
                  if (ps.avg1d > 0.0) {
                     avg.append("§7Avg 1d: §f").append(Fmt.coins(ps.avg1d * mul));
                  }

                  if (ps.avg7d > 0.0) {
                     avg.append(avg.length() > 0 ? " §8· " : "").append("§7Avg 7d: §f").append(Fmt.coins(ps.avg7d * mul));
                  }

                  if (avg.length() > 0) {
                     lines.add(Component.literal("§6SkyNet " + avg + suffix));
                  }

                  StringBuilder ls = new StringBuilder();
                  if (ps.last > 0.0) {
                     ls.append("§7Last sold: §f").append(Fmt.coins(ps.last * mul));
                  }

                  if (ps.median1d > 0.0) {
                     ls.append(ls.length() > 0 ? " §8· " : "").append("§7Median 1d: §f").append(Fmt.coins(ps.median1d * mul));
                  }

                  if (ps.vol1d > 0.0) {
                     ls.append(" §8(").append((long)ps.vol1d).append(Fmt.tr(" verkauft/Tag)", " sold/day)"));
                  }

                  if (ls.length() > 0) {
                     lines.add(Component.literal("§6SkyNet " + ls));
                  }
               }
            }

            if (npc > 0.0) {
               lines.add(Component.literal("§6SkyNet §7NPC: §f" + Fmt.coins(npc * mul) + suffix));
               any = true;
            }

            double est = EstimatedValue.of(stack);
            if (est <= 0.0) {
               CompoundTag ea = ((CustomData)stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)).copyTag();
               String sid = ea.getStringOr("id", "");
               if (!sid.isEmpty()) {
                  double w = ItemWorth.of(sid, ea);
                  if (w > 0.0) {
                     est = w;
                  }
               }
            }

            double base = lb != null && lb > 0.0 ? lb : (bz != null ? bz.buy() : 0.0);
            if (est > 0.0 && (base <= 0.0 || Math.abs(est - base) / base > 0.01)) {
               lines.add(Component.literal("§6SkyNet §7Estimated: §d" + Fmt.coins(est * mul) + suffix));
               any = true;
            }

            if (ps != null && ps.recipe != null && !ps.recipe.isEmpty()) {
               PriceStats.Cost c = PriceStats.craftCost(ps.recipe);
               if (c != null) {
                  double val = PriceStats.marketValue(id);
                  String profit = "";
                  if (val > 0.0) {
                     double p = val - c.total();
                     profit = " §8· §7Profit: " + (p >= 0.0 ? "§a+" : "§c") + Fmt.coins(p);
                  }

                  lines.add(
                     Component.literal(
                        "§6SkyNet §7Craft: §f" + Fmt.coins(c.total()) + (c.complete() ? "" : " §8(" + Fmt.tr("unvollständig", "incomplete") + ")") + profit
                     )
                  );
                  any = true;
               }
            }

            if (!any && Data.loading()) {
               lines.add(Component.literal("§6SkyNet §8" + Fmt.tr("lädt Preise…", "loading prices…")));
            }
         }
      }
   }
}
