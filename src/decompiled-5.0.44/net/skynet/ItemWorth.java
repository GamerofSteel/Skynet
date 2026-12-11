package net.skynet;

import java.util.Locale;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

public final class ItemWorth {
   private static final String[] MASTER = new String[]{
      "FIRST_MASTER_STAR", "SECOND_MASTER_STAR", "THIRD_MASTER_STAR", "FOURTH_MASTER_STAR", "FIFTH_MASTER_STAR"
   };
   private static final Set<String> GEMS = Set.of(
      "RUBY", "AMETHYST", "JADE", "SAPPHIRE", "AMBER", "TOPAZ", "JASPER", "OPAL", "AQUAMARINE", "CITRINE", "ONYX", "PERIDOT"
   );

   private ItemWorth() {
   }

   private static double p(String id) {
      double v = Data.value(id);
      return v > 0.0 ? v : 0.0;
   }

   public static double of(String id, CompoundTag ea) {
      double base = Data.value(id);
      double add = 0.0;
      if (ea != null && !ea.isEmpty()) {
         if (ea.getIntOr("rarity_upgrades", 0) > 0) {
            add += p("RECOMBOBULATOR_3000") * 0.8;
         }

         int hp = ea.getIntOr("hot_potato_count", 0);
         add += Math.min(10, hp) * p("HOT_POTATO_BOOK") + Math.max(0, hp - 10) * p("FUMING_POTATO_BOOK") * 0.6;
         CompoundTag en = ea.getCompoundOrEmpty("enchantments");

         for (String k : en.keySet()) {
            double v = p("ENCHANTMENT_" + k.toUpperCase(Locale.ROOT) + "_" + en.getIntOr(k, 0));
            add += v * 0.85;
         }

         int stars = Math.max(ea.getIntOr("upgrade_level", 0), ea.getIntOr("dungeon_item_level", 0));

         for (int i = 5; i < Math.min(10, stars); i++) {
            add += p(MASTER[i - 5]);
         }

         CompoundTag gems = ea.getCompoundOrEmpty("gems");

         for (String k : gems.keySet()) {
            if (!k.endsWith("_gem") && !k.equals("unlocked_slots")) {
               String q = gems.get(k) instanceof CompoundTag c ? c.getStringOr("quality", "") : gems.getStringOr(k, "");
               String type = k.substring(0, Math.max(0, k.lastIndexOf(95)));
               if (!GEMS.contains(type)) {
                  type = gems.getStringOr(k + "_gem", "");
               }

               if (!q.isEmpty() && !type.isEmpty()) {
                  add += p(q + "_" + type + "_GEM");
               }
            }
         }

         add += ea.getIntOr("art_of_war_count", 0) * p("THE_ART_OF_WAR") * 0.6;
         if (ea.getIntOr("artOfPeaceApplied", 0) > 0) {
            add += p("THE_ART_OF_PEACE") * 0.8;
         }

         add += ea.getIntOr("wood_singularity_count", 0) * p("WOOD_SINGULARITY") * 0.5;
         add += ea.getIntOr("farming_for_dummies_count", 0) * p("FARMING_FOR_DUMMIES") * 0.5;
         add += ea.getIntOr("polarvoid", 0) * p("POLARVOID_BOOK");
         add += ea.getIntOr("tuned_transmission", 0) * p("TRANSMISSION_TUNER") * 0.7;
         add += ea.getIntOr("mana_disintegrator_count", 0) * p("MANA_DISINTEGRATOR") * 0.8;
         if (ea.getIntOr("jalapeno_count", 0) > 0) {
            add += p("JALAPENO_BOOK") * 0.8;
         }

         if (ea.getIntOr("ethermerge", 0) > 0) {
            add += p("ETHERWARP_CONDUIT");
         }

         for (Tag t : ea.getListOrEmpty("ability_scroll")) {
            add += p(t.asString().orElse(""));
         }

         for (String k : new String[]{"power_ability_scroll", "drill_part_engine", "drill_part_fuel_tank", "drill_part_upgrade_module"}) {
            String v = ea.getStringOr(k, "");
            if (!v.isEmpty()) {
               add += p(v.toUpperCase(Locale.ROOT));
            }
         }

         String skin = ea.getStringOr("skin", "");
         if (!skin.isEmpty() && !id.startsWith("PET")) {
            add += p(skin) * 0.67;
         }

         String dye = ea.getStringOr("dye_item", "");
         if (!dye.isEmpty()) {
            add += p(dye) * 0.9;
         }
      }

      return !(base > 0.0) && add <= 0.0 ? Double.NaN : (base > 0.0 ? base : 0.0) + add;
   }
}
