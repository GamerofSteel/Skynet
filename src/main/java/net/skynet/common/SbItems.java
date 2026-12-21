package net.skynet.common;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Echte SkyBlock-Items mit Original-Texturen: 1) Modelle aus Hypixels offiziellem SkyBlock-Ressourcenpaket
 * (Namespace hypixel_skyblock, Items/Modelle/Texturen fest im Jar, also immer da), 2) NEU-Item-Repo (Köpfe):
 * über Skyblocker, wenn es geladen ist (26.2/26.3), sonst über SkyNets eigenen Abruf {@link NeuRepo} (26.4).
 * null, wenn nichts passt.
 */
public final class SbItems {
   private static final Map<String, Identifier> PACK = new HashMap<>();
   /** Mitgelieferte Original-Köpfe (Skins aus dem NEU-Repo): Key → skynet:head_<key>. */
   private static final Map<String, Identifier> HEADS = new HashMap<>();
   private static final Map<String, ItemStack> CACHE = new HashMap<>();
   private static final Map<String, Long> MISS = new HashMap<>();
   private static final Map<String, String> ALIAS = Map.of("titanoboa_shed", "titanboa_shed");
   private static long indexedAt;
   private static Method repoGet;
   private static boolean repoTried;

   private SbItems() {
   }

   /** „Emperor's Skull“ → emperors_skull. */
   public static String key(String name) {
      String l = name.replaceAll("§.", "").toLowerCase(Locale.ROOT).replace("'", "").trim();
      l = l.replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
      return ALIAS.getOrDefault(l, l);
   }

   private static void index() {
      long now = System.currentTimeMillis();
      if (!PACK.isEmpty() && now - indexedAt < 60_000L || now - indexedAt < 5_000L) {
         return;
      }
      indexedAt = now;
      try {
         Map<String, Identifier> m = new HashMap<>();
         for (Identifier id : Minecraft.getInstance().getResourceManager()
            .listResources("items/item", i -> i.getNamespace().equals("hypixel_skyblock") && i.getPath().endsWith(".json")).keySet()) {
            String p = id.getPath().substring("items/".length(), id.getPath().length() - 5);
            String base = p.substring(p.lastIndexOf('/') + 1);
            m.putIfAbsent(base, Identifier.fromNamespaceAndPath("hypixel_skyblock", p));
         }
         Map<String, Identifier> h = new HashMap<>();
         for (Identifier id : Minecraft.getInstance().getResourceManager()
            .listResources("items", i -> i.getNamespace().equals("skynet") && i.getPath().startsWith("items/head_") && i.getPath().endsWith(".json")).keySet()) {
            String p = id.getPath().substring("items/".length(), id.getPath().length() - 5);
            h.put(p.substring("head_".length()), Identifier.fromNamespaceAndPath("skynet", p));
         }
         HEADS.clear();
         HEADS.putAll(h);
         if (m.size() != PACK.size()) {
            CACHE.clear();
            MISS.clear();
         }
         PACK.clear();
         PACK.putAll(m);
      } catch (Throwable ignored) {
      }
   }

   /** Item direkt per NEU-ID (z. B. TITANOBOA_SC = Kopf der Sea Creature), sonst null. */
   public static ItemStack forId(String neuId) {
      String k = "#" + neuId;
      if (CACHE.containsKey(k)) {
         return CACHE.get(k);
      }
      Long miss = MISS.get(k);
      if (miss != null && System.currentTimeMillis() - miss < 10_000L) {
         return null;
      }
      // 5.0.137: zuerst SkyNets eigene Item-Daten (Hypixel-API, Kopf-Skin), das Repo nur noch für Nicht-Items (z. B. *_SC)
      ItemStack st = own(neuId);
      if (st == null) {
         st = repo(neuId);
      }
      if (st != null) {
         CACHE.put(k, st);
      } else {
         MISS.put(k, System.currentTimeMillis());
      }
      return st;
   }

   /** Original-Textur aus Hypixels Paket oder als mitgelieferter Original-Kopf, sonst null. */
   public static ItemStack pack(String name) {
      return pack(name, null);
   }

   /** Wie pack(name), versucht zusätzlich die SkyBlock-ID (das Paket benennt manche Items nach ihr, z. B. chocolate_chip). */
   public static ItemStack pack(String name, String id) {
      index();
      for (String n : new String[]{name, id, id == null ? null : id.replaceAll(";\\d+$", "")}) {
         if (n == null) {
            continue;
         }
         String k = key(n);
         if (k.isEmpty()) {
            continue;
         }
         Identifier model = PACK.get(k);
         if (model == null) {
            model = HEADS.get(k);
         }
         if (model != null) {
            return stackFor(k, model);
         }
      }
      return null;
   }

   private static ItemStack stackFor(String k, Identifier model) {
      ItemStack hit = CACHE.get("@" + k);
      if (hit != null) {
         return hit;
      }
      // 5.0.135: vor dem Binden der Item-Komponenten (Server-Wechsel, Hauptmenü) kein Absturz und nichts Leeres cachen
      ItemStack st = Chrome.stack(Items.PAPER);
      if (st.isEmpty()) {
         return null;
      }
      st.set(DataComponents.ITEM_MODEL, model);
      CACHE.put("@" + k, st);
      return st;
   }

   /** Item mit Original-Textur zum Drop-Namen, sonst null. */
   public static ItemStack forName(String name) {
      String k = key(name);
      if (k.isEmpty()) {
         return null;
      }
      index();
      if (CACHE.containsKey(k)) {
         return CACHE.get(k);
      }
      Long miss = MISS.get(k);
      if (miss != null && System.currentTimeMillis() - miss < 10_000L) {
         return null;
      }
      ItemStack st = null;
      Identifier model = PACK.get(k);
      if (model != null) {
         st = Chrome.stack(Items.PAPER);
         if (st.isEmpty()) {
            return null;
         }
         st.set(DataComponents.ITEM_MODEL, model);
      } else {
         String up = k.toUpperCase(Locale.ROOT);
         for (String id : new String[]{up, up + ";4", up + ";5", up + ";3", up + ";2"}) {
            st = repo(id);
            // eigener Abruf läuft noch: nicht gleich alle Varianten anfragen, sondern auf die Antwort warten
            if (st != null || NeuRepo.pending(id)) {
               break;
            }
         }
      }
      // nur Treffer merken: das Repo/Paket kann später noch laden
      if (st != null) {
         CACHE.put(k, st);
         MISS.remove(k);
      } else {
         MISS.put(k, System.currentTimeMillis());
      }
      return st;
   }

   /** Kopf aus SkyNets Item-Daten (Hypixel items API: skin.value), sonst null. */
   private static ItemStack own(String id) {
      try {
         net.skynet.Data.Item it = net.skynet.Data.items.get(id);
         if (it == null || it.skin() == null || it.skin().isEmpty()) {
            return null;
         }
         ItemStack st = net.skynet.qol.Gui.head(it.skin());
         return st.isEmpty() ? null : st;
      } catch (Throwable e) {
         return null;
      }
   }

   /** NEU-Repo: über Skyblocker (per Reflection, falls geladen), sonst über SkyNets eigenen Abruf. */
   private static ItemStack repo(String neuId) {
      if (!repoTried) {
         repoTried = true;
         try {
            repoGet = Class.forName("de.hysky.skyblocker.skyblock.itemlist.ItemRepository").getMethod("getItemStack", String.class);
         } catch (Throwable e) {
            repoGet = null;
         }
      }
      if (repoGet == null) {
         return ownRepo(neuId);
      }
      try {
         Object f = repoGet.invoke(null, neuId);
         if (f == null) {
            return null;
         }
         Object st = f.getClass().getMethod("getStackOrEmpty").invoke(f);
         return st instanceof ItemStack s && !s.isEmpty() ? s.copy() : null;
      } catch (Throwable e) {
         return null;
      }
   }

   /** Ohne Skyblocker (26.4): Kopf aus dem NEU-Repo; beim ersten Mal null, nach dem Abruf gibt der nächste Aufruf den Kopf. */
   private static ItemStack ownRepo(String neuId) {
      if (neuId == null || neuId.isEmpty()) {
         return null;
      }
      String skin = NeuRepo.skin(neuId, SbItems::fetched);
      if (skin == null || skin.isEmpty()) {
         return null;
      }
      try {
         ItemStack st = net.skynet.qol.Gui.head(skin);
         return st.isEmpty() ? null : st;
      } catch (Throwable e) {
         return null;
      }
   }

   /** Client-Thread: Abruf fertig, Sperre aufheben, damit der nächste Aufruf (nächster Frame) das Ergebnis nutzt. */
   private static void fetched(String neuId) {
      MISS.remove("#" + neuId);
      MISS.remove(neuId.replaceAll(";\\d+$", "").toLowerCase(Locale.ROOT));
   }
}
