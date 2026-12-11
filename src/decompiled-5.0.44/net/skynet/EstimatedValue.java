package net.skynet;

import com.mojang.serialization.Dynamic;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.ToDoubleFunction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class EstimatedValue {
   private static boolean init = false;
   private static boolean ok = false;
   private static Method retrieverOf;
   private static Method stackOf;
   private static Method calculate;
   private static Method itemData;
   private static Method price;
   private static final Map<ItemStack, double[]> CACHE = new WeakHashMap<>();
   private static final ToDoubleFunction<String> PRICES = id -> {
      if (id == null) {
         return 0.0;
      }

      Data.Bz bz = Data.bazaar.get(id);
      if (bz != null && bz.buy() > 0.0) {
         return bz.buy();
      }

      Double lb = Data.lbin.get(id);
      return lb != null && lb > 0.0 ? lb : 0.0;
   };

   private EstimatedValue() {
   }

   private static boolean init() {
      if (init) {
         return ok;
      }

      init = true;

      try {
         ClassLoader cl = EstimatedValue.class.getClassLoader();
         Class<?> retr = Class.forName("de.hysky.skyblocker.utils.networth.SkyblockItemMetadataRetriever", true, cl);
         Class<?> sis = Class.forName("net.azureaaron.networth.item.SkyblockItemStack", true, cl);
         Class<?> imr = Class.forName("net.azureaaron.networth.item.ItemMetadataRetriever", true, cl);
         Class<?> calc = Class.forName("net.azureaaron.networth.ItemCalculator", true, cl);
         Class<?> sup = Class.forName("de.hysky.skyblocker.utils.networth.NetworthDataSuppliers", true, cl);
         Class<?> res = Class.forName("net.azureaaron.networth.NetworthResult", true, cl);
         retrieverOf = retr.getMethod("of", CompoundTag.class, String.class);
         stackOf = sis.getMethod("of", String.class, int.class, Dynamic.class, imr);
         itemData = sup.getMethod("getSkyblockItemData");

         for (Method m : calc.getMethods()) {
            if (m.getName().equals("calculate")
               && m.getParameterCount() == 3
               && m.getParameterTypes()[0] == sis
               && m.getParameterTypes()[1] == ToDoubleFunction.class) {
               calculate = m;
            }
         }

         price = res.getMethod("price");
         ok = calculate != null;
      } catch (Throwable t) {
         ok = false;
      }

      return ok;
   }

   public static double of(ItemStack stack) {
      if (stack != null && !stack.isEmpty() && init()) {
         long now = System.currentTimeMillis();
         double[] c = CACHE.get(stack);
         if (c != null && now - (long)c[1] < 3000L) {
            return c[0];
         }

         double v = -1.0;

         try {
            CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            String id = tag.getStringOr("id", "");
            if (!id.isEmpty()) {
               Object meta = retrieverOf.invoke(null, tag, id);
               Object sis = stackOf.invoke(null, id, 1, new Dynamic<>(NbtOps.INSTANCE, tag), meta);
               Object result = calculate.invoke(null, sis, PRICES, itemData.invoke(null));
               v = (Double)price.invoke(result);
            }
         } catch (Throwable var11) {
         }

         CACHE.put(stack, new double[]{v, now});
         return v;
      } else {
         return -1.0;
      }
   }
}
