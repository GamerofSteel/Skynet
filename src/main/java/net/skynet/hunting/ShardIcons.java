package net.skynet.hunting;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.skynet.common.Chrome;
import net.skynet.common.ItemTex;

/** Icon je Attribut: so, wie Hypixel es im Menü zeigt. Einmal gesehen, bleibt es gemerkt. */
final class ShardIcons {
   private static final ItemTex TEX = new ItemTex(n -> null, () -> ShardConfig.I.looks, ShardConfig::saveIcons, null, List::of);
   private static final Map<String, ItemStack> CACHE = new HashMap<>();
   private static long cachedAt;

   private ShardIcons() {
   }

   private static String key(Shards.Shard s) {
      return s.ability().toLowerCase(Locale.ROOT);
   }

   static void learn(Shards.Shard s, ItemStack st) {
      if (!ShardConfig.I.looks.containsKey(key(s))) {
         TEX.capture(key(s), st);
         CACHE.remove(s.ability());
      }
   }

   static ItemStack of(Shards.Shard s) {
      long now = System.currentTimeMillis();
      if (now - cachedAt > 10000L) {
         cachedAt = now;
         CACHE.clear();
      }
      return CACHE.computeIfAbsent(s.ability(), k -> {
         ItemStack st = null;
         try {
            st = TEX.stack(s.id().isEmpty() ? "SHARD" : s.id(), s.ability());
         } catch (Throwable ignored) {
         }
         return st == null || st.isEmpty() ? Chrome.stack(Items.PRISMARINE_SHARD) : st;
      });
   }
}