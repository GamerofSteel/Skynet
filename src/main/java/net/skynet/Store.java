package net.skynet;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

public final class Store {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("skynet.json");
   public static Store.State S = new Store.State();

   private Store() {
   }

   public static void load() {
      try {
         if (Files.exists(FILE)) {
            Store.State s = (Store.State)GSON.fromJson(Files.readString(FILE, StandardCharsets.UTF_8), Store.State.class);
            if (s != null) {
               S = s;
            }

            if (S.portfolio == null) {
               S.portfolio = new ArrayList<>();
            }

            if (S.alarms == null) {
               S.alarms = new LinkedHashSet<>();
            }

            if (S.priceAlerts == null) {
               S.priceAlerts = new ArrayList<>();
            }

            if (S.portfolio.removeIf(p -> "RUNE".equals(p.id) || "UNIQUE_RUNE".equals(p.id))) {
               save();
            }

            if (S.lastPlayer == null) {
               S.lastPlayer = "";
            }

            if (S.snaps == null) {
               S.snaps = new ArrayList<>();
            }

            if (S.goalName == null) {
               S.goalName = "";
            }

            if (S.vsA == null) {
               S.vsA = "";
            }

            if (S.vsB == null) {
               S.vsB = "";
            }
         }
      } catch (Exception e) {
         LoggerFactory.getLogger("SkyNet").warn("skynet.json konnte nicht gelesen werden", e);
         net.skynet.common.JsonFile.broken(FILE, e);
      }
   }

   public static synchronized void save() {
      try {
         Path tmp = FILE.resolveSibling(FILE.getFileName() + ".tmp");
         Files.writeString(tmp, GSON.toJson(S), StandardCharsets.UTF_8);

         try {
            Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
         } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING);
         }
      } catch (Exception e) {
         LoggerFactory.getLogger("SkyNet").warn("skynet.json konnte nicht gespeichert werden", e);
      }
   }

   public static boolean addUnique(String id, String uuid) {
      Store.Pos found = null;

      for (Store.Pos p : S.portfolio) {
         if (p.uuids == null) {
            p.uuids = new ArrayList<>();
         }

         if (uuid != null && !uuid.isEmpty() && p.uuids.contains(uuid)) {
            return false;
         }

         if (p.id.equals(id)) {
            found = p;
         }
      }

      if (found == null) {
         found = new Store.Pos(id, 1);
         S.portfolio.add(found);
      } else {
         found.qty++;
      }

      if (uuid != null && !uuid.isEmpty()) {
         found.uuids.add(uuid);
      }

      return true;
   }

   public static void addToPortfolio(String id, int qty) {
      for (Store.Pos p : S.portfolio) {
         if (p.id.equals(id)) {
            p.qty += qty;
            save();
            return;
         }
      }

      S.portfolio.add(new Store.Pos(id, qty));
      save();
   }

   public static final class Pos {
      public String id;
      public int qty = 1;
      public double buy = -1.0;
      public long added = System.currentTimeMillis();
      public List<String> uuids = new ArrayList<>();

      public Pos() {
      }

      public Pos(String id, int qty) {
         this.id = id;
         this.qty = qty;
      }
   }

   public static final class PriceAlert {
      public String id;
      public boolean above;
      public double price;
      public boolean active = true;

      public PriceAlert() {
      }

      public PriceAlert(String id, boolean above, double price) {
         this.id = id;
         this.above = above;
         this.price = price;
      }
   }

   public static final class Snap {
      public long t;
      public double coins;
      public double items;
      public double portfolio;
      public double skillAvg;
      public double sbLevel;
      public double cata;
   }

   public static final class State {
      public List<Store.Pos> portfolio = new ArrayList<>();
      public Set<String> alarms = new LinkedHashSet<>();
      public int alarmLead = 5;
      public boolean tooltips = true;
      public int lastTab = 0;
      public int uiSize = 0;
      public boolean onlyBin = false;
      public boolean directCommands = true;
      public boolean joinAnimation = true;
      public boolean hypixelAdded = false;
      /** Party-Zustand über Disconnect/Neustart (Hypixel wirft Offline-Mitglieder nach 5 min raus). */
      public boolean partyIn = false;
      public long partySeenAt = 0L;
      public boolean autoUpdateMods = true;
      public int heldItemSize = 100;
      public int heldItemX = 0;
      public int heldItemY = 0;
      public int heldItemZ = 0;
      public int swingSpeed = 100;
      public int useAnimSpeed = 100;
      public boolean fpsBoost = true;
      public List<Store.PriceAlert> priceAlerts = new ArrayList<>();
      public String lastPlayer = "";
      public List<Store.Snap> snaps = new ArrayList<>();
      public String goalName = "";
      public double goalCoins = 0.0;
      public String vsA = "";
      public String vsB = "";
   }
}
