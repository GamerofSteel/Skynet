package net.skynet.common;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ResolvableProfile;

public final class ItemTex {
   private final Function<String, DropLike> info;
   private final Supplier<Map<String, Look>> looks;
   private final Runnable save;
   private final LocalIcons local;
   private final Supplier<List<String>> prefetchIds;
   private final Map<String, ItemStack> cache = new ConcurrentHashMap<>();
   private static final ItemStack NONE = ItemStack.EMPTY;

   public ItemTex(Function<String, DropLike> info, Supplier<Map<String, Look>> looks, Runnable save, LocalIcons local, Supplier<List<String>> prefetchIds) {
      this.info = info;
      this.looks = looks;
      this.save = save;
      this.local = local;
      this.prefetchIds = prefetchIds;
      ItemData.onLoad(this::clearCache);
   }

   public void clearCache() {
      this.cache.clear();
   }

   private DropLike di(String name) {
      return name == null ? null : this.info.apply(name);
   }

   private static String norm(String name) {
      return name == null ? "" : ItemData.clean(name).toLowerCase(Locale.ROOT);
   }

   public ItemStack stack(String id, String name) {
      // Original-Textur aus Hypixels Paket zuerst (fest im Jar)
      ItemStack pk = SbItems.pack(name, id);
      if (pk != null) {
         return pk;
      }
      String key = (id == null ? "" : id) + "|" + (name == null ? "" : name.toLowerCase(Locale.ROOT));
      ItemStack c = this.cache.get(key);
      if (c != null) {
         return c == NONE ? null : c;
      }

      ItemStack st = this.build(id, name);
      if (st != null || ItemData.loaded() && Chrome.itemsReady()) {
         this.cache.put(key, st == null ? NONE : st);
      }

      return st;
   }

   private ItemStack build(String id, String name) {
      try {
         String n = norm(name);
         Look lk = n.isEmpty() ? null : this.looks.get().get(n);
         if (lk != null) {
            ItemStack st = make(itemById(lk.item), lk.skin, lk.model, lk.glint, lk.color);
            if (st != null) {
               return st;
            }
         }

         ItemData.Raw r = ItemData.raw(id);
         if (r == null && !n.isEmpty()) {
            r = ItemData.raw(ItemData.idOf(name, this.looks.get()));
         }

         if (r != null) {
            ItemStack st = make(legacy(r.material(), r.durability()), r.skin(), r.model(), r.glowing(), r.color());
            if (st != null) {
               return st;
            }
         }

         DropLike di = this.di(name);
         if (di != null && di.fallback() != null) {
            Item it = itemById(di.fallback());
            ItemData.Raw rune = "RUNE".equals(di.fixedId()) ? ItemData.raw("RUNE") : null;
            return make(it, rune != null ? rune.skin() : "", "", di.fixedId() != null && di.fixedId().equals("ENCHANTED_BOOK"), -1);
         }
      } catch (Exception var9) {
      }

      return null;
   }

   private static Item itemById(String s) {
      if (s != null && !s.isEmpty()) {
         Identifier id = Identifier.tryParse(s.contains(":") ? s : "minecraft:" + s);
         return id != null && BuiltInRegistries.ITEM.containsKey(id) ? (Item)BuiltInRegistries.ITEM.getValue(id) : null;
      } else {
         return null;
      }
   }

   private static ItemStack make(Item item, String skin, String model, boolean glint, int color) {
      if (item != null && item != Items.AIR) {
         ItemStack st = Chrome.stack(item);
         if (st.isEmpty()) {
            return null;
         }
         if (skin != null && !skin.isEmpty()) {
            if (item != Items.PLAYER_HEAD) {
               st = Chrome.stack(Items.PLAYER_HEAD);
               if (st.isEmpty()) {
                  return null;
               }
            }

            Multimap<String, Property> mm = LinkedHashMultimap.create();
            mm.put("textures", new Property("textures", skin));
            UUID uuid = UUID.nameUUIDFromBytes(skin.getBytes(StandardCharsets.UTF_8));
            st.set(DataComponents.PROFILE, ResolvableProfile.createResolved(new GameProfile(uuid, "skynet", new PropertyMap(mm))));
         }

         if (model != null && !model.isEmpty() && modelAvailable(model)) {
            st.set(DataComponents.ITEM_MODEL, Identifier.parse(model));
         }

         if (glint) {
            st.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
         }

         if (color >= 0) {
            st.set(DataComponents.DYED_COLOR, new DyedItemColor(color));
         }

         return st;
      } else {
         return null;
      }
   }

   /**
    * true, wenn das Item ein eigenes Hypixel-Modell hat, das ohne Ressourcenpaket fehlt:
    * dann zeigt das Vanilla-Grunditem nicht das echte Aussehen → Web-/Wiki-Bild bevorzugen.
    */
   public boolean modelMissing(String id, String name) {
      try {
         String n = norm(name);
         Look lk = n.isEmpty() ? null : this.looks.get().get(n);
         String model = null;
         if (lk != null) {
            model = lk.model;
         } else {
            ItemData.Raw r = ItemData.raw(id);
            if (r == null && !n.isEmpty()) {
               r = ItemData.raw(ItemData.idOf(name, this.looks.get()));
            }
            model = r == null ? null : r.model();
         }
         return model != null && !model.isEmpty() && !modelAvailable(model);
      } catch (Exception e) {
         return false;
      }
   }

   private static final Map<String, Boolean> MODELS = new ConcurrentHashMap<>();
   private static int modelsFor = -1;

   private static boolean modelAvailable(String model) {
      int gen = SbItems.generation();
      if (gen != modelsFor) {
         modelsFor = gen;
         MODELS.clear();
      }
      return MODELS.computeIfAbsent(model, ItemTex::findModel);
   }

   private static boolean findModel(String model) {
      try {
         Identifier m = Identifier.parse(model);
         return m.getNamespace().equals("minecraft")
            ? true
            : Minecraft.getInstance()
               .getResourceManager()
               .getResource(Identifier.fromNamespaceAndPath(m.getNamespace(), "items/" + m.getPath() + ".json"))
               .isPresent();
      } catch (Exception e) {
         return false;
      }
   }

   public void capture(String nameLower, ItemStack st) {
      Look lk = new Look();
      lk.item = BuiltInRegistries.ITEM.getKey(st.getItem()).toString();
      ResolvableProfile p = (ResolvableProfile)st.get(DataComponents.PROFILE);
      if (p != null) {
         Iterator model = p.partialProfile().properties().get("textures").iterator();
         if (model.hasNext()) {
            Property pr = (Property)model.next();
            lk.skin = pr.value();
         }
      }

      Identifier model = (Identifier)st.get(DataComponents.ITEM_MODEL);
      if (model != null && !model.equals(BuiltInRegistries.ITEM.getKey(st.getItem()))) {
         lk.model = model.toString();
      }

      Boolean gl = (Boolean)st.get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
      lk.glint = gl != null ? gl : st.hasFoil();
      DyedItemColor dc = (DyedItemColor)st.get(DataComponents.DYED_COLOR);
      if (dc != null) {
         lk.color = dc.rgb();
      }

      CustomData cd = (CustomData)st.get(DataComponents.CUSTOM_DATA);
      if (cd != null && !cd.isEmpty()) {
         CompoundTag t = cd.copyTag();
         lk.sbId = t.getStringOr("id", "");
      }

      this.looks.get().put(nameLower, lk);
      this.save.run();
      this.clearCache();
   }

   static Item legacy(String mat, int dur) {
      if (mat != null && !mat.isEmpty()) {
         String[] colors = new String[]{
            "white",
            "orange",
            "magenta",
            "light_blue",
            "yellow",
            "lime",
            "pink",
            "gray",
            "light_gray",
            "cyan",
            "purple",
            "blue",
            "brown",
            "green",
            "red",
            "black"
         };
         String col = colors[Math.max(0, Math.min(15, dur))];
         String m = mat.toUpperCase(Locale.ROOT);

         String id = switch (m) {
            case "SKULL_ITEM" -> {
               switch (dur) {
                  case 0:
                     yield "skeleton_skull";
                  case 1:
                     yield "wither_skeleton_skull";
                  case 2:
                     yield "zombie_head";
                  case 3:
                  default:
                     yield "player_head";
                  case 4:
                     yield "creeper_head";
                  case 5:
                     yield "dragon_head";
               }
            }
            case "INK_SACK" -> new String[]{
               "ink_sac",
               "red_dye",
               "green_dye",
               "cocoa_beans",
               "lapis_lazuli",
               "purple_dye",
               "cyan_dye",
               "light_gray_dye",
               "gray_dye",
               "pink_dye",
               "lime_dye",
               "yellow_dye",
               "light_blue_dye",
               "magenta_dye",
               "orange_dye",
               "bone_meal"
            }[Math.max(0, Math.min(15, dur))];
            case "RAW_FISH" -> new String[]{"cod", "salmon", "tropical_fish", "pufferfish"}[Math.max(0, Math.min(3, dur))];
            case "COOKED_FISH" -> dur == 1 ? "cooked_salmon" : "cooked_cod";
            case "WOOL" -> col + "_wool";
            case "CARPET" -> col + "_carpet";
            case "STAINED_CLAY" -> col + "_terracotta";
            case "STAINED_GLASS" -> col + "_stained_glass";
            case "STAINED_GLASS_PANE" -> col + "_stained_glass_pane";
            case "LOG" -> new String[]{"oak_log", "spruce_log", "birch_log", "jungle_log"}[Math.max(0, Math.min(3, dur))];
            case "LOG_2" -> dur == 1 ? "dark_oak_log" : "acacia_log";
            case "WOOD" -> new String[]{"oak_planks", "spruce_planks", "birch_planks", "jungle_planks", "acacia_planks", "dark_oak_planks"}[Math.max(
               0, Math.min(5, dur)
            )];
            case "LEAVES" -> "oak_leaves";
            case "SAPLING" -> "oak_sapling";
            case "RED_ROSE" -> new String[]{
               "poppy", "blue_orchid", "allium", "azure_bluet", "red_tulip", "orange_tulip", "white_tulip", "pink_tulip", "oxeye_daisy"
            }[Math.max(0, Math.min(8, dur))];
            case "YELLOW_FLOWER" -> "dandelion";
            case "DOUBLE_PLANT" -> new String[]{"sunflower", "lilac", "tall_grass", "large_fern", "rose_bush", "peony"}[Math.max(0, Math.min(5, dur))];
            case "LONG_GRASS" -> dur == 2 ? "fern" : "short_grass";
            case "SULPHUR" -> "gunpowder";
            case "WOOD_SWORD" -> "wooden_sword";
            case "WOOD_AXE" -> "wooden_axe";
            case "WOOD_PICKAXE" -> "wooden_pickaxe";
            case "WOOD_SPADE" -> "wooden_shovel";
            case "WOOD_HOE" -> "wooden_hoe";
            case "GOLD_SWORD" -> "golden_sword";
            case "GOLD_AXE" -> "golden_axe";
            case "GOLD_PICKAXE" -> "golden_pickaxe";
            case "GOLD_SPADE" -> "golden_shovel";
            case "GOLD_HOE" -> "golden_hoe";
            case "GOLD_HELMET" -> "golden_helmet";
            case "GOLD_CHESTPLATE" -> "golden_chestplate";
            case "GOLD_LEGGINGS" -> "golden_leggings";
            case "GOLD_BOOTS" -> "golden_boots";
            case "IRON_SPADE" -> "iron_shovel";
            case "STONE_SPADE" -> "stone_shovel";
            case "DIAMOND_SPADE" -> "diamond_shovel";
            case "EMPTY_MAP" -> "map";
            case "CARROT_STICK" -> "carrot_on_a_stick";
            case "MONSTER_EGG" -> "pig_spawn_egg";
            case "NETHER_STALK" -> "nether_wart";
            case "EYE_OF_ENDER" -> "ender_eye";
            case "WATCH" -> "clock";
            case "SNOW_BALL" -> "snowball";
            case "FIREWORK" -> "firework_rocket";
            case "FIREWORK_CHARGE" -> "firework_star";
            case "FIREBALL" -> "fire_charge";
            case "EXP_BOTTLE" -> "experience_bottle";
            case "BOOK_AND_QUILL" -> "writable_book";
            case "ENDER_PORTAL_FRAME" -> "end_portal_frame";
            case "SPECKLED_MELON" -> "glistering_melon_slice";
            case "MELON" -> "melon_slice";
            case "ENCHANTMENT_TABLE" -> "enchanting_table";
            case "IRON_BARDING" -> "iron_horse_armor";
            case "GOLD_BARDING" -> "golden_horse_armor";
            case "DIAMOND_BARDING" -> "diamond_horse_armor";
            case "BREWING_STAND_ITEM" -> "brewing_stand";
            case "CAULDRON_ITEM" -> "cauldron";
            case "FLOWER_POT_ITEM" -> "flower_pot";
            case "LEASH" -> "lead";
            case "IRON_FENCE" -> "iron_bars";
            case "THIN_GLASS" -> "glass_pane";
            case "NETHER_BRICK_ITEM" -> "nether_brick";
            case "CLAY_BRICK" -> "brick";
            case "RAW_BEEF" -> "beef";
            case "PORK" -> "porkchop";
            case "GRILLED_PORK" -> "cooked_porkchop";
            case "RAW_CHICKEN" -> "chicken";
            case "MUSHROOM_SOUP" -> "mushroom_stew";
            case "SEEDS" -> "wheat_seeds";
            case "WEB" -> "cobweb";
            case "TRAP_DOOR" -> "oak_trapdoor";
            case "WOOD_DOOR", "WOODEN_DOOR" -> "oak_door";
            case "FENCE" -> "oak_fence";
            case "FENCE_GATE" -> "oak_fence_gate";
            case "SIGN" -> "oak_sign";
            case "BOAT" -> "oak_boat";
            case "BED" -> "red_bed";
            case "WORKBENCH" -> "crafting_table";
            case "SMOOTH_BRICK" -> "stone_bricks";
            case "MYCEL" -> "mycelium";
            case "PISTON_BASE" -> "piston";
            case "PISTON_STICKY_BASE" -> "sticky_piston";
            case "HUGE_MUSHROOM_1" -> "brown_mushroom_block";
            case "HUGE_MUSHROOM_2" -> "red_mushroom_block";
            case "STEP" -> "stone_slab";
            case "QUARTZ_ORE" -> "nether_quartz_ore";
            case "QUARTZ" -> "quartz";
            case "INK_SAC" -> "ink_sac";
            case "RECORD_3", "RECORD_4", "RECORD_5", "RECORD_6", "RECORD_7", "RECORD_8", "RECORD_9", "RECORD_10", "RECORD_11", "RECORD_12", "GOLD_RECORD", "GREEN_RECORD" -> "music_disc_13";
            case "REDSTONE_TORCH_ON" -> "redstone_torch";
            case "REDSTONE_LAMP_OFF" -> "redstone_lamp";
            case "DIODE" -> "repeater";
            case "REDSTONE_COMPARATOR" -> "comparator";
            case "COMMAND" -> "command_block";
            case "SLIME_BALL" -> "slime_ball";
            case "STAINED_GLASS_PANE_ITEM" -> col + "_stained_glass_pane";
            case "SKULL" -> "skeleton_skull";
            case "SNOW_BLOCK" -> "snow_block";
            case "GRASS" -> "grass_block";
            case "SOIL" -> "farmland";
            case "PRISMARINE" -> new String[]{"prismarine", "prismarine_bricks", "dark_prismarine"}[Math.max(0, Math.min(2, dur))];
            case "SPONGE" -> dur == 1 ? "wet_sponge" : "sponge";
            case "SAND" -> dur == 1 ? "red_sand" : "sand";
            case "COAL" -> dur == 1 ? "charcoal" : "coal";
            case "GOLDEN_APPLE" -> dur == 1 ? "enchanted_golden_apple" : "golden_apple";
            case "POTION" -> "potion";
            default -> m.toLowerCase(Locale.ROOT);
         };
         Item it = itemById(id);
         return it != null ? it : Items.PAPER;
      } else {
         return null;
      }
   }

   private boolean hasLook(String name) {
      if (name == null) {
         return false;
      }

      Look lk = this.looks.get().get(norm(name));
      if (lk == null) {
         return false;
      }

      // Ein gespeicherter Look ist nur "exakt", wenn er auch so gezeichnet werden kann:
      // Hypixel-Item-Modelle (z. B. Dyes) gibt es ohne Hypixel-Ressourcenpaket nicht -> dann lieber Web-/Wiki-Bild.
      if (lk.skin != null && !lk.skin.isEmpty()) {
         return true;
      }

      return lk.model == null || lk.model.isEmpty() || modelAvailable(lk.model);
   }

   private boolean hasSkin(String id, String name) {
      if ("RUNE".equals(id)) {
         return false;
      }

      ItemData.Raw r = ItemData.raw(id);
      if (r == null && name != null) {
         r = ItemData.raw(ItemData.idOf(name, this.looks.get()));
      }

      return r != null && r.skin() != null && !r.skin().isEmpty();
   }

   public List<String> images(String id, String name) {
      return this.imageIds(id, name);
   }

   List<String> imageIds(String id, String name) {
      DropLike di = this.di(name);
      if (di != null) {
         return di.coflIds();
      }

      String c = this.coflId(id, name);
      return c == null ? List.of() : List.of(c);
   }

   String coflId(String id, String name) {
      DropLike di = this.di(name);
      if (di != null) {
         return di.coflId();
      }

      if (name != null) {
         Look lk = this.looks.get().get(norm(name));
         if (lk != null && lk.sbId != null && !lk.sbId.isEmpty()) {
            return lk.sbId;
         }
      }

      return id != null && !id.isEmpty() ? id : null;
   }

   public String source(String id, String name) {
      if (name != null && this.local.get(name) != null) {
         return "local";
      }

      for (String img : this.imageIds(id, name)) {
         if (WebIcons.get(img) != null) {
            return "web";
         }
      }

      ItemStack st = this.stack(id, name);
      if (st == null) {
         return null;
      } else {
         return st.is(Items.PLAYER_HEAD) && !this.hasLook(name) && !this.hasSkin(id, name) ? "steve" : "item";
      }
   }

   public void prefetch() {
      for (String c : this.prefetchIds.get()) {
         WebIcons.get(c);
      }
   }

   /** true, wenn das Web-Bild echter ist als das Item (eigene Textur nicht bekannt). Gilt für Icon und 3D-Item gleich. */
   public boolean webFirst(String id, String name, ItemStack st, int size) {
      if (st != null && st.is(Items.ENCHANTED_BOOK)) {
         return false; // Hypixel benutzt das normale Buch
      }
      List<String> imgs = this.imageIds(id, name);
      boolean wiki = !imgs.isEmpty() && imgs.get(0).startsWith("https://");
      DropLike di = this.di(name);
      boolean force = wiki || di != null && "RUNE".equals(di.fixedId());
      boolean exact = !force && st != null && (this.hasLook(name) || this.hasSkin(id, name));
      boolean generic = st != null && st.is(Items.PAPER)
         || name != null && this.looks.get().containsKey(norm(name)) && !this.hasLook(name);
      return !exact && (size >= 16 || st == null || force || generic);
   }

   public void draw(GuiGraphicsExtractor g, String id, String name, int x, int y, int size, int color) {
      ItemStack pk = SbItems.pack(name, id);
      if (pk != null) {
         fitItem(g, pk, x, y, size);
         return;
      }
      if (name == null || !this.local.draw(g, name, x, y, size)) {
         ItemStack st = this.stack(id, name);
         if (this.webFirst(id, name, st, size)) {
            for (String img : this.imageIds(id, name)) {
               if (WebIcons.tryDraw(g, img, x, y, size)) {
                  return;
               }
            }
         }

         if (st != null) {
            fitItem(g, st, x, y, size);
         } else {
            WebIcons.draw(g, id, x, y, size, color);
         }
      }
   }

   private static final java.util.Map<ItemStack, Float> FIT = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

   /**
    * Item so zeichnen, dass sein sichtbares Modell die Fläche gleich ausfüllt: Köpfe und 3D-Pack-Modelle sind im
    * GUI sonst viel kleiner als flache Items. Maß = Modell-Umriss in GUI-Ansicht (1.0 = ganzer Slot).
    */
   public static void fitItem(GuiGraphicsExtractor g, ItemStack st, int x, int y, int size) {
      float k = FIT.computeIfAbsent(st, ItemTex::measure);
      g.pose().pushMatrix();
      g.pose().translate(x + size / 2.0F, y + size / 2.0F);
      g.pose().scale(size / 16.0F * k, size / 16.0F * k);
      g.pose().translate(-8.0F, -8.0F);
      g.item(st, 0, 0);
      g.pose().popMatrix();
   }

   private static float measure(ItemStack st) {
      try {
         Minecraft mc = Minecraft.getInstance();
         net.minecraft.client.renderer.item.ItemStackRenderState rs = new net.minecraft.client.renderer.item.ItemStackRenderState();
         mc.getItemModelResolver().updateForTopItem(rs, st, net.minecraft.world.item.ItemDisplayContext.GUI, mc.level, mc.player, 0);
         net.minecraft.world.phys.AABB b = rs.getModelBoundingBox();
         double m = Math.max(b.getXsize(), b.getYsize());
         if (!(m > 0.05) || Double.isInfinite(m)) {
            return 1.0F;
         }
         return (float)Math.max(0.8, Math.min(2.6, 1.0 / m));
      } catch (Throwable e) {
         return 1.0F;
      }
   }
}