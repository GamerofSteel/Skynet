package net.skynet.gui;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ResolvableProfile;
import net.skynet.Data;

public final class Icons {
   private static final Map<String, ItemStack> CACHE = new HashMap<>();
   private static int cachedVersion = -1;
   private static final String[] COLORS = new String[]{
      "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"
   };
   private static final String[] DYES = new String[]{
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
   };
   private static final Map<String, String> LEGACY = new HashMap<>();

   private Icons() {
   }

   private static Item item(String name) {
      Identifier id = Identifier.tryParse("minecraft:" + name);
      return id != null && BuiltInRegistries.ITEM.containsKey(id) ? BuiltInRegistries.ITEM.getValue(id) : null;
   }

   private static String material(String mat, int dur) {
      String col = dur >= 0 && dur < 16 ? COLORS[dur] : "white";
      switch (mat) {
         case "WOOL":
            return col + "_wool";
         case "CARPET":
            return col + "_carpet";
         case "STAINED_CLAY":
            return col + "_terracotta";
         case "STAINED_GLASS":
            return col + "_stained_glass";
         case "STAINED_GLASS_PANE":
            return col + "_stained_glass_pane";
         case "INK_SACK":
            return dur >= 0 && dur < 16 ? DYES[dur] : "ink_sac";
         case "RAW_FISH":
            return dur == 1 ? "salmon" : (dur == 2 ? "tropical_fish" : (dur == 3 ? "pufferfish" : "cod"));
         case "SKULL_ITEM":
            return dur == 1
               ? "wither_skeleton_skull"
               : (dur == 2 ? "zombie_head" : (dur == 4 ? "creeper_head" : (dur == 0 ? "skeleton_skull" : "player_head")));
         default:
            if (LEGACY.containsKey(mat)) {
               return LEGACY.get(mat);
            } else {
               String m = mat.toLowerCase(Locale.ROOT);
               if (m.startsWith("gold_")) {
                  return "golden_" + m.substring(5);
               } else {
                  return m.startsWith("wood_") ? "wooden_" + m.substring(5) : m;
               }
            }
      }
   }

   public static void draw(GuiGraphicsExtractor g, String id, int x, int y, int fallbackColor) {
      WebIcons.Tex t = WebIcons.get(id);
      if (t != null) {
         g.blit(RenderPipelines.GUI_TEXTURED, t.id(), x, y, 0.0F, 0.0F, 16, 16, t.w(), t.h(), t.w(), t.h());
      } else {
         ItemStack st = of(id);
         if (!st.isEmpty() && st.getItem() != Items.PAPER) {
            g.item(st, x, y);
         } else {
            Theme.round(g, x + 3, y + 3, 10, 10, Theme.alpha(fallbackColor, 85));
         }
      }
   }

   public static ItemStack of(String id) {
      if (cachedVersion != Data.version) {
         CACHE.clear();
         cachedVersion = Data.version;
      }

      ItemStack c = CACHE.get(id);
      if (c != null) {
         return c;
      }

      try {
         ItemStack st = build(id);
         CACHE.put(id, st);
         return st;
      } catch (Exception e) {
         return ItemStack.EMPTY;
      }
   }

   private static ItemStack build(String id) {
      if (id == null) {
         return new ItemStack(Items.PAPER);
      }

      if (id.startsWith("ENCHANTMENT_")) {
         return new ItemStack(Items.ENCHANTED_BOOK);
      }

      if (id.contains(";")) {
         return new ItemStack(Items.BONE);
      }

      Data.Item d = Data.items.get(id);
      if (d != null && d.material() != null) {
         Item it = item(material(d.material(), d.durability()));
         if (it == null) {
            it = Items.PAPER;
         }

         ItemStack st = new ItemStack(it);

         try {
            if (d.skin() != null && it == Items.PLAYER_HEAD) {
               PropertyMap props = new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", d.skin())));
               st.set(DataComponents.PROFILE, ResolvableProfile.createResolved(new GameProfile(UUID.nameUUIDFromBytes(id.getBytes()), "skynet", props)));
            }

            if (d.color() >= 0) {
               st.set(DataComponents.DYED_COLOR, new DyedItemColor(d.color()));
            }
         } catch (Exception var5) {
         }

         return st;
      } else {
         return new ItemStack(Items.PAPER);
      }
   }

   static {
      String[][] m = new String[][]{
         {"SKULL_ITEM", "player_head"},
         {"EMPTY_MAP", "map"},
         {"RED_ROSE", "poppy"},
         {"YELLOW_FLOWER", "dandelion"},
         {"DOUBLE_PLANT", "sunflower"},
         {"CARROT_STICK", "carrot_on_a_stick"},
         {"LOG", "oak_log"},
         {"LOG_2", "acacia_log"},
         {"WOOD", "oak_planks"},
         {"FIREWORK", "firework_rocket"},
         {"EXP_BOTTLE", "experience_bottle"},
         {"WATCH", "clock"},
         {"SULPHUR", "gunpowder"},
         {"ENDER_STONE", "end_stone"},
         {"NETHER_STALK", "nether_wart"},
         {"SEEDS", "wheat_seeds"},
         {"MELON", "melon_slice"},
         {"MELON_BLOCK", "melon"},
         {"SNOW_BALL", "snowball"},
         {"LEASH", "lead"},
         {"BOOK_AND_QUILL", "writable_book"},
         {"IRON_BARDING", "iron_horse_armor"},
         {"GOLD_BARDING", "golden_horse_armor"},
         {"DIAMOND_BARDING", "diamond_horse_armor"},
         {"SPECKLED_MELON", "glistering_melon_slice"},
         {"RAW_CHICKEN", "chicken"},
         {"PORK", "porkchop"},
         {"GRILLED_PORK", "cooked_porkchop"},
         {"RAW_BEEF", "beef"},
         {"MUSHROOM_SOUP", "mushroom_stew"},
         {"NETHER_BRICK_ITEM", "nether_brick"},
         {"WEB", "cobweb"},
         {"LONG_GRASS", "short_grass"},
         {"SAPLING", "oak_sapling"},
         {"LEAVES", "oak_leaves"},
         {"LEAVES_2", "acacia_leaves"},
         {"STEP", "smooth_stone_slab"},
         {"HUGE_MUSHROOM_1", "brown_mushroom_block"},
         {"HUGE_MUSHROOM_2", "red_mushroom_block"},
         {"COOKED_FISH", "cooked_cod"},
         {"MONSTER_EGG", "pig_spawn_egg"},
         {"STAINED_CLAY", "terracotta"},
         {"HARD_CLAY", "terracotta"},
         {"QUARTZ_ORE", "nether_quartz_ore"},
         {"SLIME_BALL", "slime_ball"},
         {"WORKBENCH", "crafting_table"},
         {"ENCHANTMENT_TABLE", "enchanting_table"},
         {"REDSTONE_TORCH_ON", "redstone_torch"},
         {"THIN_GLASS", "glass_pane"},
         {"IRON_FENCE", "iron_bars"},
         {"FENCE", "oak_fence"},
         {"SMOOTH_BRICK", "stone_bricks"},
         {"MYCEL", "mycelium"},
         {"GRASS", "grass_block"},
         {"RAW_FISH", "cod"},
         {"INK_SACK", "ink_sac"},
         {"NETHER_STAR", "nether_star"},
         {"GOLD_RECORD", "music_disc_13"},
         {"GREEN_RECORD", "music_disc_cat"},
         {"BED", "red_bed"},
         {"SIGN", "oak_sign"},
         {"BOAT", "oak_boat"},
         {"WOOD_DOOR", "oak_door"},
         {"TRAP_DOOR", "oak_trapdoor"},
         {"CAKE", "cake"},
         {"POTION", "potion"},
         {"STAINED_GLASS", "glass"},
         {"STAINED_GLASS_PANE", "glass_pane"},
         {"WOOL", "white_wool"},
         {"CARPET", "white_carpet"}
      };

      for (String[] e : m) {
         LEGACY.put(e[0], e[1]);
      }
   }
}
