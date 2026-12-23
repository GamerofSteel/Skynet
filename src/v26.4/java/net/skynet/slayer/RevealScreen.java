package net.skynet.slayer;

import net.skynet.gui.Boxes;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.skynet.common.Cinematic;
import net.skynet.common.Prices;
import net.skynet.common.SpinHooks;
import org.slf4j.LoggerFactory;

public final class RevealScreen extends Screen implements Cinematic {
   private static final int GRAVE = 0;
   private static final int DEN = 1;
   private static final int WOLF = 2;
   private static final int END = 3;
   private static final int FIRE = 4;
   private static final int RIFT = 5;
   private static final RevealScreen.Look[] LOOKS = new RevealScreen.Look[]{
      new RevealScreen.Look("Graveyard", -16578550, -15321814, -15062496, -16117235, -10502273, -8585314, -10590110, -6422600, -11643312),
      new RevealScreen.Look("Spider's Den", -16317692, -14021104, -14018542, -15792121, -9754070, -50373, -11912654, -3556960, -12964826),
      new RevealScreen.Look("Howling Cave", -16578796, -14931382, -13879991, -15459801, -5716760, -2560769, -7824982, -1, -6306072),
      new RevealScreen.Look("The End", -16449270, -14808272, -10593734, -14277606, -8765520, -2065409, -15069148, -3642369, -15069148),
      new RevealScreen.Look("Crimson Isle", -15334398, -8772600, -12971512, -15137021, -38374, -20416, -12962248, -24528, -10871266),
      new RevealScreen.Look("The Rift", -16643060, -14020806, -14930390, -16050925, -12595024, -49056, -10493744, -8388640, -13735066)
   };
   private final SlayerType type;
   private final int floor;
   private final boolean master;
   private final int bossKind;
   private final String name;
   private final String id;
   private final int rank;
   private final int kind;
   private final int col;
   private final boolean golden;
   private final RevealScreen.Look lk;
   private final double price;
   private final long born = System.nanoTime();
   private long skipMs = 0L;
   private long last = -1L;
   private boolean closing = false;
   private final long tFly = 650L;
   private final long tMet = 1450L;
   private final long tSum;
   private final long tDark;
   private final long tOpen;
   /** Dungeon: Start der Floor-Aktion (Slayer: = tOpen). */
   private final long tAct;
   /** mit R zum Einsammeln gesprungen */
   private boolean skipped;
   private final long tName;
   private final long tFlip;
   private final long tRev;
   private final long tCol;
   private final long tLand;
   private final long tOut;
   private final long tEnd;
   private final long[] knocks;
   private final long[] chains;
   private final long[] tierAt;
   private final long tFlickA;
   private final long tFlickB;
   private final String clean;
   /** Slayer-Ablauf ab 5.0.62 (Dungeons behalten den alten). */
   private final boolean neo;
   private final long[] starAt;
   private final long tVal;
   private final long tCharge;
   private final long tVerdict;
   private final float chargeTo;
   private Item3D item3d;
   private static final int N = 64;
   private static final int P = 160;
   private static final float ZA = 24.0F;
   private final float[] px = new float[64];
   private final float[] pz = new float[64];
   private final float[] ph = new float[64];
   private final int[] pv = new int[64];
   private final float[] qx = new float[160];
   private final float[] qy = new float[160];
   private final float[] qz = new float[160];
   private final String[] before = new String[36];
   private int tgt = -2;
   private boolean tgtReal = false;
   private boolean landed = false;
   private long landAt = 0L;
   private long lastScan = 0L;
   private float icx;
   private float icy;
   private final float[] trX = new float[48];
   private final float[] trY = new float[48];
   private final long[] trT = new long[48];
   private int trN = 0;
   private ItemStack[] coins;
   private String countLine = null;
   private static Identifier glowId;
   private static boolean glowFailed;
   private long perfSum;
   private long perfMax;
   private int perfN;
   private float cxS;
   private float horS;
   private float fS;
   private float camX;
   private float camY;
   private float camZ;
   private float PX;
   private float PY;
   private float PS;
   private float cosY = 1.0F;
   private float sinY = 0.0F;
   private final float[] tc = new float[3];
   private static final int SKY_M = 24;
   private boolean baked;
   private float skyOff;
   private final Voxel.Model bossM;
   private final Voxel.Model pillarM;
   private final Voxel.Light vl = new Voxel.Light();
   private final Voxel.Cam vcam = this::toCam;
   private final float[] eyeBuf = new float[30];
   private static final String[] BOSS_NAMES = {"", "Bonzo", "Scarf", "The Professor", "Thorn", "Livid", "Sadan", "Necron"};
   private int eyeN = 0;
   /** Neue 3D-Bühne der sechs Slayer; null = alte Szene (Dungeons oder Fehler). */
   private StageGui stage;
   private static final float BZ = 29.0F;
   private static final float PILLAR_S = 0.06F;
   private static final float[] BOSS_H = new float[]{5.6F, 4.2F, 4.6F, 6.6F, 5.6F, 5.8F};
   private static final int[] EYE_C = new int[]{-53200, -57312, -53200, -2065409, -8080, -57280};
   private static final float[][] PIL = new float[][]{{-3.4F, 26.6F}, {3.4F, 26.6F}, {-4.4F, 22.6F}, {4.4F, 22.6F}};
   private Voxel.Model chestM;
   private Voxel.Model chestG;
   private Voxel.Model altarM;
   private Voxel.Model splM;
   private Voxel.Model orbM;
   private Voxel.Model decoM;
   private static final float CS = 0.10285715F;
   private static final long[] BOLTS = new long[]{0L, 260L, 700L, 1350L};
   private static final float AT = 0.95F;
   private final float[] ca = new float[3];
   private final float[] cb = new float[3];
   private final float[] cc = new float[3];
   private final float[] cd = new float[3];
   private float cardX;
   private float cardY;
   private float cardW;
   private float cardH;
   private static final String ROLL = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789?#%&$";
   private int lastPriceTick = -1;
   private static final int PW = 176;
   private static final int PH = 100;
   private static final String[] TIER = new String[]{"", "RARE", "VERY RARE", "CRAZY RARE", "RNGESUS", "GOLDEN"};
   private static final String[][] FACES = new String[][]{
      {"aaaaaaaa", "aaaaaaaa", "aaaaaaaa", "aeeaaeea", "aaabbaaa", "aabbbbaa", "aabaabaa", "aaaaaaaa"},
      {"bbbbbbbb", "bbbbbbbb", "bbebbebb", "beebbeeb", "bbbbbbbb", "bebbbbeb", "bbbbbbbb", "bbbbbbbb"},
      {"aaaaaaaa", "aaaaaaaa", "aeaaaaea", "aaaaaaaa", "aabbbbaa", "aabmmbaa", "aaaaaaaa", "aaaaaaaa"},
      {"bbbbbbbb", "bbbbbbbb", "bbbbbbbb", "bbbbbbbb", "eeebbeee", "bbbbbbbb", "bbbbbbbb", "bbbbbbbb"},
      {"aaaaaaaa", "abaaaaba", "aaaaaaaa", "aeeaaeea", "aaaaaaaa", "abbbbbba", "aaaaaaaa", "aaaaaaaa"},
      {"bbbbbbbb", "bbaaaabb", "aaaaaaaa", "aeeaaeea", "aaaaaaaa", "aabbbbaa", "aambbmaa", "aaaaaaaa"}
   };
   private static final int[][] FACE_COL = new int[][]{
      {-12682694, -14796260, -5177416, -1},
      {-14016998, -15594486, -57312, -1},
      {-3617576, -10854806, -8080, -1},
      {-15069152, -16120304, -2065409, -1},
      {-16336, -2068464, -12578816, -1},
      {-1519408, -14022126, -57280, -1}
   };
   private static final String[] KNOCK_SND = {
      "entity.zombie.attack_wooden_door", "entity.spider.step", "entity.wolf.growl", "entity.enderman.teleport", "block.fire.ambient", "entity.player.hurt"
   };
   private static final String[][] REV_SND = {
      {"entity.zombie_villager.cure", "block.slime_block.break"},
      {"entity.spider.death", "block.cobweb.break"},
      {"entity.wolf.howl", "entity.player.attack.sweep"},
      {"entity.enderman.scream", "block.end_portal.spawn"},
      {"entity.blaze.shoot", "item.firecharge.use"},
      {"entity.generic.drink", "entity.warden.heartbeat"}
   };
   private static final long[] FW =new long[]{120L, 450L, 800L, 1250L, 1750L, 2300L};

   private int miniW = 0;
   private int miniH = 0;
   private String from = null;
   private volatile boolean miniDone = false;

   /** Rendert denselben Reveal in ein kleines virtuelles Fenster (Hud-Mini), z. B. für Party-Drops. */
   public RevealScreen asMini(int virtualW, int virtualH, String from) {
      this.miniW = virtualW;
      this.miniH = virtualH;
      this.from = from;
      return this;
   }

   public boolean miniDone() {
      return this.miniDone;
   }

   public void renderMini(GuiGraphicsExtractor g) {
      if (!this.miniDone) {
         this.noMouse = true;
         try {
            this.extractRenderState(g);
         } finally {
            this.noMouse = false;
         }
         if (this.from != null && !this.miniDone) {
            this.text(g, Theme.tr("Party-Drop von ", "Party drop from ") + this.from, this.miniW / 2.0F, 8.0F, 1.0F, -10696449);
         }
      }
   }

   private void finishMini() {
      if (!this.miniDone) {
         this.miniDone = true;
         if (this.floor == 0) {
            Drops.spinFinished(this.name);
         }
      }
   }

   public RevealScreen count(int n, boolean first) {
      this.countLine = first
         ? Theme.tr("§6§lERSTER DROP!", "§6§lFIRST DROP!")
         : (n > 1 ? Theme.tr("§7Dein §f", "§7Your §f") + n + Theme.tr(". Drop davon", ". drop of this") : null);
      return this;
   }

   public RevealScreen(SlayerType type, String name, String id, int rank) {
      this(type, name, id, rank, 0, false, Double.NaN);
   }

   /** Dungeon: der Drop liegt erst in der Kiste, ins Inventar kommt er nach dem Kauf. */
   private String chest;
   private double chestCost;

   public static RevealScreen dungeon(int floor, boolean master, String name, String id, int rank, double price, String chest, double cost) {
      RevealScreen r = dungeon(floor, master, name, id, rank, price);
      r.chest = chest;
      r.chestCost = cost;
      return r;
   }

   /** Dungeon-Reveal: gleiche Kinoszene, aber Floor-Boss, Floor-Look und Floor-Effekte (F1 Bonzo … F7 Necron). */
   public static RevealScreen dungeon(int floor, boolean master, String name, String id, int rank, double price) {
      return new RevealScreen(null, name, id, rank, Math.max(1, Math.min(7, floor)), master, price);
   }

   private RevealScreen(SlayerType type, String name, String id, int rank, int floor, boolean master, double knownPrice) {
      super(Component.literal("SkyNet Reveal"));
      this.floor = floor;
      this.master = master;
      this.type = type == null ? SlayerType.REVENANT : type;
      this.name = name == null ? "?" : name;
      this.id = id;
      this.rank = rank;
      try {
         this.item3d = Item3D.of(id, this.name); // früh laden, damit beim Aufdecken sofort der 3D-Körper da ist
      } catch (Throwable ignored) {
      }
      this.golden = rank >= 5;

      this.kind = floor > 0 ? FLOOR_KIND[floor] : switch (this.type) {
         case REVENANT -> 0;
         case TARANTULA -> 1;
         case SVEN -> 2;
         case VOIDGLOOM -> 3;
         case INFERNO -> 4;
         default -> 5;
      };
      this.lk = floor > 0 ? FLOOR_LOOKS[floor] : LOOKS[this.kind];
      this.bossKind = floor > 0 ? 10 + floor : this.kind;
      this.col = this.golden ? -11702 : SkyItems.rankColor(rank);
      double pr = Double.NaN;

      try {
         pr = floor > 0 && !Double.isNaN(knownPrice) ? knownPrice : SkyItems.price(this.name, id);
      } catch (Exception var22) {
      }

      this.price = pr;
      this.clean = Theme.clean(this.name);
      this.neo = floor == 0;
      if (this.neo) {
         // Slayer-Ablauf (5.0.62): Arena -> Boss -> Hinweise (Slayer, Sterne, Wert) -> Upgrade-Ladung (Bait) -> Boss zerbirst -> 3D-Item
         this.tSum = 2300L;
         long c0 = this.tSum + 1000L;
         int ns = Math.max(1, Math.min(4, this.rank));
         this.starAt = new long[ns];

         for (int i = 0; i < ns; i++) {
            this.starAt[i] = c0 + 950L + i * 560L;
         }

         this.tVal = this.starAt[ns - 1] + 700L;
         this.tCharge = this.tVal + 150L;
         this.chargeTo = this.golden ? 1.0F : 0.62F + 0.33F * Math.min(4, this.rank) / 4.0F + rnd((int)(this.born & 65535L)) * 0.04F;
         this.tVerdict = this.tCharge + (long)(1700.0F * this.chargeTo);
         this.tAct = this.tVerdict + (this.golden ? 1500L : 750L);
         this.tDark = this.tAct;
         this.chains = new long[0];
         this.tOpen = this.tAct;
         this.tName = this.tOpen + 800L;
         long nd = Math.min(2700L, 450L + this.clean.length() * 105L);
         this.tRev = this.tOpen + 150L;
         this.tFlip = this.tRev - 430L;
         this.tCol = this.tName + nd + (this.golden ? 3200L : 2500L);
         this.tLand = this.tCol + 1300L;
         this.tOut = this.tLand + 1200L;
         this.tEnd = this.tOut + 650L;
         this.knocks = new long[0];
         this.tierAt = new long[this.golden ? ns + 1 : ns];
         System.arraycopy(this.starAt, 0, this.tierAt, 0, ns);
         if (this.golden) {
            this.tierAt[ns] = this.tVerdict;
         }

         this.tFlickA = this.tOpen;
         this.tFlickB = this.tOpen;
      } else {
      this.starAt = new long[0];
      this.tVal = this.tCharge = this.tVerdict = 0L;
      this.chargeTo = 0.0F;
      this.tSum = 2600L;
      if (this.golden) {
         this.tDark = 4900L;
         this.tAct = 6700L;
         this.chains = new long[]{this.tSum + 900L, this.tSum + 1500L, this.tSum + 2100L};
      } else {
         this.tDark = 5000L;
         this.tAct = 5000L;
         this.chains = new long[0];
      }

      this.tOpen = floor > 0 ? this.tAct + ACT_MS : this.tAct;

      this.tName = this.tOpen + 800L;
      long nameDur = Math.min(2700L, 450L + this.clean.length() * 105L);
      // Der Drop fliegt als 3D-Item aus der Boss-Aktion, gleich wie bei Slayer
      this.tRev = this.tOpen + 150L;
      this.tFlip = this.tRev - 430L;
      this.tCol = this.tName + nameDur + (this.golden ? 3200L : 2500L);
      this.tLand = this.tCol + 1300L;
      this.tOut = this.tLand + 1200L;
      this.tEnd = this.tOut + 650L;
      ArrayList<Long> kn = new ArrayList<>();
      long kEnd = (this.golden ? this.tDark : this.tAct) - 140L;
      double iv = 480.0;

      for (double m = this.tSum + 520L; m < kEnd; m += iv) {
         kn.add((long)m);
         iv = Math.max(85.0, iv * 0.83);
      }

      this.knocks = new long[kn.size()];

      for (int i = 0; i < this.knocks.length; i++) {
         this.knocks[i] = kn.get(i);
      }

      int nt = this.golden ? 5 : 4;
      this.tierAt = new long[nt];
      if (this.golden) {
         this.tierAt[0] = this.tSum + 350L;
         this.tierAt[1] = this.chains[0];
         this.tierAt[2] = this.chains[1];
         this.tierAt[3] = this.chains[2];
         this.tierAt[4] = this.tOpen - 320L;
      } else {
         this.tierAt[0] = this.tSum + 350L;
         this.tierAt[1] = this.tSum + 560L;
         this.tierAt[2] = this.tSum + 740L;
         this.tierAt[3] = this.tSum + 900L;
      }

      this.tFlickA = this.tierAt[3] + 320L;
      this.tFlickB = this.golden ? this.tierAt[4] : this.tAct - 260L;
      }
      Random r = new Random(this.kind * 7919L + 17L);

      for (int i = 0; i < 64; i++) {
         this.pz[i] = 3.0F + i * 0.8125F + r.nextFloat() * 0.7F;
         float side = i % 2 == 0 ? -1.0F : 1.0F;
         float minX = this.kind == 3 ? 4.5F : 2.4F;
         this.px[i] = side * (minX + r.nextFloat() * (this.kind == 3 ? 11 : 9));
         this.ph[i] = 0.7F + r.nextFloat() * 0.7F;
         this.pv[i] = r.nextInt(4);
         if (Math.abs(this.pz[i] - 24.0F) < 6.5F && Math.abs(this.px[i]) < 5.0F) {
            this.px[i] = side * (5.0F + r.nextFloat() * 4.0F);
         }
      }

      this.stage = this.neo ? StageGui.of(this.kind, this.golden) : StageGui.ofFloor(floor, this.golden);
      if (this.stage != null) {
         for (int i = 0; i < 64; i++) {
            // Platz für das, was um den Altar lebt
            if (Math.abs(this.pz[i] - 24.0F) < 7.5F && Math.abs(this.px[i]) < 6.5F) {
               this.px[i] = Math.signum(this.px[i]) * (6.5F + 3.0F * r.nextFloat());
            }
         }
      }

      for (int v = 0; v < 4; v++) {
         RevealArt.sprite(this.kind, v);
      }

      this.bossM = Voxel.boss(this.bossKind, this.golden);
      this.chestM = Voxel.chest(false);
      this.chestG = this.golden ? Voxel.chest(true) : this.chestM;
      this.altarM = Voxel.altar(this.kind, this.lk.altar);
      this.splM = Voxel.bits("spl" + (this.golden ? "g" : ""), 30, 1.2F, 0.8F, 3.5F, false, this.golden ? -2844124 : -9748705, this.golden ? -8080 : -6381394);
      this.orbM = Voxel.bits("orb", 8, 3.0F, 3.0F, 3.0F, true, -1, -1);
      int[][] dc = new int[][]{
         {-2568008, -10590110}, {-1515312, -12965344}, {-1511169, -7824982}, {-15069148, -12967856}, {-38374, -20416}, {-10493744, -49056}
      };
      this.decoM = Voxel.bits("deco" + this.kind, 16, 3.0F, 2.5F, 3.0F, this.kind >= 4, dc[this.kind][0], dc[this.kind][1]);

      for (int i = 0; i < 16; i++) {
         Voxel.Part p = this.decoM.parts.get(i);
         double an = i * 2.4 + rnd(i + 18000);
         float R = 2.5F + 1.1F * rnd(i + 18001);
         p.ox = (float)Math.cos(an) * R * 16.0F;
         p.oz = (float)Math.sin(an) * R * 16.0F;
         p.oy = 1.1F;
         p.ry = rnd(i + 18002) * 6.0F;
         p.rz = (rnd(i + 18003) - 0.5F) * 0.6F;
      }

      this.pillarM = Voxel.pillar(this.kind, this.lk.stone);

      for (int i = 0; i < 160; i++) {
         this.qx[i] = (r.nextFloat() - 0.5F) * 26.0F;
         this.qy[i] = r.nextFloat() * 5.0F;
         this.qz[i] = r.nextFloat() * 40.0F;
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         List<ItemStack> inv = mc.player.getInventory().getNonEquipmentItems();

         for (int i = 0; i < 36 && i < inv.size(); i++) {
            this.before[i] = inv.get(i).isEmpty() ? null : stackName(inv.get(i));
         }
      }
   }

   public static Screen test(SlayerType t, int rank, int phase) {
      SlayerType.DropInfo best = null;

      for (SlayerType.DropInfo d : t.allDrops()) {
         // Item mit genau diesem Rang (sonst das nächstliegende), damit die Testanimation nie eine falsche Seltenheit zeigt
         if (best == null || Math.abs(d.rank() - rank) < Math.abs(best.rank() - rank)) {
            best = d;
         }
      }

      RevealScreen s = new RevealScreen(t, best == null ? "Test" : best.name(), best == null ? "" : SkyItems.idOf(best), best == null ? rank : best.rank());

      long at = switch (phase) {
         case 0 -> 1450L - 500L;
         case 1 -> s.tSum + 400L;
         case 2 -> s.tDark + 200L;
         case 3 -> s.tName - 300L;
         case 4 -> s.tRev;
         default -> s.tCol + 600L;
      };
      s.skipMs = at;
      s.last = at - 1L;
      return s;
   }

   private long el() {
      return (System.nanoTime() - this.born) / 1000000L + this.skipMs;
   }

   static float clamp(float v) {
      return v < 0.0F ? 0.0F : (v > 1.0F ? 1.0F : v);
   }

   static float easeOut(float t) {
      return 1.0F - (float)Math.pow(1.0F - t, 3.0);
   }

   private static float easeIn(float t) {
      return t * t * t;
   }

   private static float easeInOut(float t) {
      return t < 0.5F ? 4.0F * t * t * t : 1.0F - (float)Math.pow(-2.0F * t + 2.0F, 3.0) / 2.0F;
   }

   static float easeOutBack(float t) {
      float c1 = 1.70158F;
      float c3 = c1 + 1.0F;
      return 1.0F + c3 * (float)Math.pow(t - 1.0F, 3.0) + c1 * (float)Math.pow(t - 1.0F, 2.0);
   }

   static float rnd(int i) {
      int x = i * -1640531535;
      x ^= x >>> 15;
      x *= -2048144777;
      x ^= x >>> 13;
      x *= -1028477387;
      x ^= x >>> 16;
      return (x & 16777215) / 1.6777216E7F;
   }

   static int a(int c, float alpha) {
      return Theme.alpha(c, (int)(255.0F * clamp(alpha)));
   }

   static int a(int c, int alpha) {
      return Theme.alpha(c, alpha);
   }

   static int mix(int c1, int c2, float k) {
      k = clamp(k);
      int r = (int)((c1 >> 16 & 0xFF) * (1.0F - k) + (c2 >> 16 & 0xFF) * k);
      int g = (int)((c1 >> 8 & 0xFF) * (1.0F - k) + (c2 >> 8 & 0xFF) * k);
      int b = (int)((c1 & 0xFF) * (1.0F - k) + (c2 & 0xFF) * k);
      return 0xFF000000 | r << 16 | g << 8 | b;
   }

   private static int shade(int c, float k) {
      int r = Math.min(255, (int)((c >> 16 & 0xFF) * k));
      int g = Math.min(255, (int)((c >> 8 & 0xFF) * k));
      int b = Math.min(255, (int)((c & 0xFF) * k));
      return c & 0xFF000000 | r << 16 | g << 8 | b;
   }

   private static void snd(String sid, float pitch, float vol) {
      try {
         SoundEvent s = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(sid));
         Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.core.Holder.direct(s), pitch, vol));
      } catch (Exception var4) {
      }
   }

   private boolean crossed(long t, long mark) {
      return this.last < mark && t >= mark;
   }

   private static String stackName(ItemStack st) {
      return Theme.clean(st.getHoverName().getString()).toLowerCase(Locale.ROOT);
   }

   static void line(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float wd, int c) {
      float dx = x1 - x0;
      float dy = y1 - y0;
      float len = (float)Math.sqrt(dx * dx + dy * dy);
      if (!(len < 0.5F) && c >>> 24 >= 3) {
         g.pose().pushMatrix();
         g.pose().translate(x0, y0);
         g.pose().rotate((float)Math.atan2(dy, dx));
         g.pose().translate(0.0F, -wd / 2.0F);
         g.pose().scale(1.0F, Math.max(0.5F, wd));
         g.fill(0, 0, Math.round(len), 1, c);
         g.pose().popMatrix();
      }
   }

   static void poly(GuiGraphicsExtractor g, int c, float... p) {
      int n = p.length / 2;
      float minY = Float.MAX_VALUE;
      float maxY = -Float.MAX_VALUE;

      for (int i = 0; i < n; i++) {
         minY = Math.min(minY, p[2 * i + 1]);
         maxY = Math.max(maxY, p[2 * i + 1]);
      }

      int y0 = (int)Math.floor(minY);
      int y1 = (int)Math.ceil(maxY);
      int step = Math.max(1, (y1 - y0) / 36);

      for (int y = y0; y < y1; y += step) {
         float yc = y + step * 0.5F;
         float lo = Float.MAX_VALUE;
         float hi = -Float.MAX_VALUE;

         for (int i = 0; i < n; i++) {
            float ax = p[2 * i];
            float ay = p[2 * i + 1];
            float bx = p[(2 * i + 2) % (2 * n)];
            float by = p[(2 * i + 3) % (2 * n)];
            if (ay <= yc && by > yc || by <= yc && ay > yc) {
               float x = ax + (yc - ay) / (by - ay) * (bx - ax);
               lo = Math.min(lo, x);
               hi = Math.max(hi, x);
            }
         }

         if (hi > lo) {
            Boxes.add(Math.round(lo), y, Math.round(hi), y + step, c);
         }
      }
      Boxes.flush(g);
   }

   static void ellipse(GuiGraphicsExtractor g, float cx, float cy, float rx, float ry, int c) {
      if (!(rx < 0.6F) && !(ry < 0.6F)) {
         int step = Math.max(1, (int)(ry / 14.0F));

         for (int y = (int)(-ry); y < ry; y += step) {
            float yc = (y + step * 0.5F) / ry;
            float hw = rx * (float)Math.sqrt(Math.max(0.0F, 1.0F - yc * yc));
            if (hw >= 0.5F) {
               Boxes.add(Math.round(cx - hw), Math.round(cy + y), Math.round(cx + hw), Math.round(cy + y) + step, c);
            }
         }
      } else {
         Boxes.add(Math.round(cx), Math.round(cy), Math.round(cx) + 1, Math.round(cy) + 1, c);
      }
      Boxes.flush(g);
   }

   static void disc(GuiGraphicsExtractor g, float cx, float cy, float r, int c) {
      ellipse(g, cx, cy, r, r, c);
   }

   private static Identifier glowTex() {
      if (glowId == null && !glowFailed) {
         try {
            int n = 64;
            NativeImage img = new NativeImage(n, n, true);

            for (int y = 0; y < n; y++) {
               for (int x = 0; x < n; x++) {
                  float dx = (x + 0.5F - n / 2.0F) / (n / 2.0F);
                  float dy = (y + 0.5F - n / 2.0F) / (n / 2.0F);
                  float d = (float)Math.sqrt(dx * dx + dy * dy);
                  float al = d >= 1.0F ? 0.0F : (1.0F - d) * (1.0F - d);
                  img.setPixel(x, y, (int)(al * 255.0F) << 24 | 16777215);
               }
            }

            Identifier id = Identifier.fromNamespaceAndPath("skynet", "fx/glow");
            net.skynet.compat.Tex.register(id, () -> "skynet glow", img);
            glowId = id;
         } catch (Throwable e) {
            glowFailed = true;
         }

         return glowId;
      } else {
         return glowId;
      }
   }

   static void glow2(GuiGraphicsExtractor g, float cx, float cy, float rx, float ry, int c, int alpha) {
      if (!(rx < 1.0F) && !(ry < 1.0F) && alpha >= 3) {
         Identifier id = glowTex();
         if (id == null) {
            ellipse(g, cx, cy, rx * 0.6F, ry * 0.6F, a(c, alpha / 3));
         } else {
            g.pose().pushMatrix();
            g.pose().translate(cx - rx, cy - ry);
            g.pose().scale(rx / 32.0F, ry / 32.0F);
            g.blit(GuiPipeline.TEXTURED, id, 0, 0, 0.0F, 0.0F, 64, 64, 64, 64, 64, 64, a(c, Math.min(255, alpha)));
            g.pose().popMatrix();
         }
      }
   }

   static void glow(GuiGraphicsExtractor g, float cx, float cy, float r, int c, int alpha) {
      glow2(g, cx, cy, r, r, c, (int)(alpha * 1.3F));
   }

   static void ring(GuiGraphicsExtractor g, float cx, float cy, float rx, float ry, float wd, int c) {
      int n = Math.max(12, Math.min(48, (int)(Math.max(rx, ry) / 3.0F)));
      float lx = cx + rx;
      float ly = cy;

      for (int i = 1; i <= n; i++) {
         double an = i * Math.PI * 2.0 / n;
         float x = cx + rx * (float)Math.cos(an);
         float y = cy + ry * (float)Math.sin(an);
         line(g, lx, ly, x, y, wd, c);
         lx = x;
         ly = y;
      }
   }

   static void star(GuiGraphicsExtractor g, float x, float y, float s, int c) {
      int xi = Math.round(x);
      int yi = Math.round(y);
      int si = Math.max(1, Math.round(s));
      g.fill(xi - si, yi, xi + si + 1, yi + 1, c);
      g.fill(xi, yi - si, xi + 1, yi + si + 1, c);
      g.fill(xi - 1, yi - 1, xi + 2, yi + 2, a(-1, c >>> 24));
   }

   private void text(GuiGraphicsExtractor g, String s, float cx, float y, float scale, int c) {
      if (c >>> 24 >= 8) {
         g.pose().pushMatrix();
         g.pose().translate(cx - this.font.width(s) * scale / 2.0F, y);
         g.pose().scale(scale, scale);
         g.text(this.font, s, 0, 0, c, true);
         g.pose().popMatrix();
      }
   }

   private void item(GuiGraphicsExtractor g, float cx, float cy, float size, float sx) {
      g.pose().pushMatrix();
      g.pose().translate(cx, cy);
      g.pose().scale(Math.max(0.06F, Math.abs(sx)), 1.0F);
      int s = Math.max(8, Math.round(size));
      ItemTex.draw(g, this.id, this.name, -s / 2, -s / 2, s, this.col);
      g.pose().popMatrix();
   }

   private void toCam(float x, float y, float z, float[] o) {
      float rz = z - 24.0F;
      o[0] = x * this.cosY - rz * this.sinY - this.camX;
      o[1] = y - this.camY;
      o[2] = x * this.sinY + rz * this.cosY + 24.0F - this.camZ;
   }

   private boolean proj(float x, float y, float z) {
      this.toCam(x, y, z, this.tc);
      if (this.tc[2] < 0.35F) {
         return false;
      }

      this.PS = this.fS / this.tc[2];
      this.PX = this.cxS + this.tc[0] * this.PS;
      this.PY = this.horS - this.tc[1] * this.PS;
      return true;
   }

   private float fogK(float z) {
      return clamp((z - this.camZ - 4.0F) / 36.0F);
   }

   private void camera(long t, int w, int h) {
      this.cxS = w / 2.0F;
      this.horS = h * 0.42F;
      this.fS = h * 0.95F;
      float fly = easeInOut(clamp((float)(t - 650L) / (float)(this.tSum - 650L)));
      float push = easeOut(clamp((float)(t - this.tSum) / (float)(this.tOpen - this.tSum)));
      float sp = this.summon(t);
      this.camZ = fly * 15.0F + push * 2.2F;
      this.camX = (float)Math.sin(t / 1300.0) * 0.45F * (1.0F - push);
      this.camY = 1.7F + (float)Math.sin(t / 700.0) * 0.05F + push * 0.25F;
      float yaw = 0.5F * (float)Math.sin(sp * Math.PI) + (t > this.tOpen ? 0.06F * (float)Math.sin((t - this.tOpen) / 1400.0) : 0.0F);
      this.cosY = (float)Math.cos(yaw);
      this.sinY = (float)Math.sin(yaw);
   }

   private float summon(long t) {
      return clamp((float)(t - this.tSum) / (float)(this.tOpen - this.tSum));
   }

   private float knock(long t) {
      float k = 0.0F;

      for (long m : this.knocks) {
         float d = (float)(t - m) / 140.0F;
         if (d >= 0.0F && d < 1.0F) {
            k = Math.max(k, 1.0F - d);
         }
      }

      for (long m : this.chains) {
         float d = (float)(t - m) / 260.0F;
         if (d >= 0.0F && d < 1.0F) {
            k = Math.max(k, 1.4F * (1.0F - d));
         }
      }

      if (this.neo) {
         for (long m : this.tierAt) {
            float d = (float)(t - m) / 300.0F;
            if (d >= 0.0F && d < 1.0F) {
               k = Math.max(k, 1.0F - d);
            }
         }

         float d = (float)(t - this.tVerdict) / 400.0F;
         if (d >= 0.0F && d < 1.0F) {
            k = Math.max(k, 1.3F * (1.0F - d));
         }
      }

      return k;
   }

   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
   }

   /** 26.4: Mini-Ansicht ohne Maus (früher mx/my = -1). */
   private boolean noMouse;

   public void extractRenderState(GuiGraphicsExtractor g) { int mx = this.noMouse ? -1 : g.mouseX(); int my = this.noMouse ? -1 : g.mouseY(); float pt = g.partialTicks();
      long p0 = System.nanoTime();

      try {
         this.render(g);
      } finally {
         long d = System.nanoTime() - p0;
         this.perfSum += d;
         this.perfN++;
         this.perfMax = Math.max(this.perfMax, d);
      }
   }

   private void render(GuiGraphicsExtractor g) {
      int w = this.miniW > 0 ? this.miniW : g.guiWidth();
      int h = this.miniW > 0 ? this.miniH : g.guiHeight();
      if (this.miniW == 0) {
         net.skynet.common.Clip.draw();
      }
      long t = this.el();
      if (this.miniW == 0 && t >= this.tCol + (this.skipped ? 90L : 0L)) {
         net.skynet.common.Clip.end(true); // Schlussbild ist das Item mit Name und Preis, nicht das Inventar
      }
      if (t >= this.tEnd) {
         if (!this.closing) {
            this.closing = true;
            if (this.miniW > 0) {
               this.finishMini();
            } else {
               Minecraft.getInstance().execute(this::onClose);
            }
         }
      } else {
         this.events(t);
         this.camera(t, w, h);
         float sp = this.summon(t);
         float shake = sp * sp * (this.golden ? 2.5F : 1.8F) + this.knock(t) * (this.golden ? 3.5F : 2.5F);
         if (t >= this.tSum && t < this.tSum + 450L) {
            shake += 10.0F * (1.0F - (float)(t - this.tSum) / 450.0F);
         }

         if (t >= this.tOpen && t < this.tOpen + 500L) {
            shake += 8.0F * (1.0F - (float)(t - this.tOpen) / 500.0F);
         }

         if (t >= this.tFlip - 500L && t < this.tFlip) {
            shake += 2.5F * (float)(t - (this.tFlip - 500L)) / 500.0F;
         }

         if (t >= this.tRev && t < this.tRev + 600L) {
            shake += 9.0F * (1.0F - (float)(t - this.tRev) / 600.0F);
         }

         for (long m : this.tierAt) {
            if (t >= m && t < m + 220L) {
               shake += 4.5F * (1.0F - (float)(t - m) / 220.0F);
            }
         }

         if (this.golden && t >= this.tDark && t < this.tAct) {
            shake = 1.5F * this.beat(t);
         }

         if (t >= this.tFlickA && t < this.tFlickB && this.flickOn(t)) {
            shake += 1.2F;
         }

         if (this.landed && t - this.landAt < 250L) {
            shake += 2.5F * (1.0F - (float)(t - this.landAt) / 250.0F);
         }

         if (this.floor == 6) {
            shake += this.stomp(t) * 6.0F;
         }

         if (this.neo && t >= this.tCharge && t < this.tVerdict) {
            shake += 2.2F * easeIn(clamp((float)(t - this.tCharge) / (float)Math.max(1L, this.tVerdict - this.tCharge)));
         }

         if (t >= this.tCol + 400L) {
            shake *= 0.3F;
         }

         int fr = (int)(t / 16L);
         float ox = (rnd(fr) - 0.5F) * 2.0F * shake;
         float oy = (rnd(fr + 999) - 0.5F) * 2.0F * shake;
         this.proj(0.0F, 2.2F, 24.0F);
         this.icx = this.PX;
         this.icy = Math.max(h * 0.22F, Math.min(h * 0.5F, this.PY));
         this.cardGeom(w, h);
         if (t < this.tOut) {
            g.pose().pushMatrix();
            float zoom = t < 650L ? 1.25F - 0.25F * easeOut((float)t / 650.0F) : 1.0F;
            if (t >= this.tSum && t < this.tSum + 350L) {
               zoom *= 1.0F + 0.05F * (1.0F - (float)(t - this.tSum) / 350.0F);
            }

            if (t >= this.tOpen && t < this.tOpen + 450L) {
               zoom *= 1.0F + 0.07F * (1.0F - (float)(t - this.tOpen) / 450.0F);
            }

            if (t >= this.tRev && t < this.tRev + 450L) {
               zoom *= 1.0F + 0.09F * (1.0F - (float)(t - this.tRev) / 450.0F);
            }

            // beim Wackeln nie am Bildrand vorbeischauen
            zoom = Math.max(zoom, 1.0F + 2.0F * shake / h);
            g.pose().translate(w / 2.0F + ox, h / 2.0F + oy);
            g.pose().scale(zoom, zoom);
            g.pose().translate(-w / 2.0F, -h / 2.0F);
            this.scene(g, w, h, t, sp);
            if (this.floor == 0) {
               SlayerFx.world(g, this.stage != null, this.kind, w, h, t, this.icx, this.icy, sp, t - this.tOpen, this.knock(t), this.knockN(t));
            }

            if (!this.neo && t >= 1450L && t < this.tSum + 50L) {
               this.meteor(g, w, h, t);
            }

            g.pose().popMatrix();
            if (!this.neo && this.golden && t >= this.tDark && t < this.tAct + 80L) {
               this.darkPhase(g, w, h, t);

               for (int i = 0; i < this.eyeN; i++) {
                  glow(g, this.eyeBuf[i * 3], this.eyeBuf[i * 3 + 1], this.eyeBuf[i * 3 + 2] * 3.0F * (0.7F + 0.3F * this.beat(t)), this.eyeCol(), 230);
               }
            }

            if (!this.neo && t >= this.tierAt[0] && t < this.tOpen + 500L) {
               this.tierLabel(g, w, h, t);
            }

            if (this.neo && t >= this.tSum && t < this.tOpen + 400L) {
               this.clues(g, w, h, t);
            }

            float lb = clamp((float)(t - 650L) / 500.0F) * (1.0F - clamp((float)(t - this.tOpen) / 400.0F));
            if (lb > 0.0F) {
               int bh2 = (int)(h * 0.085F * easeInOut(lb));
               g.fill(0, 0, w, bh2, -16777216);
               g.fill(0, h - bh2, w, h, -16777216);
            }

            if (t < 650L) {
               this.iris(g, w, h, t);
            }

            if (t >= 650L && t < 2350L) {
               this.titleCard(g, w, h, t);
            }

            if (t >= this.tOpen) {
               g.fill(0, 0, w, h, a(-16579834, 0.42F * easeOut(clamp((float)(t - this.tOpen - 200L) / 600.0F))));
            }

            if (t >= this.tCol) {
               g.fill(0, 0, w, h, a(-16448248, 232.0F * easeOut(clamp((float)(t - this.tCol) / 500.0F)) / 255.0F));
            }

            if (t >= this.tRev && t < this.tCol + 420L) {
               this.revealFx(g, w, h, t);
               this.fireworks(g, w, h, t);
               long rv = t - this.tRev;
               if (this.stage != null && rv < 2000L) {
                  if (this.stage.room != null) {
                     this.stage.room.burstBuild(rv / 1000.0F, this.cardX, this.cardY, h);
                  } else {
                     this.stage.scene.burstBuild(rv / 1000.0F, this.cardX, this.cardY, h);
                  }
                  this.stage.draw(g, true, -2.0F);
               }
               if (this.floor == 0) {
                  SlayerFx.reveal(g, this.stage != null, this.kind, this.golden, w, h, t, this.cardX, this.cardY, t - this.tRev);
               }
            }

            g.pose().pushMatrix();
            g.pose().translate(ox * 0.5F, oy * 0.5F);
            if (t >= this.tOpen && t < this.tCol + 420L) {
               this.hero(g, w, h, t);
            }

            if (t >= this.tOpen + 450L && t < this.tCol + 420L) {
               this.banner(g, w, h, t);
            }

            if (t >= this.tName && t < this.tCol + 420L) {
               this.letters(g, w, h, t);
            }

            if (t >= this.tRev && t < this.tCol + 420L) {
               this.price(g, w, h, t);
            }

            g.pose().popMatrix();
            this.flashes(g, w, h, t);
         } else {
            float f = clamp((float)(t - this.tOut) / (float)(this.tEnd - this.tOut));
            g.fill(0, 0, w, h, a(-16448248, 232.0F * (1.0F - f) / 255.0F));
         }

         if (t >= this.tCol) {
            this.collect(g, w, h, t);
         }

         String hint = t < this.tCol ? net.skynet.common.Theme.tr("R: weiter", "R: skip") : net.skynet.common.Theme.tr("R: schließen", "R: close");
         g.text(this.font, hint, w - this.font.width(hint) - 6, h - 12, -2130706433, false);
         this.last = t;
      }
   }

   private void events(long t) {
      if (this.floor > 0) {
         this.floorSounds(t);
      }

      if (this.last < 0L) {
         snd("block.beacon.activate", 1.4F, 0.7F);
         snd("entity.illusioner.mirror_move", 0.7F, 0.8F);
      }

      if (this.crossed(t, 650L)) {
         switch (this.kind) {
            case 0:
               snd("block.bell.use", 0.5F, 0.9F);
               snd("entity.zombie.ambient", 0.6F, 0.7F);
               break;
            case 1:
               snd("entity.spider.ambient", 0.6F, 0.9F);
               break;
            case 2:
               snd("entity.wolf.howl", 0.9F, 0.8F);
               break;
            case 3:
               snd("entity.enderman.stare", 0.8F, 0.6F);
               break;
            case 4:
               snd("entity.blaze.ambient", 0.6F, 0.8F);
               snd("block.fire.ambient", 0.8F, 1.0F);
               break;
            default:
               snd("block.respawn_anchor.charge", 0.6F, 0.7F);
         }
      }

      if (this.crossed(t, 1850L)) {
         switch (this.kind) {
            case 0:
               snd("block.bell.use", 0.5F, 0.6F);
               break;
            case 1:
               snd("entity.spider.step", 0.5F, 0.8F);
               break;
            case 2:
               snd("entity.wolf.howl", 0.75F, 0.6F);
               break;
            case 3:
               snd("entity.enderman.ambient", 0.6F, 0.6F);
               break;
            case 4:
               snd("block.lava.pop", 0.7F, 1.0F);
               break;
            default:
               snd("block.amethyst_block.resonate", 0.6F, 0.9F);
         }
      }

      if (!this.neo && this.crossed(t, 1450L)) {
         snd("entity.firework_rocket.launch", 0.6F, 0.9F);
         snd("entity.phantom.swoop", 0.9F, 0.6F);
      }

      for (float u : this.neo ? new float[0] : this.upgrades()) {
         if (this.crossed(t, 1450L + (long)(u * (float)(this.tSum - 1450L)))) {
            snd("block.amethyst_block.break", 1.5F, 1.0F);
            snd("entity.player.levelup", 1.8F, 0.6F);
            if (this.golden && u > 0.5F) {
               snd("ui.toast.challenge_complete", 1.4F, 0.6F);
            }
         }
      }

      if (this.crossed(t, this.tSum)) {
         snd("entity.generic.explode", 0.7F, 0.7F);
         snd("block.anvil.land", 0.6F, 0.6F);
      }

      for (long m : this.knocks) {
         if (this.crossed(t, m)) {
            snd("entity.zombie.attack_wooden_door", 1.2F + this.summon(m) * 0.6F, 0.3F);
            snd("block.chest.close", 0.6F + this.summon(m), 0.25F);
            if (this.floor == 0) {
               snd(KNOCK_SND[this.kind], 0.8F + this.summon(m) * 0.5F, 0.45F);
            }
         }
      }

      if (this.floor == 0 && this.crossed(t, this.tRev)) {
         for (String s : REV_SND[this.kind]) {
            snd(s, 0.9F, 0.9F);
         }
      }

      for (long m : this.chains) {
         if (this.crossed(t, m)) {
            snd("block.chain.break", 0.7F, 1.0F);
            snd("item.shield.break", 1.1F, 0.8F);
            snd("block.anvil.land", 1.6F, 0.4F);
         }
      }

      if (this.crossed(t, this.tOpen)) {
         snd("entity.wither.death", 1.6F, 0.5F);
         snd("item.totem.use", 1.3F, 0.7F);
         snd("block.beacon.activate", 1.6F, 1.0F);
         snd("entity.generic.explode", 1.4F, 0.4F);
         if (this.golden) {
            snd("entity.lightning_bolt.thunder", 1.2F, 0.6F);
         }
      }

      if (this.crossed(t, this.tOpen + 150L)) {
         snd("item.trident.riptide_1", 1.4F, 0.6F);
      }

      if (this.crossed(t, this.tSum + 150L)) {
         snd("entity.warden.emerge", 1.2F, 0.9F);
         snd("entity.wither.spawn", 1.5F, 0.3F);
      }

      if (this.crossed(t, this.tSum + 1700L)) {
         switch (this.kind) {
            case 0:
               snd("entity.zombie.ambient", 0.5F, 1.0F);
               break;
            case 1:
               snd("entity.spider.ambient", 0.45F, 1.0F);
               break;
            case 2:
               snd("entity.wolf.growl", 0.5F, 1.0F);
               break;
            case 3:
               snd("entity.enderman.scream", 0.7F, 0.8F);
               break;
            case 4:
               snd("entity.blaze.ambient", 0.5F, 1.0F);
               break;
            default:
               snd("entity.evoker.prepare_summon", 0.6F, 0.9F);
         }
      }

      if (this.crossed(t, this.tOpen)) {
         snd("entity.wither.break_block", 0.7F, 0.7F);
         snd("block.glass.break", 0.5F, 1.0F);
      }

      if (this.crossed(t, this.tOpen + 500L)) {
         snd("entity.player.attack.crit", 0.8F, 1.0F);
         snd("block.anvil.place", 1.6F, 0.35F);
      }

      for (int i = 0; i < this.clean.length(); i++) {
         long st = this.letterAt(i);
         if (this.clean.charAt(i) != ' ' && this.crossed(t, st)) {
            snd("block.note_block.pling", Math.min(2.0F, 0.7F + i * 0.045F), 0.45F);
         }
      }

      if (this.crossed(t, this.tFlip - 650L)) {
         snd("entity.warden.sonic_charge", 1.5F, 0.35F);
      }

      if (t >= this.tFlickA && t < this.tFlickB && this.flickOn(t) && !this.flickOn(this.last)) {
         float f = (float)(t - this.tFlickA) / (float)(this.tFlickB - this.tFlickA);
         snd("block.amethyst_block.hit", 1.2F + f * 0.8F, 0.9F);
         snd("entity.firework_rocket.twinkle", 1.5F + f * 0.5F, 0.35F + f * 0.3F);
      }

      if (this.crossed(t, this.tFlickA)) {
         snd("block.beacon.ambient", 1.4F, 0.9F);
      }

      if (!this.golden && this.crossed(t, this.tFlickB)) {
         snd("block.fire.extinguish", 0.9F, 0.8F);
         snd("block.beacon.deactivate", 1.3F, 0.8F);
      }

      for (int i = 0; i < this.tierAt.length; i++) {
         if (this.crossed(t, this.tierAt[i])) {
            snd("block.respawn_anchor.charge", 0.7F + i * 0.18F, 0.8F);
            snd("entity.generic.explode", 1.4F + i * 0.1F, 0.25F);
            snd("entity.experience_orb.pickup", 0.7F + i * 0.25F, 0.9F);
            snd("block.amethyst_block.chime", 0.8F + i * 0.2F, 1.0F);
            if (i >= 3) {
               snd("entity.player.levelup", 0.8F + (i - 3) * 0.4F, 0.8F);
            }

            if (i == 4) {
               snd("ui.toast.challenge_complete", 0.9F, 1.0F);
               snd("item.trident.thunder", 1.2F, 0.5F);
            }
         }
      }

      for (long m : FW) {
         if (this.crossed(t, this.tRev + m)) {
            snd("entity.firework_rocket.blast", 0.9F + rnd((int)m) * 0.4F, 0.7F);
            snd("entity.firework_rocket.twinkle", 1.0F, 0.5F);
         }
      }

      if (this.crossed(t, this.tCol)) {
         snd("block.glass.break", 1.1F, 0.9F);
         snd("block.amethyst_cluster.break", 0.8F, 1.0F);
      }

      if (this.crossed(t, this.tFlip)) {
         snd("item.book.page_turn", 0.6F, 1.0F);
         snd("entity.illusioner.mirror_move", 1.2F, 0.8F);
      }

      if (this.crossed(t, this.tSum)) {
         snd("block.beacon.power_select", 0.7F, 0.9F);
         switch (this.kind) {
            case 0:
               snd("entity.zombie.break_wooden_door", 0.5F, 0.6F);
               break;
            case 1:
               snd("entity.spider.death", 0.5F, 0.6F);
               break;
            case 2:
               snd("entity.wolf.growl", 0.6F, 0.9F);
               break;
            case 3:
               snd("block.end_portal_frame.fill", 0.6F, 1.0F);
               break;
            case 4:
               snd("entity.blaze.shoot", 0.5F, 0.9F);
               break;
            default:
               snd("block.amethyst_block.resonate", 1.2F, 1.0F);
         }
      }

      long chimeEnd = this.golden ? this.tDark : this.tAct - 150L;

      for (long m = this.tSum; !this.neo && m < chimeEnd; m += this.golden ? 200L : 230L) {
         if (this.crossed(t, m)) {
            snd("block.note_block.chime", 0.5F + 1.5F * this.summon(m), 0.6F + 0.4F * this.summon(m));
         }
      }

      if (this.neo) {
         this.neoSounds(t);
      } else if (this.golden) {
         for (long b : new long[]{this.tDark + 250L, this.tDark + 900L, this.tDark + 1400L, this.tDark + 1720L}) {
            if (this.crossed(t, b)) {
               snd("entity.warden.heartbeat", 1.0F, 1.3F);
            }
         }

         if (this.crossed(t, this.tOpen - 520L)) {
            snd("block.respawn_anchor.charge", 1.2F, 1.0F);
         }
      }

      if (this.crossed(t, this.tRev)) {
         snd("entity.generic.explode", 1.3F, 0.5F);
         snd("ui.toast.challenge_complete", 1.0F, 0.9F);
         snd("entity.player.levelup", 0.8F, 1.0F);
         if (this.golden) {
            snd("entity.lightning_bolt.thunder", 1.1F, 0.7F);
            snd("entity.ender_dragon.growl", 1.3F, 0.45F);
            snd("block.end_portal.spawn", 1.2F, 0.6F);
         }
      }

      if (!this.golden) {
         for (long m : new long[]{this.tRev + 300L, this.tRev + 650L, this.tRev + 1100L}) {
            if (this.crossed(t, m)) {
               snd("entity.firework_rocket.twinkle", 1.0F, 0.8F);
            }
         }
      }

      if (this.golden) {
         for (long m : BOLTS) {
            if (m > 0L && this.crossed(t, this.tRev + m)) {
               snd("entity.lightning_bolt.thunder", 0.9F + rnd((int)m) * 0.4F, 0.5F);
            }
         }
      }

      if (this.crossed(t, this.tCol + 350L)) {
         snd("entity.player.attack.sweep", 1.4F, 0.8F);
      }
   }

   private void scene(GuiGraphicsExtractor g, int w, int h, long t, float sp) {
      int hor = (int)this.horS;
      RevealArt.Tex sk = RevealArt.sky(this.floor > 0 ? 20 + this.floor : this.kind, w, h, 24, hor, this.lk.skyTop, this.lk.skyBot, this.lk.far, this.lk.near);
      this.baked = sk != null;
      this.skyOff = Math.max(-24.0F, Math.min(24.0F, -(this.camX * 4.0F + this.camZ * 0.6F)));
      if (this.baked) {
         RevealArt.draw(g, sk, -24.0F + this.skyOff, 0.0F, w + 48, h, -1);
      } else {
         g.fillGradient(0, 0, w, hor + 1, this.lk.skyTop, this.lk.skyBot);
         g.fillGradient(0, hor, w, h, this.lk.far, this.lk.near);
      }

      if (this.stage == null || this.stage.room == null) {
         this.sky(g, w, h, t);
      }
      if (this.stage == null) {
         this.bossFace(g, w, h, t, sp);
      }
      if (this.stage == null || this.stage.room == null) {
         this.horizon(g, w, h, t);
      }
      if (this.stage == null) {
         this.ground(g, w, h, t);
      }
      g.fillGradient(0, hor - 26, w, hor, a(this.lk.fog, 0), a(this.lk.fog, 46));
      g.fillGradient(0, hor, w, hor + 46, a(this.lk.fog, 46), a(this.lk.fog, 0));
boolean altar = false;
if (this.stage != null) {
   boolean room = this.stage.room != null;
   if (room) {
      this.roomSet(t, sp);
      this.stage.room.build();
   } else {
      this.stageSet(t, sp);
      this.stage.scene.build();
   }
   float split = (room ? this.stage.room.s : this.stage.scene.s).depth(0.0F, 24.0F);
   this.stage.draw(g, true, split);
   this.altar(g, t, sp);
   altar = true;
   this.stage.draw(g, false, split);
}

for (int i = this.stage != null ? -1 : 63; i >= 0; i--) {
         if (!altar && this.pz[i] < 24.0F) {
            this.altar(g, t, sp);
            altar = true;
         }

         this.prop(g, w, i, t, sp);
      }

      if (!altar) {
         this.altar(g, t, sp);
      }

      this.particles(g, w, h, t);
      if (this.floor > 0) {
         if (this.stage != null) {
            this.roomFx(g, w, h, t);
         } else {
            this.floorFx(g, w, h, t);
            this.floorAct(g, w, h, t);
         }
      }

      if (t >= this.tOpen && t < this.tOpen + 1500L) {
         this.debris(g, t);
      }

      if (t >= this.tSum - 200L && t < this.tOpen + 400L) {
         this.summonFx(g, w, h, t, sp);
      }

      if (this.kind == 0) {
         this.groundFog(g, w, h, t);
      }

      if (this.golden && t >= this.tRev) {
         g.fillGradient(0, 0, w, h, a(-14288, 48), a(-14288, 8));
      }

      this.vignette(g, w, h);
   }

   /** 3D-Bossraum (F1–F7): Zeiten und Kamera übergeben. */
   private void roomSet(long t, float sp) {
      DungeonStage d = this.stage.room;
      d.T = t / 1000.0F;
      d.S = (t - this.fx0()) / 1000.0F;
      d.sp = sp;
      d.kn = t >= this.tAct ? 0.0F : this.knock(t);
      d.u = t < this.tAct ? -1.0F : this.actU(t);
      d.post = t >= this.tOpen ? (t - this.tOpen) / 1000.0F : -1.0F;
      d.master = this.master;
      if (this.floor == 5) {
         d.real = this.lividReal(t);
         d.lts = this.lividTs(t);
         for (int i = 0; i < 8; i++) {
            float at = lividGone(i, d.real);
            d.hit[i] = d.u >= at ? (d.u - at) * ACT_MS / 1000.0F : -1.0F;
         }
      }
      Stage s = d.s;
      s.camX = this.camX;
      s.camY = this.camY;
      s.camZ = this.camZ;
      s.cosY = this.cosY;
      s.sinY = this.sinY;
      s.cxS = this.cxS;
      s.horS = this.horS;
      s.fS = this.fS;
   }

   /** Was über dem Bossraum flach bleibt: Namensschild, POP!, Krits, Blitz am Drop, Master-Färbung. */
   private void roomFx(GuiGraphicsExtractor g, int w, int h, long t) {
      DungeonStage d = this.stage.room;
      this.eyeN = 0;
      for (int i = 0; i < d.eyes; i++) {
         if (this.proj(d.eye[i * 3], d.eye[i * 3 + 1], d.eye[i * 3 + 2])) {
            this.eyeBuf[this.eyeN * 3] = this.PX;
            this.eyeBuf[this.eyeN * 3 + 1] = this.PY;
            this.eyeBuf[this.eyeN * 3 + 2] = this.PS * 0.16F;
            this.eyeN++;
         }
      }

      float in = clamp((d.S - 0.9F) / 0.5F) * (1.0F - clamp((float)(t - this.tAct) / 300.0F));
      if (in > 0.0F && this.proj(0.0F, d.headY + 0.45F, 29.0F)) {
         String n = (this.master ? "﴾ Master " : "﴾ ") + BOSS_NAMES[this.floor] + " ﴿";
         float sc = Math.max(1.0F, h / 270.0F);
         // Decke des Bildes und Kinobalken nicht überschneiden
         float y = Math.max(h * 0.1F, this.PY - 9.0F * sc);
         float hw = this.font.width(n) * sc / 2.0F + 4.0F;
         g.fill((int)(this.PX - hw), (int)(y - 3.0F), (int)(this.PX + hw), (int)(y + 9.0F * sc + 2.0F), a(-16777216, 0.45F * in));
         this.text(g, n, this.PX, y, sc, a(-43691, in));
      }

      float u = d.u;
      if (this.floor == 5 && u >= 0.0F) {
         for (int hi = 0; hi < 4; hi++) {
            float dt = (u - LIVID_HIT[hi]) * ACT_MS / 1000.0F;
            for (int i = 0; i < 8 && dt >= 0.0F && dt < 0.8F; i++) {
               float[] p = this.lividPos(i, t);
               if (lividGone(i, d.real) == LIVID_HIT[hi] && this.proj(p[0], 1.3F, p[2])) {
                  float q = dt / 0.8F;
                  int dmg = 100000 + (int)(rnd(hi * 31 + i) * (hi == 3 ? 9000000 : 900000));
                  String txt = "✧" + String.format(Locale.ROOT, "%,d", dmg) + "✧";
                  this.text(g, txt, this.PX, this.PY - this.PS * (3.0F + 1.5F * q), Math.max(0.9F, this.PS / 14.0F) * (hi == 3 ? 1.5F : 1.0F), a(CRIT_C[(int)(dt * 10.0F) % 4], 1.0F - q * q));
               }
            }
         }
      }

      if (d.post >= 0.0F && d.post < 0.7F) {
         float[] s = this.dropSrc();
         if (this.proj(s[0], s[1], s[2])) {
            float q = d.post / 0.7F;
            int c = this.floorCol();
            glow(g, this.PX, this.PY, this.PS * (1.0F + 5.0F * easeOut(q)), c, (int)(230.0F * (1.0F - q)));
            glow(g, this.PX, this.PY, this.PS * (0.6F + 2.0F * easeOut(q)), -1, (int)(220.0F * (1.0F - q)));
            if (this.floor == 1) {
               this.text(g, "POP!", this.PX, this.PY - this.PS * (1.5F + d.post * 2.0F), Math.max(1.5F, this.PS / 9.0F) * (1.0F + d.post), a(-10496, 1.0F - q));
            }
         }
      }

      if (this.master) {
         g.fillGradient(0, 0, w, h, a(-5636096, 0.12F), a(-5636096, 0.03F));
      }
   }

private void stageSet(long t, float sp) {
   SlayerStage a = this.stage.scene;
   a.T = t / 1000.0F;
   a.S = (t - this.tSum - 150L) / 1000.0F;
   a.open = t >= this.tOpen ? (t - this.tOpen) / 1000.0F : -1.0F;
   a.sp = sp;
   a.charge = clamp((float)(t - this.tCharge) / (float)Math.max(1L, this.tVerdict - this.tCharge));
   a.kn = t >= this.tOpen ? 0.0F : this.knock(t);
   a.glow = this.lk.glow & 0xFFFFFF;
   a.px = this.px;
   a.pz = this.pz;
   a.ph = this.ph;
   a.pv = this.pv;
   Stage s = a.s;
   s.camX = this.camX;
   s.camY = this.camY;
   s.camZ = this.camZ;
   s.cosY = this.cosY;
   s.sinY = this.sinY;
   s.cxS = this.cxS;
   s.horS = this.horS;
   s.fS = this.fS;
}

private void sky(GuiGraphicsExtractor g, int w, int h, long t) {
      int hor = (int)this.horS;
      if (this.kind != 1 && this.kind != 4) {
         int n = this.baked ? 34 : (this.kind == 3 ? 50 : 100);

         for (int i = 0; i < n; i++) {
            float x = rnd(i) * w;
            float y = rnd(i + 500) * hor * 0.92F;
            float tw = 0.5F + 0.5F * (float)Math.sin(t / 280.0 + i * 1.7);
            int c = this.kind == 3 ? -1652481 : -1;
            int s = rnd(i + 77) > 0.9F ? 2 : 1;
            g.fill((int)x, (int)y, (int)x + s, (int)y + s, a(c, 0.25F + 0.6F * tw));
         }
      }

      float mx = w * 0.74F - this.camX * 3.0F;
      float my = h * 0.16F;
      float mr = h * 0.07F;
      switch (this.kind) {
         case 0:
         case 2:
         case 5:
            if (this.baked) {
               if (this.kind == 0) {
                  for (int i = 0; i < 3; i++) {
                     float cx = ((float)t / 40.0F + i * 170) % (w + 200) - 100.0F;
                     glow2(g, cx, my + (i - 1) * mr * 0.7F, mr * 2.2F, mr * 0.35F, -15984108, 192);
                  }
               }

               if (this.kind == 5) {
                  this.aurora(g, w, h, t);
               }
            } else {
               int mc = this.kind == 0 ? -1769498 : (this.kind == 2 ? -722689 : -53168);
               glow(g, mx, my, mr * 3.2F, mc, 60);
               disc(g, mx, my, mr, mc);
               int cr = shade(mc, 0.86F);
               disc(g, mx - mr * 0.3F, my - mr * 0.2F, mr * 0.22F, cr);
               disc(g, mx + mr * 0.35F, my + mr * 0.25F, mr * 0.16F, cr);
               disc(g, mx + mr * 0.05F, my + mr * 0.5F, mr * 0.1F, cr);
               if (this.kind == 0) {
                  for (int i = 0; i < 3; i++) {
                     float cx = ((float)t / 40.0F + i * 170) % (w + 200) - 100.0F;
                     float cy = my + (i - 1) * mr * 0.7F;
                     ellipse(g, cx, cy, mr * 1.6F, mr * 0.25F, a(-15984108, 160));
                  }
               }

               if (this.kind == 5) {
                  this.aurora(g, w, h, t);
               }
            }
            break;
         case 1:
            if (!this.baked) {
               for (int i = 0; i < 22; i++) {
                  float x = rnd(i + 40) * w;
                  float len = hor * (0.15F + rnd(i + 41) * 0.45F);
                  float wd = 10.0F + rnd(i + 42) * 26.0F;
                  poly(g, -15726841, x - wd / 2.0F, -2.0F, x + wd / 2.0F, -2.0F, x, len);
               }
            }

            if (!this.baked) {
               web(g, 0.0F, 0.0F, h * 0.32F, 0.0F, (float) (Math.PI / 2), t);
               web(g, w, 0.0F, h * 0.28F, (float) (Math.PI / 2), (float) Math.PI, t);
            }

            for (int i = 0; i < 16; i++) {
               float x = rnd(i + 300) * w;
               float y = hor * (0.2F + rnd(i + 301) * 0.7F);
               double ph = t / 900.0 + i * 2.1;
               boolean blink = Math.sin(ph * 3.3) > 0.93;
               float al = 0.35F + 0.5F * (float)Math.max(0.0, Math.sin(ph));
               if (!blink) {
                  g.fill((int)x, (int)y, (int)x + 2, (int)y + 2, a(-57312, al));
                  g.fill((int)x + 5, (int)y, (int)x + 7, (int)y + 2, a(-57312, al));
               }
            }
            break;
         case 3:
            float vx = w * 0.5F;
            float vy = hor * 0.42F;
            if (!this.baked) {
               glow(g, vx, vy, h * 0.22F, -7717633, 48);
            }

            for (int i = 0; i < 90; i++) {
               float arm = i % 3;
               float k = i / 3 / 50.0F;
               double an = t / 1600.0 + arm * Math.PI * 2.0 / 3.0 + k * 5.2;
               float rr = k * h * 0.34F;
               float x = vx + (float)Math.cos(an) * rr;
               float y = vy + (float)Math.sin(an) * rr * 0.45F;
               g.fill((int)x, (int)y, (int)x + 2, (int)y + 2, a(mix(-2065409, -11920758, k), 0.9F - k * 0.6F));
            }

            if (!this.baked) {
               for (int i = 0; i < 4; i++) {
                  float x = w * (0.12F + i * 0.26F) - this.camX * 6.0F;
                  float y = hor * (0.55F + rnd(i + 900) * 0.25F) + (float)Math.sin(t / 1500.0 + i) * 3.0F;
                  float iw = 26.0F + rnd(i + 901) * 34.0F;
                  ellipse(g, x, y, iw, 5.0F, -7435686);
                  poly(g, -10593734, x - iw, y, x + iw, y, x, y + iw * 0.6F);
               }
            }
            break;
         case 4:
            if (!this.baked) {
               g.fillGradient(0, hor - 110, w, hor, a(-45040, 0), a(-45040, 128));
            }

            for (int i = 0; i < 9; i++) {
               float x = ((float)t / (25.0F + i * 4) + rnd(i + 60) * w * 2.0F) % (w + 300) - 150.0F;
               float y = hor * (0.15F + rnd(i + 61) * 0.55F);
               glow2(g, x, y, 130.0F + rnd(i + 62) * 100.0F, 30.0F + rnd(i + 63) * 20.0F, -15071483, 176);
            }

            for (int i = 0; i < 40; i++) {
               float x = (rnd(i + 80) * w + (float)t / 30.0F * (0.5F + rnd(i + 81))) % w;
               float y = (rnd(i + 82) * h + (float)t / 22.0F) % this.horS;
               g.fill((int)x, (int)y, (int)x + 1, (int)y + 1, a(-6649216, 144));
            }
      }
   }

   private void aurora(GuiGraphicsExtractor g, int w, int h, long t) {
      for (int band = 0; band < 2; band++) {
         int c = band == 0 ? -12590912 : -4173569;

         for (int x = 0; x < w; x += 8) {
            double v = (double)x / w * 6.0 + t / (1800.0 + band * 500) + band * 2;
            float y = this.horS * (0.22F + band * 0.14F) + (float)Math.sin(v) * h * 0.05F + (float)Math.sin(v * 2.3) * h * 0.02F;
            float al = 0.25F + 0.2F * (float)Math.sin(v * 1.7 + t / 900.0);
            g.fillGradient(x, (int)y, x + 8, (int)y + (int)(h * 0.09F), a(c, al), a(c, 0));
         }
      }
   }

   private static void web(GuiGraphicsExtractor g, float x, float y, float r, float a0, float a1, long t) {
      int spokes = 7;
      int c = a(-1515304, 85);
      float sway = (float)Math.sin(t / 1200.0) * 0.02F;

      for (int i = 0; i <= spokes; i++) {
         double an = a0 + (a1 - a0) * i / spokes + sway;
         line(g, x, y, x + (float)Math.cos(an) * r, y + (float)Math.sin(an) * r, 1.0F, c);
      }

      for (int k = 1; k <= 5; k++) {
         float rr = r * k / 5.5F;

         for (int i = 0; i < spokes; i++) {
            double b0 = a0 + (a1 - a0) * i / spokes + sway;
            double b1 = a0 + (a1 - a0) * (i + 1) / spokes + sway;
            line(
               g,
               x + (float)Math.cos(b0) * rr,
               y + (float)Math.sin(b0) * rr,
               x + (float)Math.cos(b1) * rr * 0.96F,
               y + (float)Math.sin(b1) * rr * 0.96F,
               1.0F,
               c
            );
         }
      }
   }

   private void horizon(GuiGraphicsExtractor g, int w, int h, long t) {
      int hor = (int)this.horS;
      if (this.baked) {
         if (this.kind == 0) {
            glow2(g, w * 0.2F + this.skyOff - 2.0F, hor - 30, 10.0F, 10.0F, -11654, (int)(120.0 + 60.0 * Math.sin(t / 300.0)));
         }

         if (this.kind == 4) {
            glow(g, w * 0.68F + this.skyOff, hor - 102, 44.0F, -38374, 112 + (int)(30.0 * Math.sin(t / 200.0)));
         }
      } else {
         int sil = mix(this.lk.skyBot, -16777216, this.kind == 4 ? 0.55F : 0.4F);
         float shift = -this.camX * 4.0F - this.camZ * 0.6F;

         for (int x = 0; x < w; x += 3) {
            double v = (x + shift) / 90.0;
            float hh = (float)(Math.sin(v) * 9.0 + Math.sin(v * 2.7 + 1.0) * 5.0 + Math.sin(v * 0.37) * 14.0) + 18.0F;
            if (this.kind == 1) {
               hh += 30.0F;
            }

            g.fill(x, hor - (int)hh, x + 3, hor + 1, sil);
         }

         switch (this.kind) {
            case 0: {
               float x = w * 0.2F + shift * 0.5F;
               float b = hor - 14;
               int c = shade(sil, 0.7F);
               g.fill((int)x - 22, (int)b - 34, (int)x + 22, (int)b + 14, c);
               poly(g, c, x - 28.0F, b - 34.0F, x + 28.0F, b - 34.0F, x, b - 60.0F);
               g.fill((int)x + 8, (int)b - 74, (int)x + 18, (int)b - 34, c);
               g.fill((int)x + 12, (int)b - 92, (int)x + 14, (int)b - 74, c);
               g.fill((int)x + 8, (int)b - 86, (int)x + 18, (int)b - 84, c);
               g.fill((int)x - 6, (int)b - 22, (int)x + 2, (int)b - 10, a(-11654, 0.4F + 0.3F * (float)Math.sin(t / 300.0)));
            }
            case 1:
            case 3:
            default:
               break;
            case 2: {
               int c = shade(sil, 0.8F);

               for (int i = 0; i < 46; i++) {
                  float xx = (i * 23 + shift * 0.8F) % (w + 40) - 20.0F;
                  float hh = 22.0F + rnd(i + 120) * 26.0F;
                  if (xx < -20.0F) {
                     xx += w + 40;
                  }

                  poly(g, c, xx - hh * 0.32F, hor - 6, xx + hh * 0.32F, hor - 6, xx, hor - 6 - hh);
               }
               break;
            }
            case 4: {
               float x = w * 0.68F + shift * 0.4F;
               float b = hor - 10;
               poly(g, shade(sil, 0.8F), x - 150.0F, b + 10.0F, x + 150.0F, b + 10.0F, x + 30.0F, b - 90.0F, x - 30.0F, b - 90.0F);
               glow(g, x, b - 92.0F, 40.0F, -38374, 96 + (int)(30.0 * Math.sin(t / 200.0)));

               for (int i = 0; i < 4; i++) {
                  line(g, x - 20.0F + i * 12, b - 88.0F, x - 40.0F + i * 25, b - 20.0F, 2.0F, a(-34272, 176));
               }
            }
         }
      }
   }

   private void ground(GuiGraphicsExtractor g, int w, int h, long t) {
      float base = (float)Math.floor(this.camZ / 1.5F) * 1.5F;

      for (int k = 1; k < 34; k++) {
         float z = base + k * 1.5F;
         if (this.proj(-5.0F, 0.0F, z)) {
            float ax = this.PX;
            float ay = this.PY;
            float s0 = this.PS;
            if (this.proj(5.0F, 0.0F, z) && !(Math.abs(this.PX - ax) < 1.0F)) {
               float m = (this.PY - ay) / (this.PX - ax);
               float fk = this.fogK(z);
               float y0 = ay - m * ax;
               float y1 = ay + m * (w - ax);
               if (this.kind == 4) {
                  float fl = 0.5F + 0.5F * (float)Math.sin(t / 240.0 + k * 1.3);
                  line(g, 0.0F, y0, w, y1, Math.max(1.0F, s0 * 0.04F), a(-38384, (0.15F + 0.3F * fl) * (1.0F - fk)));
               } else {
                  line(g, 0.0F, y0, w, y1, 1.0F, a(this.kind == 3 ? -14014440 : -16777216, 0.35F * (1.0F - fk)));
               }
            }
         }
      }

      if (this.kind == 4 || this.kind == 3 || this.kind == 2) {
         for (int i = 0; i < 90; i++) {
            float x = (rnd(i + 2000) - 0.5F) * 30.0F;
            float z = rnd(i + 2001) * 50.0F + 2.0F;
            if (this.proj(x, 0.0F, z)) {
               float fk = this.fogK(z);
               int c = this.kind == 4
                  ? a(-30176, (0.55F + 0.3F * (float)Math.sin(t / 300.0 + i)) * (1.0F - fk))
                  : (this.kind == 3 ? a(-12962014, 0.6F * (1.0F - fk)) : a(-1511169, 0.35F * (1.0F - fk)));
               glow2(g, this.PX, this.PY, this.PS * (0.6F + rnd(i + 2002)), this.PS * 0.12F, c | 0xFF000000, c >>> 24);
            }
         }
      }
   }

   private void prop(GuiGraphicsExtractor g, int w, int i, long t, float sp) {
      float x = this.px[i];
      float z = this.pz[i];
      if (this.proj(x, 0.0F, z)) {
         float s = this.PS;
         float X = this.PX;
         float Y = this.PY;
         if (!(X < -s * 6.0F) && !(X > w + s * 6.0F)) {
            if (!(this.fS / this.PS < 2.4F)) {
               float k = this.fogK(z);
               RevealArt.Tex spr = RevealArt.sprite(this.kind, this.pv[i]);
               if (spr != null) {
                  this.spriteProp(g, spr, i, X, Y, s, k, t);
               } else {
                  int fogC = this.lk.far;
                  switch (this.kind) {
                     case 0: {
                        int c = mix(this.lk.stone, fogC, k);
                        int d = shade(c, 0.62F);
                        int moss = mix(-13739474, fogC, k);
                        switch (this.pv[i]) {
                           case 0: {
                              float tw = 0.55F * s;
                              float th = 0.8F * s * this.ph[i];
                              g.fill((int)(X - tw / 2.0F), (int)(Y - th + tw / 2.0F), (int)(X + tw / 2.0F), (int)Y, c);
                              ellipse(g, X, Y - th + tw / 2.0F, tw / 2.0F, tw / 2.0F, c);
                              g.fill((int)(X - tw / 2.0F), (int)(Y - th * 0.18F), (int)(X + tw / 2.0F), (int)Y, moss);
                              g.fill((int)(X - 0.03F * s), (int)(Y - th * 0.8F), (int)(X + 0.03F * s) + 1, (int)(Y - th * 0.4F), d);
                              g.fill((int)(X - 0.12F * s), (int)(Y - th * 0.68F), (int)(X + 0.12F * s), (int)(Y - th * 0.63F) + 1, d);
                              return;
                           }
                           case 1: {
                              float th = 1.05F * s * this.ph[i];
                              g.fill((int)(X - 0.06F * s), (int)(Y - th), (int)(X + 0.06F * s) + 1, (int)Y, c);
                              g.fill((int)(X - 0.26F * s), (int)(Y - th * 0.78F), (int)(X + 0.26F * s), (int)(Y - th * 0.68F) + 1, c);
                              g.fill((int)(X - 0.06F * s), (int)(Y - th * 0.15F), (int)(X + 0.06F * s) + 1, (int)Y, moss);
                              return;
                           }
                           case 2:
                              this.tree(g, X, Y, s * this.ph[i], mix(-15067886, fogC, k), i, t);
                              return;
                           default: {
                              float th = 1.7F * s * this.ph[i];
                              poly(g, c, X - 0.28F * s, Y, X + 0.28F * s, Y, X + 0.17F * s, Y - th, X - 0.17F * s, Y - th);
                              poly(g, shade(c, 1.15F), X - 0.17F * s, Y - th, X + 0.17F * s, Y - th, X, Y - th - 0.3F * s);
                              g.fill((int)(X + 0.05F * s), (int)(Y - th), (int)(X + 0.17F * s), (int)Y, a(-16777216, 48));
                              return;
                           }
                        }
                     }
                     case 1: {
                        int c = mix(this.lk.stone, fogC, k);
                        switch (this.pv[i]) {
                           case 0:
                           case 1:
                              float th = 1.7F * s * this.ph[i];
                              float bw = 0.5F * s;
                              poly(g, c, X - bw, Y, X + bw, Y, X, Y - th);
                              poly(g, shade(c, 0.7F), X, Y, X + bw, Y, X, Y - th);
                              if (this.pv[i] == 1) {
                                 float al = (0.4F + 0.6F * (float)Math.abs(Math.sin(t / 500.0 + i))) * (1.0F - k);
                                 g.fill((int)(X - 0.1F * s), (int)(Y - th * 0.5F), (int)(X - 0.04F * s) + 1, (int)(Y - th * 0.5F) + 2, a(-57312, al));
                                 g.fill((int)(X + 0.04F * s), (int)(Y - th * 0.5F), (int)(X + 0.1F * s) + 1, (int)(Y - th * 0.5F) + 2, a(-57312, al));
                              }

                              return;
                           case 2:
                              float cy = Y - 1.1F * s;
                              float r = 0.9F * s;
                              int wc = a(-1515304, 0.5F * (1.0F - k));

                              for (int sIdx = 0; sIdx < 8; sIdx++) {
                                 double an = sIdx * Math.PI / 4.0;
                                 line(g, X, cy, X + (float)Math.cos(an) * r, cy + (float)Math.sin(an) * r, 1.0F, wc);
                              }

                              for (int ri = 1; ri <= 3; ri++) {
                                 ring(g, X, cy, r * ri / 3.4F, r * ri / 3.4F, 1.0F, wc);
                              }

                              return;
                           default:
                              for (int e = 0; e < 3; e++) {
                                 float ex = X + (e - 1) * 0.28F * s;
                                 float ey = Y - 0.18F * s;
                                 ellipse(g, ex, ey, 0.17F * s, 0.2F * s, mix(-2569032, fogC, k));
                                 glow(g, ex, ey, 0.12F * s, -53200, (int)(60.0 * (0.5 + 0.5 * Math.sin(t / 300.0 + e + i)) * (1.0F - k)));
                              }

                              return;
                        }
                     }
                     case 2: {
                        int leaf = mix(-15256798, fogC, k);
                        int snow = mix(-1379585, fogC, k);
                        if (this.pv[i] == 3) {
                           ellipse(g, X, Y - 0.2F * s, 0.55F * s * this.ph[i], 0.3F * s * this.ph[i], mix(-10919830, fogC, k));
                           ellipse(g, X, Y - 0.38F * s * this.ph[i], 0.4F * s * this.ph[i], 0.12F * s * this.ph[i], snow);
                        } else {
                           float th = 2.6F * s * this.ph[i];
                           g.fill((int)(X - 0.08F * s), (int)(Y - 0.5F * s), (int)(X + 0.08F * s) + 1, (int)Y, mix(-12966376, fogC, k));

                           for (int tier = 0; tier < 3; tier++) {
                              float yb = Y - 0.35F * s - tier * th * 0.26F;
                              float bw = (0.75F - tier * 0.17F) * s * this.ph[i];
                              float tt = th * 0.42F;
                              poly(g, leaf, X - bw, yb, X + bw, yb, X, yb - tt);
                              poly(g, snow, X - bw * 0.35F, yb - tt * 0.65F, X + bw * 0.35F, yb - tt * 0.65F, X, yb - tt);
                           }

                           if (i % 5 == 0) {
                              boolean blink = Math.sin(t / 700.0 + i) > 0.9;
                              if (!blink) {
                                 float ey = Y - 0.45F * s;
                                 float al = 0.8F * (1.0F - k);
                                 g.fill((int)(X + 0.5F * s), (int)ey, (int)(X + 0.56F * s) + 1, (int)ey + 1, a(-8080, al));
                                 g.fill((int)(X + 0.66F * s), (int)ey, (int)(X + 0.72F * s) + 1, (int)ey + 1, a(-8080, al));
                              }
                           }
                        }
                        break;
                     }
                     case 3: {
                        if (this.pv[i] == 3) {
                           ellipse(g, X, Y - 0.15F * s, 0.6F * s, 0.25F * s, mix(-4606598, fogC, k));
                           return;
                        }

                        float th = (3.0F + this.ph[i] * 4.0F) * s;
                        float bw = 0.45F * s;
                        int c = mix(this.lk.stone, fogC, k * 0.8F);
                        g.fill((int)(X - bw), (int)(Y - th), (int)(X + bw), (int)Y, c);
                        g.fill((int)(X - bw), (int)(Y - th), (int)(X - bw * 0.6F), (int)Y, mix(-12967344, fogC, k * 0.8F));
                        g.fill((int)(X - bw), (int)(Y - th), (int)(X + bw), (int)(Y - th + 0.12F * s), mix(-11915168, fogC, k));
                        float cy = Y - th - 0.6F * s;
                        float cs = 0.42F * s * (0.65F + 0.35F * (float)Math.abs(Math.cos(t / 400.0 + i)));
                        glow(g, X, cy, 0.9F * s, -33824, (int)(112.0F * (1.0F - k)));
                        poly(g, mix(-25601, fogC, k * 0.5F), X, cy - cs, X + cs * 0.7F, cy, X, cy + cs, X - cs * 0.7F, cy);
                        int cage = a(-2039584, 0.5F * (1.0F - k));
                        ring(g, X, cy, cs * 1.2F, cs * 0.5F, 1.0F, cage);
                        break;
                     }
                     case 4: {
                        int c = mix(this.lk.stone, fogC, k);
                        switch (this.pv[i]) {
                           case 2: {
                              float fl = 0.6F + 0.4F * (float)Math.sin(t / 150.0 + i);
                              ellipse(g, X, Y, 0.9F * s, 0.18F * s, a(-34288, 0.85F * (1.0F - k)));
                              glow(g, X, Y - 0.1F * s, 0.9F * s, -45056, (int)(90.0F * fl * (1.0F - k)));
                              return;
                           }
                           case 3:
                              if (s > 5.0F) {
                                 flame(g, X, Y, 0.55F * s, 1.2F * s * this.ph[i], t, i, 1.0F - k);
                              } else {
                                 glow(g, X, Y - s * 0.4F, s * 0.6F, -34288, (int)(150.0F * (1.0F - k)));
                              }

                              return;
                           default: {
                              float th = (1.0F + this.ph[i] * 2.4F) * s;
                              float bw = 0.42F * s;
                              g.fill((int)(X - bw), (int)(Y - th), (int)(X + bw), (int)Y, c);
                              g.fill((int)(X - bw), (int)(Y - th), (int)(X + bw), (int)(Y - th + 0.14F * s), shade(c, 1.35F));
                              g.fill((int)(X + bw * 0.4F), (int)(Y - th), (int)(X + bw), (int)Y, shade(c, 0.7F));
                              float fl = 0.5F + 0.5F * (float)Math.sin(t / 220.0 + i * 1.7);
                              line(
                                 g,
                                 X - bw * 0.3F,
                                 Y - th * 0.2F,
                                 X + bw * 0.1F,
                                 Y - th * 0.7F,
                                 Math.max(1.0F, 0.05F * s),
                                 a(-30176, (0.4F + 0.5F * fl) * (1.0F - k))
                              );
                              if (i % 4 == 0) {
                                 flame(g, X, Y - th, 0.3F * s, 0.7F * s, t, i, 1.0F - k);
                              }

                              return;
                           }
                        }
                     }
                     default: {
                        float fy =0.8F + this.ph[i] * 1.6F + (float)Math.sin(t / 800.0 + i) * 0.25F;
                        if (!this.proj(x, fy, z)) {
                           return;
                        }

                        float cs = this.PS;
                        float cX = this.PX;
                        float cY = this.PY;
                        int cc = i % 2 == 0 ? -10493744 : -3120897;
                        float sw = 0.25F * cs * (0.5F + 0.5F * (float)Math.abs(Math.cos(t / 700.0 + i)));
                        glow(g, cX, cY, 0.8F * cs, cc, (int)(96.0F * (1.0F - k)));
                        poly(g, mix(cc, fogC, k * 0.7F), cX, cY - 0.55F * cs, cX + sw, cY, cX, cY + 0.55F * cs, cX - sw, cY);
                        poly(g, a(-1, 0.5F * (1.0F - k)), cX, cY - 0.55F * cs, cX + sw * 0.4F, cY - 0.1F * cs, cX, cY);
                        glow2(g, X, Y, 0.45F * s, 0.08F * s, -16777216, 112);
                     }
                  }
               }
            }
         }
      }
   }

   private void spriteProp(GuiGraphicsExtractor g, RevealArt.Tex spr, int i, float X, float Y, float s, float k, long t) {
      float scale = s / 32.0F * this.ph[i];
      float dw = spr.w() * scale;
      float dh = spr.h() * scale;
      int fogTint = shade(this.lk.far, 1.8F);
      int tint = (int)(255.0F * (1.0F - k * 0.6F)) << 24 | RevealArt.mix(-1, fogTint, k * 0.85F) & 16777215;
      float top = Y - dh + 1.0F;
      RevealArt.draw(g, spr, X - dw / 2.0F, top, dw, dh, tint);
      switch (this.kind) {
         case 1:
            if (this.pv[i] == 1) {
               float al = (0.4F + 0.6F * (float)Math.abs(Math.sin(t / 500.0 + i))) * (1.0F - k);
               float ey = top + dh * 0.5F;
               g.fill((int)(X - 0.12F * s), (int)ey, (int)(X - 0.05F * s) + 1, (int)ey + 2, a(-57312, al));
               g.fill((int)(X + 0.05F * s), (int)ey, (int)(X + 0.12F * s) + 1, (int)ey + 2, a(-57312, al));
               glow2(g, X, ey + 1.0F, 0.4F * s, 0.15F * s, -57312, (int)(90.0F * al));
            }

            if (this.pv[i] == 3) {
               glow(g, X, Y - dh * 0.4F, dw * 0.5F, -53200, (int)(70.0 * (0.5 + 0.5 * Math.sin(t / 300.0 + i)) * (1.0F - k)));
            }
            break;
         case 2:
            if (i % 5 == 0 && this.pv[i] != 3 && Math.sin(t / 700.0 + i) <= 0.9) {
               float ey = Y - 0.45F * s;
               float al = 0.85F * (1.0F - k);
               g.fill((int)(X + 0.5F * s), (int)ey, (int)(X + 0.56F * s) + 1, (int)ey + 1, a(-8080, al));
               g.fill((int)(X + 0.66F * s), (int)ey, (int)(X + 0.72F * s) + 1, (int)ey + 1, a(-8080, al));
               glow2(g, X + 0.61F * s, ey, 0.25F * s, 0.12F * s, -8080, (int)(100.0F * al));
            }
            break;
         case 3:
            if (this.pv[i] == 3) {
               return;
            }

            float cy = top - 0.6F * s;
            float cs = 0.42F * s * (0.65F + 0.35F * (float)Math.abs(Math.cos(t / 400.0 + i)));
            glow(g, X, cy, 1.1F * s, -33824, (int)(144.0F * (1.0F - k)));
            poly(g, mix(-25601, this.lk.far, k * 0.5F), X, cy - cs, X + cs * 0.7F, cy, X, cy + cs, X - cs * 0.7F, cy);
            poly(g, a(-1, 0.6F * (1.0F - k)), X, cy - cs, X + cs * 0.3F, cy - cs * 0.2F, X, cy);
            if (s > 22.0F) {
               ring(g, X, cy, cs * 1.2F, cs * 0.5F, 1.0F, a(-2039584, 0.5F * (1.0F - k)));
            }

            g.fill((int)(X - 0.05F * s), (int)cy, (int)(X + 0.05F * s) + 1, (int)top, a(-7701862, 0.6F * (1.0F - k)));
            break;
         case 4:
            if (i % 4 == 0 && s > 8.0F) {
               flame(g, X, top, 0.3F * s, 0.7F * s, t, i, 1.0F - k);
            }

            glow2(g, X, top + dh * 0.45F, dw * 0.7F, dh * 0.4F, -40944, (int)(50.0 * (0.6F + 0.4F * Math.sin(t / 250.0 + i)) * (1.0F - k)));
      }
   }

   private void tree(GuiGraphicsExtractor g, float X, float Y, float s, int c, int i, long t) {
      float top = Y - 2.6F * s;
      line(g, X, Y, X + 0.1F * s, top, Math.max(1.0F, 0.16F * s), c);

      for (int b = 0; b < 5; b++) {
         float by = Y - (1.2F + b * 0.32F) * s;
         float bx = X + 0.04F * s * b;
         float dir = b % 2 == 0 ? -1.0F : 1.0F;
         float sway = (float)Math.sin(t / 1100.0 + i + b) * 0.04F;
         float ex = bx + dir * (0.5F + rnd(i * 7 + b) * 0.6F) * s;
         float ey = by - (0.35F + rnd(i * 7 + b + 3) * 0.4F) * s;
         ex += sway * s;
         line(g, bx, by, ex, ey, Math.max(1.0F, 0.07F * s), c);
         line(g, ex, ey, ex + dir * 0.25F * s, ey - 0.3F * s, Math.max(1.0F, 0.04F * s), c);
      }
   }

   private static void flame(GuiGraphicsExtractor g, float X, float Y, float wd, float ht, long t, int seed, float vis) {
      for (int l = 0; l < 3; l++) {
         float fl = 0.75F + 0.25F * (float)Math.sin(t / (90.0 + l * 30) + seed * 1.3 + l);
         float hh = ht * fl * (1.0F - l * 0.25F);
         float ww = wd * (1.0F - l * 0.3F);
         int c = l == 0 ? -46592 : (l == 1 ? -26086 : -3936);
         float sway = (float)Math.sin(t / 130.0 + seed + l) * ww * 0.25F;
         poly(g, a(c, (0.85F - l * 0.1F) * vis), X - ww, Y, X + ww, Y, X + sway, Y - hh);
      }
   }

   private void voxLight(long t, float sp) {
      this.vl.amb = this.kind == 4 ? 0.5F : 0.42F;
      this.vl.dif = 0.62F;
      this.vl.pc = this.golden ? -11702 : this.lk.glow;
      this.vl.px = 0.0F;
      this.vl.py = 2.35F;
      this.vl.pz = 24.0F;
      float open = t >= this.tOpen ? 1.8F * (1.0F - clamp((float)(t - this.tOpen) / 2500.0F) * 0.6F) : 0.0F;
      this.vl.pi = 0.3F + 1.2F * sp * sp + open + 0.9F * this.knock(t);
      this.vl.rim = this.golden ? 0.9F : 0.35F;
      this.vl.rimC = this.golden ? -11702 : this.lk.glow;
      this.vl.mul = 1.0F;
      this.vl.alpha = 1.0F;
   }

   private void pillars(GuiGraphicsExtractor g, long t, boolean back) {
      this.voxLight(t, this.summon(t));
      int fc = this.kind == 3 ? -3642369 : (this.kind == 5 ? -12595024 : -26086);

      for (int i = 0; i < PIL.length; i++) {
         float x = PIL[i][0];
         float z = PIL[i][1];
         if (z > 24.0F == back) {
            if (this.proj(x, 0.01F, z)) {
               glow2(g, this.PX, this.PY, this.PS * 0.7F, this.PS * 0.2F, -16777216, 170);
            }

            Voxel.draw(g, this.pillarM, this.vcam, this.fS, this.cxS, this.horS, x, 0.0F, z, 0.15F * i, 0.06F, this.vl, -1.0F, i, null);
            if (this.proj(x, this.pillarM.height * 0.06F, z)) {
               float fx = this.PX;
               float fy = this.PY;
               float ps = this.PS;
               glow(g, fx, fy - ps * 0.25F, ps * 1.1F, fc, 110);
               flame(g, fx, fy + 1.0F, ps * 0.22F, ps * 0.65F, t, i * 31, 1.0F);

               for (int k = 0; k < 4; k++) {
                  float ph = ((float)t / 900.0F + rnd(i * 10 + k + 16000)) % 1.0F;
                  star(g, fx + (float)Math.sin(t / 300.0 + k * 2) * ps * 0.2F, fy - ph * ps * 1.6F, 1.0F + (1.0F - ph) * 1.5F, a(fc, 1.0F - ph));
               }
            }
         }
      }
   }

   private void boss(GuiGraphicsExtractor g, long t) {
      long t0 = this.tSum + 150L;
      this.eyeN = 0;
      if (t >= t0 && t <= this.tOpen + 1700L) {
         float ts = (float)(t - t0) / 1000.0F;
         float rise = easeOut(clamp((float)(t - t0) / 1500.0F));
         float boom = t >= this.tOpen ? (float)(t - this.tOpen) / 1000.0F : -1.0F;
         float H = (this.floor > 0 ? FLOOR_H[this.floor] : BOSS_H[this.kind]) * (this.golden ? 1.06F : 1.0F);
         float s = H / this.bossM.height;
         Floors.act = this.floor > 0 ? this.actU(t) : 0.0F;
         Voxel.pose(this.bossM, this.bossKind, ts, rise, this.knock(t));
         float y = -H * 1.05F * (1.0F - rise) + (this.bossKind == 4 || this.bossKind == 14 || this.bossKind == 17 ? 0.25F + 0.12F * (float)Math.sin(ts * 2.0F) : 0.0F);
         float clipY = 0.0F;
         if (this.proj(0.0F, 0.01F, 29.0F)) {
            float gx = this.PX;
            float gy = this.PY;
            float ps = this.PS;
            clipY = gy;
            if (boom < 0.0F) {
               glow2(g, gx, gy, ps * H * 0.38F, ps * H * 0.1F, -16777216, (int)(200.0F * Math.min(1.0F, rise * 2.0F)));
            }

            if (rise < 1.0F) {
               glow2(g, gx, gy, ps * 1.8F, ps * 0.4F, this.lk.glow, (int)(220.0F * (1.0F - rise)));

               for (int k = 0; k < 6; k++) {
                  line(
                     g, gx, gy, gx + (rnd(k + 17100) - 0.5F) * ps * 3.4F, gy + (rnd(k + 17101) - 0.3F) * ps * 0.5F, 1.5F, a(this.lk.glow, 0.8F * (1.0F - rise))
                  );
               }

               for (int k = 0; k < 16; k++) {
                  float ph = ((float)(t - t0) / 700.0F + rnd(k + 17000)) % 1.0F;
                  float x = gx + (rnd(k + 17001) - 0.5F) * ps * 2.4F * (0.4F + ph);
                  float yy = gy - ph * ps * 1.4F + ph * ph * ps * 1.2F;
                  int sz = Math.max(1, (int)(ps * 0.07F));
                  g.fill((int)x, (int)yy, (int)x + sz, (int)yy + sz, a(k % 3 == 0 ? this.lk.glow : shade(this.lk.near, 2.2F), (1.0F - ph) * (1.0F - rise)));
               }
            }
         }

         boolean clip = boom < 0.0F && rise < 1.0F && clipY > 0.0F;
         if (clip) {
            g.enableScissor(0, 0, this.miniW > 0 ? this.miniW : g.guiWidth(), (int)clipY);
         }

         this.vl.alpha = boom < 0.0F ? 1.0F : 1.0F - clamp((boom - 0.7F) / 0.8F);
         if (this.golden && t >= this.tDark && t < this.tAct) {
            this.vl.mul = 0.35F;
         }

         this.eyeN = Voxel.draw(
            g,
            this.bossM,
            this.vcam,
            this.fS,
            this.cxS,
            this.horS,
            0.0F,
            y,
            29.0F,
            0.12F * (float)Math.sin(ts * 0.6),
            s,
            this.vl,
            boom,
            this.kind * 131,
            this.eyeBuf
         );
         if (clip) {
            g.disableScissor();
         }

         this.vl.alpha = 1.0F;
         this.vl.mul = 1.0F;
         float kn = this.knock(t);

         for (int i = 0; i < this.eyeN; i++) {
            glow(g, this.eyeBuf[i * 3], this.eyeBuf[i * 3 + 1], this.eyeBuf[i * 3 + 2] * (2.4F + 1.5F * kn), this.eyeCol(), (int)(150.0F + 100.0F * kn));
         }

         if (boom >= 0.0F && boom < 0.45F && this.proj(0.0F, y + H * 0.5F, 29.0F)) {
            glow(g, this.PX, this.PY, this.PS * H * (0.4F + boom * 2.5F), -1, (int)(230.0F * (1.0F - boom / 0.45F)));
         }
      }
   }

   private void altar(GuiGraphicsExtractor g, long t, float sp) {
      if (this.stage == null) {
         this.boss(g, t);
         this.pillars(g, t, true);
         this.deco(g, true);
      } else {
         this.eyeN = 0;
         this.voxLight(t, this.summon(t));
      }
      int base = this.lk.altar;
      int top = shade(base, 1.3F);
      int front = shade(base, 0.82F);
      float rot = (float)(t / 2600.0 + easeIn(sp) * 4.0F);
      int rc = a(this.lk.glow, 0.18F + 0.75F * sp);
      float lwd = Math.max(1.0F, (this.golden ? 0.09F : 0.06F) * (this.proj(0.0F, 0.0F, 24.0F) ? this.PS : 10.0F));
      float[] rx = new float[40];
      float[] ry = new float[40];
      boolean ok = true;

      for (int r2 = 0; r2 < 2; r2++) {
         float R = r2 == 0 ? 2.7F : 1.9F;
         float dir = r2 == 0 ? 1.0F : -1.4F;

         for (int i = 0; i < 40; i++) {
            double an = i * Math.PI * 2.0 / 40.0 + rot * dir;
            ok &= this.proj((float)Math.cos(an) * R, 0.01F, 24.0F + (float)Math.sin(an) * R);
            rx[i] = this.PX;
            ry[i] = this.PY;
         }

         if (!ok) {
            return;
         }

         for (int i = 0; i < 40; i++) {
            line(g, rx[i], ry[i], rx[(i + 1) % 40], ry[(i + 1) % 40], lwd, rc);
         }

         if (r2 == 0) {
            for (int p = 0; p < 5; p++) {
               int i0 = p * 8;
               int i1 = (p + 2) % 5 * 8;
               line(g, rx[i0], ry[i0], rx[i1], ry[i1], lwd * 0.8F, a(this.lk.glow, 0.12F + 0.6F * sp));
            }

            for (int i = 0; i < 40; i += 4) {
               glow(g, rx[i], ry[i], 3.0F + 5.0F * sp, this.lk.glow, (int)(60.0F + 150.0F * sp));
            }
         }
      }

      for (int i = 0; i < 4; i++) {
         float fl = 0.8F + 0.2F * (float)Math.sin(t / 180.0 + i * 1.7);
         this.altarM.p("rune" + i).col = a(this.lk.glow, (0.25F + 0.75F * sp) * fl);
         this.altarM.p("srune" + i).col = a(this.lk.glow, (0.15F + 0.6F * sp) * fl);
      }

      Voxel.draw(g, this.altarM, this.vcam, this.fS, this.cxS, this.horS, 0.0F, 0.0F, 24.0F, 0.0F, 0.0625F, this.vl, -1.0F, 0, null);

      for (int i = 0; i < 4; i++) {
         if (this.proj((i % 2 == 0 ? -14.2F : 14.2F) / 16.0F, (13.1F + i % 2 * 1.5F) / 16.0F, 24.0F + (i < 2 ? -14.2F : 14.2F) / 16.0F)) {
            float fx = this.PX;
            float fy = this.PY;
            float ps = this.PS;
            glow(g, fx, fy, ps * 0.35F, -20416, 110);
            flame(g, fx, fy, ps * 0.05F, ps * 0.17F, t, i * 17 + 5, 1.0F);
         }
      }

      this.souls(g, t, sp, true);
      if (t < this.tSum && this.proj(0.0F, 1.1F, 24.0F)) {
         glow(g, this.PX, this.PY, this.PS * (0.5F + 1.4F * sp), this.lk.glow, (int)(40.0F + 140.0F * sp));
      }

      if (this.neo) {
         this.relic(g, t);
      } else if (this.floor == 0) {
         this.chest(g, t, sp);
      }
      this.souls(g, t, sp, false);
      if (this.stage == null) {
         this.deco(g, false);
         this.pillars(g, t, false);
      }
   }

   private void deco(GuiGraphicsExtractor g, boolean back) {
      for (Voxel.Part p : this.decoM.parts) {
         p.hide = p.oz > 0.0F != back;
      }

      Voxel.draw(g, this.decoM, this.vcam, this.fS, this.cxS, this.horS, 0.0F, 0.0F, 24.0F, 0.0F, 0.0625F, this.vl, -1.0F, 0, null);
   }

   private void souls(GuiGraphicsExtractor g, long t, float sp, boolean back) {
      if (t >= this.tSum + 300L && t < this.tOpen) {
         float in = clamp((float)(t - this.tSum - 300L) / 600.0F) * (1.0F - clamp((float)(t - (this.tOpen - 200L)) / 200.0F));
         int c = this.golden ? -11702 : this.lk.glow;
         boolean any = false;

         for (int i = 0; i < this.orbM.parts.size(); i++) {
            double an = i * Math.PI * 2.0 / this.orbM.parts.size() + (t - this.tSum) / (700.0 - 420.0F * sp);
            float R = 1.9F - 1.15F * sp * sp;
            float x = (float)Math.cos(an) * R;
            float z = (float)Math.sin(an) * R;
            float y = 1.9F + 0.3F * (float)Math.sin(t / 380.0 + i) + 0.35F * sp;
            Voxel.Part p = this.orbM.parts.get(i);
            p.hide = z > 0.0F != back;
            if (!p.hide) {
               any = true;
               p.ox = x * 16.0F;
               p.oy = y * 16.0F;
               p.oz = z * 16.0F;
               p.rx = (float)t / 300.0F + i;
               p.ry = (float)t / 260.0F + i * 2;
               p.col = a(i % 2 == 0 ? c : mix(c, -1, 0.5F), in);
               if (this.proj(x, y, 24.0F + z)) {
                  glow(g, this.PX, this.PY, this.PS * 0.4F, c, (int)(150.0F * in));

                  for (int k = 1; k < 4; k++) {
                     double a2 = an - k * 0.18;
                     if (this.proj((float)Math.cos(a2) * R, y, 24.0F + (float)Math.sin(a2) * R)) {
                        glow(g, this.PX, this.PY, this.PS * 0.18F * (1.0F - k * 0.2F), c, (int)(90.0F * in * (1.0F - k * 0.25F)));
                     }
                  }
               }
            }
         }

         if (any) {
            Voxel.draw(g, this.orbM, this.vcam, this.fS, this.cxS, this.horS, 0.0F, 0.0F, 24.0F, 0.0F, 0.0625F, this.vl, -1.0F, 0, null);
         }
      }
   }

   private void block(GuiGraphicsExtractor g, float hw, float y0, float y1, int front, int top) {
      float[] q = new float[8];
      int n = 0;
      float[][] pts = new float[][]{{-hw, y1, 24.0F - hw}, {hw, y1, 24.0F - hw}, {hw, y1, 24.0F + hw}, {-hw, y1, 24.0F + hw}};

      for (float[] p : pts) {
         if (!this.proj(p[0], p[1], p[2])) {
            return;
         }

         q[n++] = this.PX;
         q[n++] = this.PY;
      }

      poly(g, top, q);
      if (this.proj(-hw, y1, 24.0F - hw)) {
         float x0 = this.PX;
         float ya = this.PY;
         if (this.proj(hw, y0, 24.0F - hw)) {
            g.fill(Math.round(x0), Math.round(ya), Math.round(this.PX), Math.round(this.PY), front);
            g.fill(Math.round(x0), Math.round(ya), Math.round(this.PX), Math.round(ya) + 1, shade(top, 1.2F));
         }
      }
   }

   private void particles(GuiGraphicsExtractor g, int w, int h, long t) {
      for (int i = 0; i < 160; i++) {
         float x = this.qx[i];
         float z = this.camZ + 0.6F + ((this.qz[i] - this.camZ) % 40.0F + 40.0F) % 40.0F;
         float sp = 0.6F + rnd(i + 3000) * 0.8F;
         int c = this.lk.part;
         float size = 0.05F;
         float y;
         switch (this.kind) {
            case 0:
               y = (this.qy[i] + (float)t * 3.5E-4F * sp) % 5.0F;
               x += (float)Math.sin(t / 900.0 + i) * 0.3F;
               size = 0.05F;
               break;
            case 1:
               y = 5.0F - (5.0F - this.qy[i] + (float)t * 2.5E-4F * sp) % 5.0F;
               size = 0.03F;
               break;
            case 2:
               y = 5.0F - (5.0F - this.qy[i] + (float)t * 7.0E-4F * sp) % 5.0F;
               x = ((x + (float)t * 6.0E-4F * sp + 13.0F) % 26.0F + 26.0F) % 26.0F - 13.0F;
               size = 0.045F;
               break;
            case 3:
               y = (this.qy[i] + (float)t * 8.0E-4F * sp) % 5.0F;
               x += (float)Math.sin(t / 500.0 + i) * 0.15F;
               size = 0.05F;
               break;
            case 4:
               y = (this.qy[i] + (float)t * 0.0011F * sp) % 5.0F;
               x += (float)Math.sin(t / 300.0 + i) * 0.2F;
               size = 0.04F;
               c = rnd(i + (int)(t / 90L)) > 0.5F ? -12224 : -45040;
               break;
            default:
               y = this.qy[i] + (float)Math.sin(t / 1000.0 + i) * 0.3F;
               x = ((x + (float)t * 4.0E-4F * (i % 2 == 0 ? 1 : -1) + 13.0F) % 26.0F + 26.0F) % 26.0F - 13.0F;
               size = 0.06F;
               c = i % 2 == 0 ? -8388640 : -2068225;
         }

         if (this.proj(x, y, z)) {
            float k = this.fogK(z);
            float tw = this.kind != 0 && this.kind != 3 ? 1.0F : 0.6F + 0.4F * (float)Math.sin(t / 200.0 + i);
            int s = Math.max(1, Math.round(this.PS * size));
            if (!(this.PX < -4.0F) && !(this.PX > w + 4) && !(this.PY < -4.0F) && !(this.PY > h + 4)) {
               if (this.kind == 5 && s >= 2) {
                  poly(g, a(c, 0.75F * (1.0F - k)), this.PX, this.PY - s, this.PX + s, this.PY, this.PX, this.PY + s, this.PX - s, this.PY);
               } else {
                  g.fill((int)this.PX, (int)this.PY, (int)this.PX + s, (int)this.PY + s, a(c, 0.85F * tw * (1.0F - k)));
                  if (s >= 3 && (this.kind == 0 || this.kind == 4)) {
                     glow(g, this.PX + s / 2.0F, this.PY + s / 2.0F, s * 2.2F, c, (int)(50.0F * (1.0F - k)));
                  }
               }
            }
         }
      }
   }

   private void groundFog(GuiGraphicsExtractor g, int w, int h, long t) {
      for (int i = 0; i < 7; i++) {
         float x = ((float)t / (18.0F + i * 5) + rnd(i + 700) * w * 2.0F) % (w + 400) - 200.0F;
         float y = this.horS + (h - this.horS) * (0.25F + rnd(i + 701) * 0.65F);
         glow2(g, x, y, 180.0F + rnd(i + 702) * 140.0F, 20.0F + rnd(i + 703) * 14.0F, -7350104, 48);
      }
   }

   private void vignette(GuiGraphicsExtractor g, int w, int h) {
      int sw = Math.max(1, w / 36);

      for (int i = 0; i < 8; i++) {
         g.fill(0, 0, sw * (i + 1), h, a(-16777216, 16));
         g.fill(w - sw * (i + 1), 0, w, h, a(-16777216, 16));
      }

      g.fillGradient(0, 0, w, h / 4, a(-16777216, 144), a(-16777216, 0));
      g.fillGradient(0, h * 3 / 4, w, h, a(-16777216, 0), a(-16777216, 144));
   }

   private void summonFx(GuiGraphicsExtractor g, int w, int h, long t, float sp) {
      float gone = t >= this.tOpen ? clamp((float)(t - this.tOpen) / 350.0F) : 0.0F;
      float vis = 1.0F - gone;
      switch (this.stage != null ? -1 : this.kind) {
         case -1:
            break;
         case 0:
            for (int j = 0; j < 8; j++) {
               double an = j * Math.PI / 4.0 + 0.3;
               float hx = (float)Math.cos(an) * 2.1F;
               float hz = 24.0F + (float)Math.sin(an) * 2.1F;
               if (this.proj(hx, 0.0F, hz)) {
                  float s = this.PS;
                  float X = this.PX;
                  float Y = this.PY;
                  float r = clamp(sp * 1.5F - j * 0.06F) * vis;
                  if (!(r <= 0.0F)) {
                     int arm = -11634108;
                     int dark = -13743576;
                     float ah = 0.95F * r * s;
                     g.fill((int)(X - 0.07F * s), (int)(Y - ah), (int)(X + 0.07F * s) + 1, (int)Y, arm);
                     g.fill((int)(X - 0.07F * s), (int)(Y - ah * 0.5F), (int)(X + 0.07F * s) + 1, (int)(Y - ah * 0.4F), dark);
                     float curl = (float)Math.sin(t / 160.0 + j) * 0.05F * s;

                     for (int f = 0; f < 4; f++) {
                        float fx = X + (f - 1.5F) * 0.05F * s;
                        g.fill(
                           (int)fx,
                           (int)(Y - ah - 0.16F * s + (f != 0 && f != 3 ? 0.0F : 0.05F * s) + curl),
                           (int)(fx + Math.max(1.0F, 0.035F * s)),
                           (int)(Y - ah + 0.02F * s),
                           arm
                        );
                     }

                     for (int d = 0; d < 3; d++) {
                        g.fill(
                           (int)(X + (rnd(j * 9 + d) - 0.5F) * 0.6F * s),
                           (int)(Y - rnd(j * 9 + d + 4) * 0.15F * s),
                           (int)(X + (rnd(j * 9 + d) - 0.5F) * 0.6F * s) + 2,
                           (int)Y + 1,
                           -12965350
                        );
                     }
                  }
               }
            }
            break;
         case 1:
            float sy = -40.0F + (this.icy - 50.0F + 40.0F) * easeOut(sp);
            float sx = this.icx + (float)Math.sin(t / 600.0) * 6.0F;
            if (!(vis <= 0.0F)) {
               line(g, sx, -10.0F, sx, sy, 1.0F, a(-1515304, 0.7F * vis));
               float R = h * 0.035F;

               for (int l = 0; l < 8; l++) {
                  float side = l < 4 ? -1.0F : 1.0F;
                  float li = l % 4;
                  float wig = (float)Math.sin(t / 90.0 + l) * 0.25F;
                  float kx = sx + side * R * (1.3F + li * 0.15F);
                  float ky = sy - R * (0.7F - li * 0.35F) + wig * R;
                  float fx = sx + side * R * (2.2F + li * 0.1F);
                  float fy = sy + R * (0.3F + li * 0.45F);
                  line(g, sx, sy, kx, ky, 2.0F, a(-15069684, vis));
                  line(g, kx, ky, fx, fy, 2.0F, a(-15069684, vis));
               }

               ellipse(g, sx, sy + R * 0.4F, R * 1.1F, R * 1.3F, a(-14544369, vis));
               ellipse(g, sx, sy - R * 0.8F, R * 0.7F, R * 0.55F, a(-15069684, vis));
               g.fill((int)(sx - R * 0.5F), (int)(sy + R * 0.1F), (int)(sx + R * 0.5F), (int)(sy + R * 0.25F), a(-5031366, vis));

               for (int e = 0; e < 4; e++) {
                  g.fill(
                     (int)(sx - R * 0.45F + e * R * 0.28F),
                     (int)(sy - R * 0.9F),
                     (int)(sx - R * 0.45F + e * R * 0.28F) + 2,
                     (int)(sy - R * 0.9F) + 2,
                     a(-57312, vis)
                  );
               }
            }
            break;
         case 2:
            for (int j = 0; j < 12; j++) {
               double an = j * Math.PI * 2.0 / 12.0 + t / 4000.0;
               float R = 6.5F - 3.2F * easeOut(sp);
               float ex = (float)Math.cos(an) * R;
               float ez = 24.0F + (float)Math.sin(an) * R;
               if (this.proj(ex, 0.55F, ez)) {
                  boolean blink = Math.sin(t / 500.0 + j * 1.9) > 0.92;
                  if (!blink) {
                     float al = clamp(sp * 2.0F - j * 0.08F) * vis;
                     glow(g, this.PX, this.PY, this.PS * 0.25F, -8080, (int)(60.0F * al));
                     int es = Math.max(1, (int)(this.PS * 0.06F));
                     g.fill((int)(this.PX - this.PS * 0.12F), (int)this.PY, (int)(this.PX - this.PS * 0.12F) + es, (int)this.PY + es, a(-8080, al));
                     g.fill((int)(this.PX + this.PS * 0.06F), (int)this.PY, (int)(this.PX + this.PS * 0.06F) + es, (int)this.PY + es, a(-8080, al));
                  }
               }
            }
            break;
         case 3:
            for (int i = 0; i < 64; i += 3) {
               if (this.pv[i] != 3) {
                  float th = 3.0F + this.ph[i] * 4.0F;
                  if (this.proj(this.px[i], th + 0.6F, this.pz[i])) {
                     float x0 = this.PX;
                     float y0 = this.PY;
                     float on = clamp(sp * 2.2F - i % 9 * 0.1F) * vis;
                     if (!(on <= 0.0F)) {
                        line(g, x0, y0, this.icx, this.icy, 5.0F, a(-33824, 0.25F * on));
                        line(g, x0, y0, this.icx, this.icy, 1.5F, a(-7937, 0.85F * on));
                     }
                  }
               }
            }

            if (this.proj(0.0F, 1.0F, 24.0F)) {
               float bw = this.PS * 0.35F * sp * vis;
               g.fillGradient((int)(this.PX - bw), 0, (int)(this.PX + bw), (int)this.PY, a(-2065409, 0), a(-2065409, 0.6F * sp * vis));
            }
            break;
         case 4:
            for (int j = 0; j < 6; j++) {
               double an = j * Math.PI / 3.0 + t / 3000.0;
               if (this.proj((float)Math.cos(an) * 2.6F, 0.0F, 24.0F + (float)Math.sin(an) * 2.6F)) {
                  flame(g, this.PX, this.PY, 0.35F * this.PS, (0.4F + sp * 3.2F) * this.PS, t, j, clamp(sp * 1.8F) * vis);
               }
            }
            break;
         default:
            float hgt = easeOut(sp) * h * 0.42F * vis;
            float wd = sp * sp * h * 0.06F * vis;
            if (!(hgt < 2.0F)) {
               glow(g, this.icx, this.icy, wd * 4.0F + 10.0F, -49056, (int)(90.0F * vis));
               int rows = 40;

               for (int r = 0; r < rows; r++) {
                  float v = (r + 0.5F) / rows * 2.0F - 1.0F;
                  float hw = wd * (1.0F - (float)Math.pow(Math.abs(v), 1.5)) * (0.6F + 0.4F * rnd(r + (int)(t / 70L)));
                  float yy = this.icy + v * hgt / 2.0F;
                  float xo = (rnd(r * 3 + 11) - 0.5F) * wd * 0.8F;
                  int ry = Math.max(1, (int)(hgt / rows) + 1);
                  g.fill((int)(this.icx + xo - hw - 2.0F), (int)yy, (int)(this.icx + xo + hw + 2.0F), (int)yy + ry, a(-49056, 0.8F * vis));
                  g.fill((int)(this.icx + xo - hw), (int)yy, (int)(this.icx + xo + hw), (int)yy + ry, a(-1507334, vis));
               }
            }
      }

      if (t < this.tOpen) {
         int n = this.golden ? 70 : 48;

         for (int i = 0; i < n; i++) {
            float ph = ((float)t / 900.0F + rnd(i + 4000)) % 1.0F;
            float rr = (1.0F - ph) * Math.max(w, h) * 0.55F * (0.6F + 0.4F * rnd(i + 4001));
            double an = rnd(i + 4002) * Math.PI * 2.0 + ph * 3.5;
            float x = this.icx + (float)Math.cos(an) * rr;
            float y = this.icy + (float)Math.sin(an) * rr * 0.7F;
            int c = this.golden ? Theme.gold(i * 0.05 + t / 600.0) : this.lk.glow;
            int s = 1 + (int)(ph * 2.0F);
            g.fill((int)x, (int)y, (int)x + s, (int)y + s, a(c, sp * (0.3F + 0.7F * ph)));
         }
      }
   }

   private float beat(long t) {
      float b = 0.0F;

      for (long m : new long[]{this.tDark + 250L, this.tDark + 900L, this.tDark + 1400L, this.tDark + 1720L}) {
         float d = (float)(t - m) / 260.0F;
         if (d >= 0.0F && d < 1.0F) {
            b = Math.max(b, 1.0F - d);
         }
      }

      return b;
   }

   private void darkPhase(GuiGraphicsExtractor g, int w, int h, long t) {
      float in = clamp((float)(t - this.tDark) / 450.0F);
      float out = t >= this.tAct ? clamp((float)(t - this.tAct) / 80.0F) : 0.0F;
      float dark = in * (1.0F - out);
      g.fill(0, 0, w, h, a(-16777216, 0.9F * dark));
      float b = this.beat(t);
      glow(
         g,
         this.icx,
         this.icy,
         30.0F + 60.0F * b + 40.0F * clamp((float)(t - this.tDark) / (float)(this.tAct - this.tDark)),
         -14288,
         (int)((60.0F + 140.0F * b) * dark)
      );
      g.fillGradient(0, 0, w, h / 3, a(-8781824, 0.35F * b * dark), 0);
      g.fillGradient(0, h * 2 / 3, w, h, 0, a(-8781824, 0.35F * b * dark));
      float cr = clamp((float)(t - (this.tAct - 550L)) / 550.0F);
      if (cr > 0.0F) {
         for (int i = 0; i < 11; i++) {
            double an = rnd(i + 5000) * Math.PI * 2.0;
            float len = cr * Math.max(w, h) * (0.35F + 0.4F * rnd(i + 5001));
            float lx = this.icx;
            float ly = this.icy;

            for (int sgm = 1; sgm <= 7; sgm++) {
               float f = sgm / 7.0F;
               double a2 = an + (rnd(i * 13 + sgm) - 0.5F) * 0.7F;
               float nx = this.icx + (float)Math.cos(a2) * len * f;
               float ny = this.icy + (float)Math.sin(a2) * len * f;
               line(g, lx, ly, nx, ny, 5.0F, a(-14288, 0.3F * dark));
               line(g, lx, ly, nx, ny, 1.5F, a(-2880, dark));
               lx = nx;
               ly = ny;
            }
         }
      }

      if (t < this.tAct) {
         this.text(g, "· · ·", w / 2.0F, this.icy + 60.0F, 2.0F, a(-5728, 0.6F * in * (0.5F + 0.5F * b)));
      }
   }

   private void iris(GuiGraphicsExtractor g, int w, int h, long t) {
      float f = easeOut((float)t / 650.0F);
      float cx = w / 2.0F;
      float cy = h * 0.45F;
      float r = f * (float)Math.hypot(w, h) * 0.62F;
      int c = -16777216;

      for (int y = 0; y < h; y += 2) {
         float dy = y + 1 - cy;
         if (Math.abs(dy) >= r) {
            g.fill(0, y, w, y + 2, c);
         } else {
            float hw = (float)Math.sqrt(r * r - dy * dy);
            g.fill(0, y, Math.max(0, (int)(cx - hw)), y + 2, c);
            g.fill(Math.min(w, (int)(cx + hw)), y, w, y + 2, c);
         }
      }

      ring(g, cx, cy, r, r, 3.0F, a(this.golden ? -11702 : this.lk.glow, 0.8F * (1.0F - f)));
      g.fill(0, 0, w, h, a(-1, 0.5F * (1.0F - clamp((float)t / 180.0F))));
   }

   private void titleCard(GuiGraphicsExtractor g, int w, int h, long t) {
      long tt = t - 650L - 150L;
      if (tt >= 0L) {
         float al = clamp((float)tt / 350.0F) * (1.0F - clamp((float)(tt - 1900L) / 450.0F));
         if (!(al <= 0.0F)) {
            StringBuilder sb = new StringBuilder();

            for (char ch : this.lk.place().toUpperCase(Locale.ROOT).toCharArray()) {
               sb.append(ch).append(' ');
            }

            String s = sb.toString().trim();
            float y = h * 0.17F + (1.0F - easeOut(clamp((float)tt / 500.0F))) * 10.0F;
            this.text(g, s, w / 2.0F, y, 2.2F, a(-1, al));
            float lw = this.font.width(s) * 2.2F * easeOut(clamp((float)tt / 700.0F)) / 2.0F;
            g.fill((int)(w / 2.0F - lw), (int)(y + 24.0F), (int)(w / 2.0F + lw), (int)(y + 25.0F), a(this.lk.glow, al));
            this.text(g, this.dispName().toUpperCase(Locale.ROOT), w / 2.0F, y + 31.0F, 1.0F, a(this.dispColor(), al * 0.9F));
         }
      }
   }

   private void flashes(GuiGraphicsExtractor g, int w, int h, long t) {
      if (t >= this.tRev) {
         long rt = t - this.tRev;
         if (rt < 650L) {
            float f = 1.0F - (float)rt / 650.0F;
            g.fill(0, 0, w, h, a(this.golden ? -4176 : -1, f * f));
         }

         int rings = this.golden ? 3 : 2;

         for (int k = 0; k < rings; k++) {
            float f = (float)(rt - k * 170) / 900.0F;
            if (!(f < 0.0F) && !(f > 1.0F)) {
               float r = easeOut(f) * Math.max(w, h) * 0.85F;
               ring(
                  g,
                  this.cardX,
                  this.cardY,
                  r,
                  r * 0.92F,
                  4.0F * (1.0F - f) + 1.0F,
                  a(this.golden ? -11702 : Theme.hue(k * 0.3 + t / 2000.0), 0.85F * (1.0F - f))
               );
            }
         }

         if (this.golden && t < this.tCol + 400L) {
            for (long b : BOLTS) {
               long d = rt - b;
               if (d >= 0L && d <= 200L) {
                  float al = 1.0F - (float)d / 200.0F;
                  float sx = w * (0.15F + 0.7F * rnd((int)b + 6000));
                  float sy = -5.0F;

                  for (int sgm = 1; sgm <= 12; sgm++) {
                     float f = sgm / 12.0F;
                     float nx = sx + (this.cardX - sx) * f + (sgm < 12 ? (rnd((int)b * 31 + sgm) - 0.5F) * 50.0F : 0.0F);
                     float ny = sy + (this.cardY - this.cardH / 2.0F - sy) * f;
                     float lx = sx + (this.cardX - sx) * (sgm - 1) / 12.0F + (sgm > 1 ? (rnd((int)b * 31 + sgm - 1) - 0.5F) * 50.0F : 0.0F);
                     float ly = sy + (this.cardY - this.cardH / 2.0F - sy) * (sgm - 1) / 12.0F;
                     line(g, lx, ly, nx, ny, 8.0F, a(-8080, 0.35F * al));
                     line(g, lx, ly, nx, ny, 2.5F, a(-1, al));
                  }

                  g.fill(0, 0, w, h, a(-2880, 0.25F * al));
               }
            }
         }
      }
   }

   private float[] upgrades() {
      return this.golden ? new float[]{0.33F, 0.7F} : new float[]{0.5F};
   }

   private int meteorColor(float f, long t) {
      if (this.golden) {
         return f < 0.33F ? -7358209 : (f < 0.7F ? -3642369 : Theme.gold(t / 500.0));
      } else {
         return f < 0.5F ? -7358209 : Theme.hue(t / 900.0);
      }
   }

   private float[] meteorAt(float e, int w, int h) {
      float x0 = w * 0.04F;
      float y0 = -h * 0.06F;
      float cx = w * 0.22F;
      float cy = h * 0.04F;
      float x1 = w / 2.0F;
      float y1 = h * 0.5F;
      if (this.proj(0.0F, 1.35F, 24.0F)) {
         x1 = this.PX;
         y1 = this.PY;
      }

      float u = 1.0F - e;
      return new float[]{u * u * x0 + 2.0F * u * e * cx + e * e * x1, u * u * y0 + 2.0F * u * e * cy + e * e * y1};
   }

   private void meteor(GuiGraphicsExtractor g, int w, int h, long t) {
      float f = clamp((float)(t - 1450L) / (float)(this.tSum - 1450L));
      float e = (float)Math.pow(f, 1.6);
      int mc = this.meteorColor(f, t);
      int segs = 30;
      float[] prev = null;

      for (int k = segs; k >= 0; k--) {
         float ek = e - k * 0.02F;
         if (!(ek < 0.0F)) {
            float[] p = this.meteorAt(ek, w, h);
            if (prev != null) {
               float q = 1.0F - (float)k / segs;
               line(g, prev[0], prev[1], p[0], p[1], 2.0F + 16.0F * q, a(mc, 0.18F * q));
               line(g, prev[0], prev[1], p[0], p[1], 1.0F + 5.0F * q, a(mix(mc, -1, q * 0.7F), 0.85F * q));
            }

            prev = p;
         }
      }

      for (int i = 0; i < 26; i++) {
         float back = rnd(i + 11000) * 0.25F;
         float es = e - back;
         if (!(es < 0.0F)) {
            float[] p = this.meteorAt(es, w, h);
            float age = back * 6.0F;
            float x = p[0] + (rnd(i + 11001) - 0.5F) * 30.0F * age;
            float y = p[1] + age * age * 40.0F;
            star(g, x, y, 1.0F + 2.0F * (1.0F - age / 1.5F), a(mc, 1.0F - age / 1.5F));
         }
      }

      float[] hd = this.meteorAt(e, w, h);
      glow(g, hd[0], hd[1], 34.0F, mc, 192);
      disc(g, hd[0], hd[1], 5.0F, -1);

      for (float u : this.upgrades()) {
         float d = (f - u) * (float)(this.tSum - 1450L) / 450.0F;
         if (d >= 0.0F && d < 1.0F) {
            ring(g, hd[0], hd[1], 10.0F + 90.0F * easeOut(d), 10.0F + 90.0F * easeOut(d), 3.0F * (1.0F - d) + 0.5F, a(mc, 1.0F - d));

            for (int s = 0; s < 10; s++) {
               double an = s * Math.PI / 5.0;
               float rr = 12.0F + 60.0F * easeOut(d);
               star(g, hd[0] + (float)Math.cos(an) * rr, hd[1] + (float)Math.sin(an) * rr, 3.0F, a(-1, 1.0F - d));
            }

            glow(g, hd[0], hd[1], 70.0F, mc, (int)(160.0F * (1.0F - d)));
         }
      }
   }

   private void box3(GuiGraphicsExtractor g, float[] X, float[] Y, float[] Z, int top, int side, int front, int back, int edge, float edgeW) {
      int[][] faces = new int[][]{{0, 2, 6, 4}, {1, 3, 7, 5}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 1, 3, 2}, {4, 5, 7, 6}};
      int[] cols = new int[]{side, side, back, top, front, back};
      float mx = 0.0F;
      float my = 0.0F;
      float mz = 0.0F;

      for (int i = 0; i < 8; i++) {
         mx += X[i];
         my += Y[i];
         mz += Z[i];
      }

      mx /= 8.0F;
      my /= 8.0F;
      mz /= 8.0F;
      float[] bc = new float[3];
      this.toCam(mx, my, mz, bc);

      for (int fi = 0; fi < 6; fi++) {
         int[] f = faces[fi];
         this.toCam(X[f[0]], Y[f[0]], Z[f[0]], this.ca);
         this.toCam(X[f[1]], Y[f[1]], Z[f[1]], this.cb);
         this.toCam(X[f[3]], Y[f[3]], Z[f[3]], this.cd);
         this.toCam(X[f[2]], Y[f[2]], Z[f[2]], this.cc);
         float ux = this.cb[0] - this.ca[0];
         float uy = this.cb[1] - this.ca[1];
         float uz = this.cb[2] - this.ca[2];
         float vx = this.cd[0] - this.ca[0];
         float vy = this.cd[1] - this.ca[1];
         float vz = this.cd[2] - this.ca[2];
         float nx = uy * vz - uz * vy;
         float ny = uz * vx - ux * vz;
         float nz = ux * vy - uy * vx;
         float fcx = (this.ca[0] + this.cc[0]) / 2.0F;
         float fcy = (this.ca[1] + this.cc[1]) / 2.0F;
         float fcz = (this.ca[2] + this.cc[2]) / 2.0F;
         if (nx * (fcx - bc[0]) + ny * (fcy - bc[1]) + nz * (fcz - bc[2]) < 0.0F) {
            nx = -nx;
            ny = -ny;
            nz = -nz;
         }

         if (!(nx * -fcx + ny * -fcy + nz * -fcz <= 0.0F)) {
            float[] q = new float[8];
            boolean ok = true;

            for (int k = 0; k < 4; k++) {
               if (!this.proj(X[f[k]], Y[f[k]], Z[f[k]])) {
                  ok = false;
                  break;
               }

               q[2 * k] = this.PX;
               q[2 * k + 1] = this.PY;
            }

            if (ok) {
               float len = (float)Math.sqrt(nx * nx + ny * ny + nz * nz);
               float lit = 0.85F + 0.3F * Math.max(0.0F, ny / Math.max(1.0E-4F, len));
               poly(g, shade(cols[fi], lit), q);

               for (int k = 0; k < 4; k++) {
                  line(g, q[2 * k], q[2 * k + 1], q[(2 * k + 2) % 8], q[(2 * k + 3) % 8], edgeW, edge);
               }
            }
         }
      }
   }

   private void chest(GuiGraphicsExtractor g, long t, float sp) {
      if (t >= this.tSum) {
         float land = clamp((float)(t - this.tSum) / 450.0F);
         float sq = land < 1.0F ? 1.0F - 0.32F * (float)Math.sin(land * Math.PI * 2.3) * (1.0F - land) : 1.0F;
         float kn = this.knock(t);
         int fr = (int)(t / 28L);
         float jx = (rnd(fr) - 0.5F) * 0.09F * kn;
         float jz = (rnd(fr + 5) - 0.5F) * 0.06F * kn;
         float by = 0.95F + kn * 0.07F;
         float hw = 0.72F;
         float hd = 0.5F;
         float bh = 0.6171429F * sq;
         float lh = 0.3497143F * sq;
         int trim = tierColor(Math.max(1, this.tierNow(t)), t);
         float th = t < this.tOpen
            ? kn * 0.16F + (this.golden && t >= this.tDark ? 0.05F * this.beat(t) : 0.0F)
            : 1.95F * easeOutBack(clamp((float)(t - this.tOpen) / 380.0F));
         float hy = by + bh;
         Voxel.Model cm = this.golden && this.tierNow(t) >= 5 ? this.chestG : this.chestM;
         cm.sy = sq;
         cm.p("lid").rx = th;
         int tc = a(mix(trim, -1, 0.15F + 0.35F * kn), 1.0F);

         for (int i = 0; i < 4; i++) {
            cm.p("post" + i).col = tc;
         }

         cm.p("lidBand").col = tc;
         cm.p("lidTop").col = tc;
         cm.p("gemL").col = mix(trim, -1, 0.3F);
         cm.p("inner").hide = th < 0.35F;
         cm.p("inner").col = this.golden ? -8080 : mix(trim, -1, 0.5F);
         Voxel.draw(g, cm, this.vcam, this.fS, this.cxS, this.horS, jx, by, 24.0F + jz, 0.0F, 0.10285715F, this.vl, -1.0F, 0, null);
         lh += 0.0F;
         float leak = t < this.tOpen ? Math.max(sp * sp, kn * 0.8F) : 0.0F;
         if (leak > 0.02F && this.proj(jx, hy, 24.0F - hd + jz)) {
            float sx = this.PX;
            float sy = this.PY;
            float s2 = this.PS;
            int lc = this.golden ? -8080 : trim;
            glow(g, sx, sy, s2 * (0.5F + 0.9F * leak), lc, (int)(170.0F * leak));
            g.fill((int)(sx - s2 * hw), (int)sy - 1, (int)(sx + s2 * hw), (int)sy + 1, a(-1, leak));

            for (int r = 0; r < 9; r++) {
               float rx = sx + (r - 4) * s2 * hw / 4.5F;
               float fl = 0.5F + 0.5F * (float)Math.sin(t / 60.0 + r * 1.7);
               float len = s2 * (0.4F + 1.6F * leak) * (0.6F + 0.4F * fl);
               line(g, rx, sy, rx + (r - 4) * s2 * 0.12F * leak, sy - len, 1.5F + 2.0F * leak, a(lc, 0.5F * leak * fl));
            }
         }

         if (this.golden) {
            this.chainsFx(g, t, jx, by, bh + lh, hw, hd, jz);
         }

         if (t >= this.tOpen && this.proj(jx, hy, 24.0F + jz)) {
            float o = clamp((float)(t - this.tOpen) / 250.0F);
            float fade = t > this.tName + 400L ? 1.0F - clamp((float)(t - this.tName - 400L) / 1200.0F) * 0.5F : 1.0F;
            float bw = this.PS * 0.95F * (0.4F + 0.6F * easeOutBack(o));
            int lc = this.golden ? -11702 : trim;
            g.fillGradient((int)(this.PX - bw), 0, (int)(this.PX + bw), (int)this.PY, a(lc, 0), a(lc, 0.55F * o * fade));
            g.fillGradient((int)(this.PX - bw * 0.35F), 0, (int)(this.PX + bw * 0.35F), (int)this.PY, a(-1, 0), a(-1, 0.8F * o * fade));
            glow(g, this.PX, this.PY, bw * 2.2F, lc, (int)(200.0F * o * fade));

            for (int i = 0; i < 30; i++) {
               float ph = ((float)(t - this.tOpen) / 1100.0F + rnd(i + 12000)) % 1.0F;
               float x = this.PX + (rnd(i + 12001) - 0.5F) * bw * 2.0F * (0.3F + ph);
               float y = this.PY - ph * this.PS * 4.0F;
               star(g, x, y, 1.0F + 2.0F * (1.0F - ph), a(this.golden ? Theme.gold(i * 0.1) : Theme.hue(i / 30.0), (1.0F - ph) * fade));
            }
         }
      }
   }

   private void quadZ(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float z, int c) {
      float[] q = new float[8];
      float[][] p = new float[][]{{x0, y0}, {x1, y0}, {x1, y1}, {x0, y1}};

      for (int i = 0; i < 4; i++) {
         if (!this.proj(p[i][0], p[i][1], z)) {
            return;
         }

         q[2 * i] = this.PX;
         q[2 * i + 1] = this.PY;
      }

      poly(g, c, q);
   }

   private void chainsFx(GuiGraphicsExtractor g, long t, float jx, float by, float hgt, float hw, float hd, float jz) {
      float z = 24.0F - hd - 0.05F + jz;
      float[][] ends = new float[][]{
         {-hw - 0.1F, by + hgt + 0.05F, hw + 0.1F, by - 0.02F},
         {hw + 0.1F, by + hgt + 0.05F, -hw - 0.1F, by - 0.02F},
         {-hw - 0.15F, by + hgt * 0.55F, hw + 0.15F, by + hgt * 0.55F}
      };

      for (int ci = 0; ci < 3; ci++) {
         long br = this.chains[ci];
         float age = (float)(t - br) / 650.0F;
         if (!(age >= 1.0F)) {
            float[] e = ends[ci];
            int links = 11;

            for (int l = 0; l < links; l++) {
               float f = (l + 0.5F) / links;
               float x = jx + e[0] + (e[2] - e[0]) * f;
               float y = e[1] + (e[3] - e[1]) * f;
               float dx = 0.0F;
               float dy = 0.0F;
               if (age > 0.0F) {
                  float dir = f < 0.5F ? -1.0F : 1.0F;
                  dx = dir * age * (0.6F + rnd(ci * 31 + l)) * 1.4F;
                  dy = age * 0.8F - age * age * 3.5F;
               }

               if (this.proj(x + dx, y + dy, z)) {
                  float rs = this.PS * 0.06F;
                  int col1 = a(-8750458, age > 0.0F ? 1.0F - age : 1.0F);
                  int col2 = a(-3487016, age > 0.0F ? 1.0F - age : 1.0F);
                  if (l % 2 == 0) {
                     ellipse(g, this.PX, this.PY, rs * 1.5F, rs, col1);
                     ellipse(g, this.PX, this.PY - rs * 0.3F, rs * 0.9F, rs * 0.35F, col2);
                  } else {
                     ellipse(g, this.PX, this.PY, rs * 0.7F, rs * 1.3F, col1);
                     g.fill((int)this.PX, (int)(this.PY - rs), (int)this.PX + 1, (int)(this.PY + rs), col2);
                  }
               }
            }

            if (age >= 0.0F && age < 0.5F) {
               float mxw = jx + (e[0] + e[2]) / 2.0F;
               float myw = (e[1] + e[3]) / 2.0F;
               if (this.proj(mxw, myw, z)) {
                  glow(g, this.PX, this.PY, this.PS * 1.2F, -8080, (int)(220.0F * (1.0F - age * 2.0F)));

                  for (int s = 0; s < 12; s++) {
                     double an = s * Math.PI / 6.0;
                     float rr = this.PS * 1.6F * age * 2.0F;
                     star(g, this.PX + (float)Math.cos(an) * rr, this.PY + (float)Math.sin(an) * rr, 3.0F, a(-3408, 1.0F - age * 2.0F));
                  }
               }
            }
         }
      }
   }

   private void cardGeom(int w, int h) {
      this.cardH = Math.min(h * 0.46F, 200.0F);
      this.cardW = this.cardH * 0.7F;
      this.cardX = w / 2.0F;
      this.cardY = h * 0.47F;
   }

   private void card(GuiGraphicsExtractor g, int w, int h, long t) {
      float rise = easeOutBack(clamp((float)(t - this.tOpen - 150L) / 750.0F));
      float sx0 = this.icx;
      float sy0 = this.icy + 20.0F;
      float[] src = this.floor > 0 ? this.dropSrc() : new float[]{0.0F, 1.75F, 24.0F};
      if (this.proj(src[0], src[1], src[2])) {
         sx0 = this.PX;
         sy0 = this.PY;
      }

      float x = sx0 + (this.cardX - sx0) * rise;
      float y = sy0 + (this.cardY - sy0) * rise + (float)Math.sin(t / 520.0) * 2.5F;
      float sc = 0.1F + 0.9F * clamp(rise);
      if (t >= this.tCol) {
         this.shards(g, x, y, t);
      } else if (!(sc <= 0.01F)) {
         float fa = clamp((float)(t - this.tFlip) / (float)(this.tRev - this.tFlip));
         float wob = fa <= 0.0F ? 0.16F * (float)Math.sin(t / 380.0) * clamp((float)(t - this.tOpen - 900L) / 500.0F) : 0.0F;
         float ang = (float)(Math.PI * easeInOut(fa)) + wob;
         float sx = (float)Math.cos(ang);
         boolean front = ang > Math.PI / 2;
         float charge = clamp((float)(t - (this.tFlip - 650L)) / 650.0F) * (fa < 1.0F ? 1 : 0);
         if (charge > 0.0F && fa <= 0.0F) {
            sc *= 1.0F + 0.025F * (float)Math.sin(t / 30.0) * charge;
         }

         int rc = this.golden ? Theme.gold(t / 700.0) : Theme.hue(t / 1800.0);
         glow(g, x, y, this.cardH * 0.85F * sc, rc, (int)((70.0F + 150.0F * charge + (front ? 120 : 0)) * Math.min(1.0F, sc)));
         if (charge > 0.0F) {
            for (int i = 0; i < 16; i++) {
               double an = i * Math.PI / 8.0 + t / 900.0;
               float len = this.cardH * (0.6F + 0.5F * charge) * (0.7F + 0.3F * (float)Math.sin(t / 70.0 + i));
               line(g, x, y, x + (float)Math.cos(an) * len, y + (float)Math.sin(an) * len, 2.0F + 3.0F * charge, a(rc, 0.35F * charge));
            }
         }

         g.pose().pushMatrix();
         g.pose().translate(x, y);
         g.pose().scale(Math.max(0.02F, Math.abs(sx)) * sc, sc);
         if (front) {
            this.cardFront(g, t, rc);
         } else {
            this.cardBack(g, t, rc, charge);
         }

         g.pose().popMatrix();
         if (front) {
            this.showItem(g, x, y - this.cardH * 0.1F * sc, this.cardH * 0.46F * sc, t);
         }
      }
   }

   private int knockN(long t) {
      int n = 0;

      for (long m : this.neo ? this.tierAt : this.knocks) {
         if (t >= m) {
            n++;
         }
      }

      return n;
   }

   // ===================================================================== Slayer-Ablauf (neo, 5.0.62)

   private static ItemStack coinStack;

   private static ItemStack coin() {
      if (coinStack == null || coinStack.isEmpty()) {
         coinStack = net.skynet.common.Chrome.stack(Items.GOLD_NUGGET);
      }
      return coinStack;
   }
   private static final int GOLD = 0xFFFFC832;

   /** 3D-Item (Pixel-Extrusion / Kopf-Würfel); solange es lädt: flach, aber nie unsichtbar (min. 30 % Breite). */
   private void drawItem3D(GuiGraphicsExtractor g, float cx, float cy, float s, float yaw, float pitch, float roll, float alpha, int rim, float rimK, long t) {
      if (this.item3d == null) {
         this.item3d = Item3D.of(this.id, this.name);
      }

      if (this.item3d.draw(g, cx, cy, s, yaw, pitch, roll, alpha, rim, rimK, t)) {
         return;
      }

      float c = (float)Math.cos(yaw);
      int is = Math.max(8, Math.round(s));
      g.pose().pushMatrix();
      g.pose().translate(cx, cy);
      g.pose().rotate(roll);
      g.pose().scale(Math.max(0.3F, Math.abs(c)), 1.0F);
      ItemTex.draw(g, this.id, this.name, -is / 2, -is / 2, is, this.col);
      g.pose().popMatrix();
   }

   private int stageNow(long t) {
      int n = 0;

      for (long m : this.tierAt) {
         if (t >= m) {
            n++;
         }
      }

      return n;
   }

   private int stageCol(int s) {
      if (s <= 0) {
         return 0xFFCFE0FF;
      } else {
         return this.golden && s > this.starAt.length ? GOLD : SkyItems.rankColor(Math.min(4, s)) | 0xFF000000;
      }
   }

   /** Ziel der Upgrade-Ladung: nächste Seltenheit, ab RNGesus Gold. */
   private int nextCol() {
      int s = this.starAt.length;
      return this.golden || s >= 4 ? GOLD : SkyItems.rankColor(s + 1) | 0xFF000000;
   }

   private String nextName() {
      int s = this.starAt.length;
      return this.golden || s >= 4 ? TIER[5] : TIER[s + 1];
   }

   private float chargeF(long t) {
      if (t < this.tCharge) {
         return 0.0F;
      } else if (t >= this.tVerdict) {
         return this.chargeTo;
      } else {
         float u = (float)(t - this.tCharge) / (float)Math.max(1L, this.tVerdict - this.tCharge);
         return this.chargeTo * (u < 0.85F ? easeOut(u / 0.85F) * 0.92F : 0.92F + 0.08F * (u - 0.85F) / 0.15F);
      }
   }

   /** Herzschlag während der Ladung (beschleunigt). */
   private float chargeBeat(long t) {
      float k = 0.0F;
      double iv = 520.0;

      for (double m = this.tCharge; m < this.tVerdict; m += iv) {
         float d = (float)(t - m) / 220.0F;
         if (d >= 0.0F && d < 1.0F) {
            k = Math.max(k, 1.0F - d);
         }

         iv = Math.max(130.0, iv * 0.8);
      }

      return k;
   }

   private int beamCol(long t) {
      int c = this.stageCol(this.stageNow(t));
      if (t >= this.tCharge && t < this.tVerdict) {
         float f = clamp((float)(t - this.tCharge) / (float)Math.max(1L, this.tVerdict - this.tCharge));
         if (rnd((int)(t / 45L) + 31000) < f * 0.75F) {
            c = this.nextCol();
         }
      }

      return c;
   }

   /** Relikt statt Kiste: Lichtsäule in Seltenheitsfarbe, Helix-Funken, rotierender Kristall, Energie bei der Ladung. */
   private void relic(GuiGraphicsExtractor g, long t) {
      if (t >= this.tOpen || t < this.tSum - 400L) {
         return;
      }

      int c = this.beamCol(t);
      int st = this.stageNow(t);
      float in = easeOut(clamp((float)(t - this.tSum + 400L) / 1400.0F));
      float charge = clamp((float)(t - this.tCharge) / (float)Math.max(1L, this.tVerdict - this.tCharge));
      float pre = t >= this.tVerdict ? clamp((float)(t - this.tVerdict) / (float)Math.max(1L, this.tOpen - this.tVerdict)) : 0.0F;
      boolean broke = !this.golden && t >= this.tVerdict;
      float beat = Math.max(this.knock(t), this.chargeBeat(t));
      if (this.proj(0.0F, 0.02F, 24.0F)) {
         float bx = this.PX;
         float by = this.PY;
         float ps = this.PS;
         if (this.proj(0.0F, 16.0F, 24.0F)) {
            float tx = this.PX;
            float ty = this.PY;
            float wd = ps * (0.16F + 0.05F * st + 0.22F * charge + (broke ? -0.1F * pre : 0.45F * pre) + 0.2F * beat) * in;
            if (broke) {
               wd *= rnd((int)(t / 40L) + 32000) < 0.3F ? 0.3F : 1.0F;
            }

            glow2(g, bx, (by + ty) / 2.0F, wd * 3.4F + 2.0F, Math.abs(by - ty) * 0.6F, c, (int)(80.0F * in + 70.0F * beat));
            line(g, bx, by, tx, ty, wd, a(c, 0.5F * in));
            line(g, bx, by, tx, ty, Math.max(1.0F, wd * 0.33F), a(-1, 0.85F * in));
         }

         glow2(g, bx, by, ps * (2.4F + beat), ps * 0.55F, c, (int)(150.0F * in));
         ring(g, bx, by, ps * (1.0F + 1.6F * (1.0F - beat)), ps * 0.25F * (1.0F + 1.6F * (1.0F - beat)), 1.5F, a(c, 0.8F * beat));
      }

      for (int i = 0; i < 30; i++) {
         float ph = ((float)t / (1500.0F - 500.0F * charge) + rnd(i + 21000)) % 1.0F;
         double an = i * 0.9 + t / (520.0 - 300.0 * charge);
         float r = 0.5F + 0.3F * rnd(i + 21100) + 0.15F * (float)Math.sin(ph * 6.0F);
         if (this.proj((float)Math.cos(an) * r, ph * 5.5F, 24.0F + (float)Math.sin(an) * r)) {
            star(g, this.PX, this.PY, Math.max(1.0F, (1.0F - ph) * this.PS * 0.06F), a(i % 4 == 0 ? -1 : c, (1.0F - ph) * in));
         }
      }

      float cyw = 1.7F + 0.08F * (float)Math.sin(t / 400.0);
      float R = (0.26F + 0.05F * st + 0.16F * charge + (broke ? -0.1F : 0.4F) * pre) * in;
      if (broke) {
         R *= 1.0F - 0.3F * clamp((float)(t - this.tVerdict) / 200.0F);
      }

      float yaw = (float)(t / 600.0 + charge * charge * 9.0 + (this.golden ? pre * pre * 14.0 : 0.0));
      float[][] v = {{R, 0, 0}, {-R, 0, 0}, {0, R * 1.6F, 0}, {0, -R * 1.6F, 0}, {0, 0, R}, {0, 0, -R}};
      float[] sx = new float[6];
      float[] sy = new float[6];
      float[] sz = new float[6];

      for (int i = 0; i < 6; i++) {
         float x = v[i][0] * (float)Math.cos(yaw) - v[i][2] * (float)Math.sin(yaw);
         float z = v[i][0] * (float)Math.sin(yaw) + v[i][2] * (float)Math.cos(yaw);
         if (!this.proj(x, cyw + v[i][1], 24.0F + z)) {
            return;
         }

         sx[i] = this.PX;
         sy[i] = this.PY;
         sz[i] = z;
      }

      this.proj(0.0F, cyw, 24.0F);
      float ccx = this.PX;
      float ccy = this.PY;
      float cps = this.PS;
      glow(g, ccx, ccy, cps * R * (4.0F + 3.0F * beat), c, (int)(170.0F * in + 80.0F * beat));
      int[][] tri = {{0, 2, 4}, {4, 2, 1}, {1, 2, 5}, {5, 2, 0}, {0, 3, 4}, {4, 3, 1}, {1, 3, 5}, {5, 3, 0}};
      Integer[] ord = {0, 1, 2, 3, 4, 5, 6, 7};
      float[] fz = new float[8];

      for (int i = 0; i < 8; i++) {
         fz[i] = sz[tri[i][0]] + sz[tri[i][1]] + sz[tri[i][2]];
      }

      java.util.Arrays.sort(ord, (p, q) -> Float.compare(fz[q], fz[p]));

      for (int k = 0; k < 8; k++) {
         int[] f = tri[ord[k]];
         float lit = 0.55F + 0.45F * (float)Math.sin(yaw + ord[k] * 0.8F) * (ord[k] < 4 ? 1.0F : 0.6F);
         int fc = mix(shade(c, 0.45F + 0.6F * lit), -1, 0.15F + 0.35F * beat);
         poly(g, a(fc, 0.92F * in), sx[f[0]], sy[f[0]], sx[f[1]], sy[f[1]], sx[f[2]], sy[f[2]]);
      }

      for (int k = 0; k < 8; k++) {
         int[] f = tri[k];
         line(g, sx[f[0]], sy[f[0]], sx[f[1]], sy[f[1]], 1.0F, a(-1, 0.35F * in));
      }

      if (charge > 0.0F && t < this.tVerdict) {
         for (int i = 0; i < 22; i++) {
            float u = ((float)t / (420.0F - 200.0F * charge) + rnd(i + 22000)) % 1.0F;
            double an = rnd(i + 22100) * Math.PI * 2.0;
            float d = (1.0F - u) * cps * 3.2F;
            float x0 = ccx + (float)Math.cos(an) * d;
            float y0 = ccy + (float)Math.sin(an) * d * 0.7F;
            float x1 = ccx + (float)Math.cos(an) * d * 0.7F;
            float y1 = ccy + (float)Math.sin(an) * d * 0.49F;
            line(g, x0, y0, x1, y1, 1.0F + charge * 1.5F, a(i % 3 == 0 ? -1 : this.nextCol(), u * charge));
         }
      }

      if (broke && t < this.tVerdict + 700L) {
         float f = (float)(t - this.tVerdict) / 700.0F;

         for (int i = 0; i < 18; i++) {
            double an = rnd(i + 23000) * Math.PI * 2.0;
            float d = easeOut(f) * cps * (1.0F + 2.0F * rnd(i + 23100));
            float px = ccx + (float)Math.cos(an) * d;
            float py = ccy + (float)Math.sin(an) * d + f * f * cps * 1.5F;
            poly(g, a(this.nextCol(), 1.0F - f), px, py - 2.0F, px + 2.0F, py, px, py + 3.0F, px - 2.0F, py);
         }
      }
   }

   /** Hinweis-Panels links (Slayer, Seltenheit, Wert) + Upgrade-Ladung unten (neues Bait). */
   private void clues(GuiGraphicsExtractor g, int w, int h, long t) {
      float fade = 1.0F - clamp((float)(t - this.tOpen) / 350.0F);
      float S = Math.max(0.7F, Math.min(1.6F, h / 300.0F));
      float pw = Math.max(150.0F, this.font.width(this.type.display) * 1.05F + 48.0F) * S;
      float ph = 36.0F * S;
      float x0 = w * 0.04F;
      float y0 = h * 0.2F;
      long c0 = this.tSum + 1000L;
      long[] at = {c0, this.starAt[0] - 300L, this.tVal};

      for (int p = 0; p < 2; p++) {
         if (t < at[p]) {
            continue;
         }

         float u = clamp((float)(t - at[p]) / 450.0F);
         float x = x0 - (1.0F - easeOutBack(u)) * (pw + 60.0F);
         float y = y0 + p * (ph + 8.0F * S);
         int acc = p == 0 ? this.type.color | 0xFF000000 : (p == 1 ? this.stageCol(this.stageNow(t)) : GOLD);
         this.panel(g, x, y, pw, ph, acc, fade, t - at[p], S);
         float tx = x + 10.0F * S;
         String title = p == 0 ? "SLAYER" : (p == 1 ? Theme.tr("SELTENHEIT", "RARITY") : Theme.tr("WERT", "VALUE"));
         this.textL(g, title, tx, y + 4.0F * S, 0.7F * S, a(acc, fade));
         if (p == 0) {
            int is = (int)(16.0F * S);
            ItemTex.draw(g, this.type.iconId, null, (int)tx, (int)(y + 14.0F * S), is, this.type.color);
            this.textL(g, this.type.display, tx + is + 5.0F * S, y + 17.0F * S, 1.05F * S, a(this.type.color | 0xFF000000, fade));
         } else if (p == 1) {
            this.stars(g, tx, y + 15.0F * S, S, t, fade);
         } else {
            int is = (int)(14.0F * S);
            g.pose().pushMatrix();
            g.pose().translate(tx, y + 15.0F * S);
            g.pose().scale(is / 16.0F, is / 16.0F);
            g.item(coin(), 0, 0);
            g.pose().popMatrix();
            long dt = t - at[p];
            String v = dt < 650L ? this.rollText(this.bracket(), t) : this.bracket();
            float pop = dt >= 650L && dt < 900L ? 1.0F + 0.4F * (1.0F - (dt - 650L) / 250.0F) : 1.0F;
            this.textL(g, v, tx + is + 5.0F * S, y + 17.0F * S, 1.1F * S * pop, a(dt < 650L ? -5592406 : GOLD, fade));
         }
      }

      for (int i = 0; i < this.tierAt.length; i++) {
         long dt = t - this.tierAt[i];
         if (dt >= 0L && dt < 450L) {
            float k = 1.0F - dt / 450.0F;
            float yy = y0 + ph + 8.0F * S + ph * 0.55F;
            glow2(g, w / 2.0F, yy, w * 0.6F * (0.4F + 0.6F * easeOut(1.0F - k)), 3.0F * S, this.stageCol(i + 1), (int)(230.0F * k * fade));
            glow2(g, w / 2.0F, yy, w * 0.4F, 1.0F * S, -1, (int)(200.0F * k * fade));
         }
      }

      if (t >= this.tCharge && t < this.tVerdict) {
         float f = clamp((float)(t - this.tCharge) / (float)Math.max(1L, this.tVerdict - this.tCharge));
         float R1 = Math.max(w, h) * 0.75F;
         int fr = (int)(t / 60L);

         for (int i = 0; i < 48; i++) {
            double an = rnd(fr * 53 + i) * Math.PI * 2.0;
            float r2 = R1 * (0.45F + 0.3F * rnd(fr * 53 + i + 7) - 0.15F * f);
            line(
               g,
               w / 2.0F + (float)Math.cos(an) * R1,
               h / 2.0F + (float)Math.sin(an) * R1,
               w / 2.0F + (float)Math.cos(an) * r2,
               h / 2.0F + (float)Math.sin(an) * r2,
               1.0F + 1.5F * rnd(fr * 53 + i + 9),
               a(i % 4 == 0 ? this.nextCol() : -1, 0.16F * f * fade)
            );
         }
      }

      if (t >= this.tCharge - 250L) {
         this.chargeBar(g, w, h, t, S, fade);
      }
   }

   private void panel(GuiGraphicsExtractor g, float x, float y, float pw, float ph, int acc, float fade, long age, float S) {
      float cut = 10.0F * S;
      poly(g, a(-16118768, 0.82F * fade), x, y, x + pw, y, x + pw - cut, y + ph, x, y + ph);
      g.fillGradient((int)x, (int)y, (int)(x + pw - cut), (int)(y + ph), a(acc, 0.18F * fade), a(acc, 0.02F * fade));
      g.fill((int)x, (int)y, (int)(x + 3.0F * S), (int)(y + ph), a(acc, fade));
      glow2(g, x + 1.5F * S, y + ph / 2.0F, 8.0F * S, ph * 0.6F, acc, (int)(120.0F * fade));
      line(g, x, y, x + pw, y, 1.0F, a(acc, 0.7F * fade));
      if (age < 700L) {
         float f = age / 700.0F;
         float bx = x - 30.0F + (pw + 60.0F) * easeInOut(f);
         polyClip(g, a(-1, 0.35F * (1.0F - f) * fade), x, x + pw, bx - 6.0F, y, bx + 6.0F, y, bx - 6.0F - ph * 0.4F, y + ph, bx - 18.0F - ph * 0.4F, y + ph);
      }
   }

   private void textL(GuiGraphicsExtractor g, String s, float x, float y, float scale, int c) {
      if (c >>> 24 >= 8) {
         g.pose().pushMatrix();
         g.pose().translate(x, y);
         g.pose().scale(scale, scale);
         g.text(this.font, s, 0, 0, c, true);
         g.pose().popMatrix();
      }
   }

   private void stars(GuiGraphicsExtractor g, float x, float y, float S, long t, float fade) {
      // Immer 5 Slots (vorher 4/5 = Spoiler, ob Golden). Der nächste Stern blinkt gold bis zum Urteil:
      // Golden -> er leuchtet auf, sonst hört das Blinken auf und es bleibt beim letzten Stern.
      int slots = 5;
      float ss = 1.25F * S;
      float step = 11.0F * ss;
      int st = this.stageNow(t);
      int nxt = this.starAt.length;
      if (nxt < slots && st <= nxt && t >= this.tVal && t < this.tVerdict) {
         float bl = (float)(0.5 + 0.5 * Math.sin((t - this.tVal) / 95.0));
         float sx = x + nxt * step;
         glow(g, sx + 4.0F * ss, y + 4.0F * ss, 9.0F * ss, GOLD, (int)(90.0F * bl * fade));
         this.textL(g, "★", sx, y, ss, a(GOLD, fade * (0.25F + 0.75F * bl)));
      }

      for (int i = 0; i < slots; i++) {
         float sx = x + i * step;
         this.textL(g, "☆", sx, y, ss, a(-12566464, fade));
         if (i < st) {
            long dt = t - this.tierAt[i];
            float sl = 1.0F + 2.4F * (1.0F - easeOut(clamp(dt / 240.0F)));
            int c = this.stageCol(i + 1);
            if (dt < 400L) {
               glow(g, sx + 4.0F * ss, y + 4.0F * ss, 14.0F * ss * (1.0F - dt / 400.0F) + 4.0F, c, (int)(220.0F * (1.0F - dt / 400.0F)));
            }

            float cx = sx + 4.0F * ss;
            float cy = y + 4.0F * ss;
            g.pose().pushMatrix();
            g.pose().translate(cx, cy);
            g.pose().scale(sl, sl);
            g.pose().translate(-cx, -cy);
            this.textL(g, "★", sx, y, ss, a(c, fade * clamp(dt / 90.0F)));
            g.pose().popMatrix();
         }
      }

      if (st > 0) {
         long dt = t - this.tierAt[st - 1];
         String nm = TIER[Math.min(5, st > this.starAt.length ? 5 : st)];
         String shown = dt < 220L ? this.rollText(nm, t) : nm;
         this.textL(g, shown, x + slots * step + 4.0F * S, y + 1.0F * S, 0.95F * S, a(this.stageCol(st), fade));
      }
   }

   private String bracket() {
      double p = this.price;
      if (Double.isNaN(p) || p <= 0.0) {
         return "???";
      } else if (p < 100000.0) {
         return "< 100k";
      } else if (p < 1000000.0) {
         return "100k+";
      } else if (p < 1.0E7) {
         return "1M+";
      } else {
         return p < 1.0E8 ? "10M+" : "100M+";
      }
   }

   private String rollText(String s, long t) {
      StringBuilder b = new StringBuilder();
      int f = (int)(t / 50L);

      for (int i = 0; i < s.length(); i++) {
         char ch = s.charAt(i);
         b.append(ch == ' ' ? ' ' : ROLL.charAt((int)(rnd(f * 31 + i) * ROLL.length())));
      }

      return b.toString();
   }

   /** Upgrade-Ladung: füllt sich zur nächsten Seltenheit. Gold: gelingt. Sonst: bricht kurz vorm Ziel. */
   private void chargeBar(GuiGraphicsExtractor g, int w, int h, long t, float S, float fade) {
      float in = clamp((float)(t - this.tCharge + 250L) / 300.0F) * fade;
      float bw = Math.min(w * 0.5F, 240.0F * S);
      float bh = 7.0F * S;
      float bx = (w - bw) / 2.0F;
      float by = h * 0.8F;
      float f = this.chargeF(t);
      int nc = this.nextCol();
      float beat = this.chargeBeat(t);
      boolean verdict = t >= this.tVerdict;
      boolean ok = this.golden;
      long vd = t - this.tVerdict;
      if (!verdict) {
         float dark = 0.4F * clamp((float)(t - this.tCharge) / (float)Math.max(1L, this.tVerdict - this.tCharge));
         int eh = (int)(h * 0.18F);
         g.fillGradient(0, 0, w, eh, a(-16777216, dark + 0.25F * beat), a(-16777216, 0.0F));
         g.fillGradient(0, h - eh, w, h, a(-16777216, 0.0F), a(-16777216, dark + 0.25F * beat));
      }

      String label;
      int lc;
      if (!verdict) {
         label = "UPGRADE?  → " + this.nextName();
         lc = a(rnd((int)(t / 70L) + 33000) < 0.5F + 0.4F * f ? nc : -1, in);
      } else if (ok) {
         label = TIER[5] + "!";
         lc = a(Theme.gold(t / 300.0) | 0xFF000000, in);
      } else {
         label = Theme.tr("KEIN UPGRADE", "NO UPGRADE");
         lc = a(-43691, in * (1.0F - clamp((vd - 500L) / 300.0F)));
      }

      float ls = (verdict && ok ? 2.2F * (1.0F + 0.6F * (1.0F - easeOut(clamp(vd / 400.0F)))) : 1.1F + 0.12F * beat) * S;
      float jx = verdict && !ok && vd < 400L ? (rnd((int)(t / 16L) + 34000) - 0.5F) * 8.0F * S : 0.0F;
      this.text(g, label, w / 2.0F + jx, by - 16.0F * S - (ls - S) * 6.0F, ls, lc);
      if (verdict && ok) {
         float u = clamp(vd / 1400.0F);
         g.fill(0, 0, w, h, a(GOLD, 0.45F * (1.0F - easeOut(clamp(vd / 500.0F)))));

         for (int i = 0; i < 3; i++) {
            float r = easeOut(clamp((vd - i * 150L) / 1000.0F));
            if (r > 0.0F && r < 1.0F) {
               ring(g, w / 2.0F, by, r * w * 0.8F, r * w * 0.3F, (5.0F - 4.0F * r) * S, a(GOLD, 1.0F - r));
            }
         }

         for (int i = 0; i < 40; i++) {
            float px = w / 2.0F + (rnd(i + 35000) - 0.5F) * w * u * 1.3F;
            float py = by - rnd(i + 35100) * h * 0.5F * easeOut(u) + u * u * h * 0.4F;
            star(g, px, py, 1.5F + 2.0F * rnd(i + 35200), a(i % 3 == 0 ? -1 : GOLD, 1.0F - u));
         }

         return;
      }

      if (verdict && vd > 750L) {
         return;
      }

      g.fill((int)bx - 2, (int)by - 2, (int)(bx + bw) + 2, (int)(by + bh) + 2, a(-16777216, 0.75F * in));
      g.fill((int)bx - 1, (int)by - 1, (int)(bx + bw) + 1, (int)(by + bh) + 1, a(nc, 0.35F * in));
      g.fill((int)bx, (int)by, (int)(bx + bw), (int)(by + bh), a(-15724528, in));

      for (int i = 1; i < 4; i++) {
         g.fill((int)(bx + bw * i / 4.0F), (int)by, (int)(bx + bw * i / 4.0F) + 1, (int)(by + bh), a(-1, 0.15F * in));
      }

      if (!verdict) {
         float fx = bx + bw * f;
         g.fillGradient((int)bx, (int)by, (int)fx, (int)(by + bh), a(mix(nc, -1, 0.35F), in), a(shade(nc, 0.6F), in));

         for (int x = (int)bx; x < fx; x += 6) {
            float sh = (float)(((x - bx) / 40.0F - t / 220.0) % 1.0);
            if (sh < 0.0F) {
               sh++;
            }

            g.fill(x, (int)by, Math.min((int)fx, x + 3), (int)(by + bh / 2.0F), a(-1, 0.18F * sh * in));
         }

         glow(g, fx, by + bh / 2.0F, (10.0F + 8.0F * beat) * S, nc, (int)(230.0F * in));
         g.fill((int)fx - 1, (int)by - 2, (int)fx + 1, (int)(by + bh) + 2, a(-1, in));
         String pct = (int)(f * 100.0F) + "%";
         this.text(g, pct, bx + bw + 16.0F * S, by - 1.0F, 0.8F * S, a(-1, in));
      } else {
         float u = vd / 750.0F;
         float fw = bw * f;
         int n = 16;

         for (int i = 0; i < n; i++) {
            float sx0 = bx + fw * i / n;
            float vx = (rnd(i + 36000) - 0.5F) * 120.0F * S;
            float vy = -(40.0F + 80.0F * rnd(i + 36100)) * S;
            float px = sx0 + vx * u;
            float py = by + vy * u + 260.0F * S * u * u;
            g.pose().pushMatrix();
            g.pose().translate(px, py);
            g.pose().rotate((rnd(i + 36200) - 0.5F) * 10.0F * u);
            g.fill(0, 0, (int)Math.max(2.0F, fw / n), (int)bh, a(nc, 1.0F - u));
            g.pose().popMatrix();
         }

         if (vd < 220L) {
            glow(g, bx + fw, by + bh / 2.0F, 30.0F * S, -43691, (int)(255.0F * (1.0F - vd / 220.0F)));
         }
      }
   }

   /** Hero-Shot: Explosion, Lichtstrahlen, Sockel, Spiegelung und das 3D-Item, das sich einschwingt. */
   private void hero(GuiGraphicsExtractor g, int w, int h, long t) {
      long ra = t - this.tOpen;
      int c = this.golden ? GOLD : this.floor > 0 ? this.col : this.stageCol(this.stageNow(t));
      float S = this.cardH * 0.62F;
      float cx = this.cardX;
      float cy = this.cardY - this.cardH * 0.2F;
      float pedY = this.cardY + this.cardH * 0.3F;
      float out = t >= this.tCol ? clamp((float)(t - this.tCol) / 420.0F) : 0.0F;
      float fxA = easeOut(clamp(ra / 500.0F)) * (1.0F - out);
      if (ra < 500L) {
         float k = 1.0F - ra / 500.0F;
         g.fill(0, 0, w, h, a(-1, (this.floor > 0 ? 0.4F : 0.85F) * k * k));
         glow(g, cx, cy, w * (0.25F + 0.5F * (1.0F - k)), -1, (int)(255.0F * k));
      }

      for (int i = 0; i < 3; i++) {
         float u = clamp((ra - i * 140L) / 1000.0F);
         if (u > 0.0F && u < 1.0F) {
            ring(g, cx, cy, u * w * 0.75F, u * w * 0.75F * 0.42F, (2.0F + 5.0F * (1.0F - u)), a(i == 1 ? -1 : c, 1.0F - u));
         }
      }

      for (int i = 0; i < 18; i++) {
         double an = i * Math.PI * 2.0 / 18.0 + t / 5000.0 * (i % 2 == 0 ? 1 : -0.6);
         float len = h * (0.75F + 0.2F * rnd(i + 37000));
         float wd = 0.05F + 0.035F * (float)Math.sin(t / 700.0 + i);
         poly(
            g,
            a(i % 3 == 0 ? -1 : c, (i % 2 == 0 ? 0.11F : 0.06F) * fxA),
            cx,
            cy,
            cx + (float)Math.cos(an - wd) * len,
            cy + (float)Math.sin(an - wd) * len,
            cx + (float)Math.cos(an + wd) * len,
            cy + (float)Math.sin(an + wd) * len
         );
      }

      glow(g, cx, cy, S * 1.3F, c, (int)(190.0F * fxA));
      glow2(g, cx, pedY, S * 1.1F, S * 0.22F, c, (int)(170.0F * fxA));
      ring(g, cx, pedY, S * 0.8F, S * 0.17F, 2.0F, a(c, 0.85F * fxA));
      ring(g, cx, pedY, S * 0.62F, S * 0.13F, 1.0F, a(-1, 0.45F * fxA));

      for (int i = 0; i < 12; i++) {
         double an = i * Math.PI / 6.0 + t / 900.0;
         star(g, cx + (float)Math.cos(an) * S * 0.8F, pedY + (float)Math.sin(an) * S * 0.17F, 1.5F, a(i % 2 == 0 ? -1 : c, fxA));
      }

      if (this.floor == 0) {
         SlayerFx.hero(g, this.kind, this.golden, w, h, t, cx, cy, S, ra, 1.0F - out);
      }
      float U = h / 240.0F;
      float fl = 1.0F - clamp(ra / 1100.0F);
      if (fl > 0.0F) {
         glow2(g, cx, cy, w * 0.75F, 7.0F * U, c, (int)(255.0F * fl));
         glow2(g, cx, cy, w * 0.55F, 2.0F * U, -1, (int)(255.0F * fl));
         float r = easeOut(1.0F - fl) * w * 0.55F;
         ring(g, cx - 3.0F * U, cy, r, r * 0.42F, 3.0F * U, a(-53184, fl));
         ring(g, cx + 3.0F * U, cy, r, r * 0.42F, 3.0F * U, a(-13598465, fl));
         int[] fc = {c, -1, 0xFF60C0FF, c, 0xFFFF80C0, -1};

         for (int i = 0; i < 6; i++) {
            float f = 0.6F + i * 0.45F;
            float px = cx + w * 0.11F * f;
            float py = cy + h * 0.085F * f;
            float rr = (5.0F + 9.0F * rnd(i + 38000)) * U;
            disc(g, px, py, rr, a(fc[i], 0.22F * fl));
            ring(g, px, py, rr, rr, 1.0F, a(fc[i], 0.4F * fl));
         }
      }

      glow2(g, cx, cy, w * 0.32F, 1.5F * U, c, (int)(90.0F * fxA * (0.7F + 0.3F * (float)Math.sin(t / 300.0))));
      if (t >= this.tCol) {
         return;
      }

      float app = easeOutBack(clamp((ra - 60L) / 600.0F));
      if (app <= 0.01F) {
         return;
      }

      float settle = clamp((float)(t - (this.tCol - 700L)) / 700.0F);
      float spin = (float)(Math.PI * 2.0 * 3.0 * easeOut(clamp(ra / 2400.0F)) + ra / 1300.0);
      float home = (float)(Math.round(spin / (Math.PI * 2.0)) * Math.PI * 2.0);
      float yaw = spin + (home - spin) * easeInOut(settle);
      float pitch = (0.2F + 0.07F * (float)Math.sin(t / 900.0)) * (1.0F - settle);
      float roll = 0.09F * (float)Math.sin(t / 1300.0) * (1.0F - settle);
      float size = S * app * (1.0F - 0.26F * easeInOut(settle));
      float bob = (float)Math.sin(t / 520.0) * S * 0.03F * (1.0F - settle);
      if (this.floor > 0 && ra < 900L) {
         // aus Ballon, Kreis, Loch … in die Mitte
         float[] src = this.dropSrc();
         if (this.proj(src[0], src[1], src[2])) {
            float fly = easeInOut(clamp(ra / 900.0F));
            cx = this.PX + (cx - this.PX) * fly;
            cy = this.PY + (cy - this.PY) * fly;
            size *= 0.35F + 0.65F * fly;
         }
      }
      float rimK = 0.55F + 0.3F * (float)Math.sin(t / 400.0);
      this.orbit(g, cx, cy + bob, size, t, c, false);
      if (this.item3d != null && this.item3d.ready()) {
         this.item3d.draw(g, cx, cy + bob, size, yaw, pitch, roll, 0.22F * (1.0F - settle), c, rimK, t, pedY, -0.35F);
      }
      this.drawItem3D(g, cx, cy + bob, size, yaw, pitch, roll, 1.0F, c, rimK, t);
      float face = (float)Math.pow(Math.abs(Math.cos(yaw)), 30.0);
      if (face > 0.1F) {
         star(g, cx - size * 0.32F, cy + bob - size * 0.32F, 2.0F + 5.0F * face, a(-1, face));
      }

      this.orbit(g, cx, cy + bob, size, t, c, true);
   }

   private void neoSounds(long t) {
      long c0 = this.tSum + 1000L;
      for (long m : new long[]{c0, this.starAt[0] - 300L}) {
         if (this.crossed(t, m)) {
            snd("entity.player.attack.sweep", 1.3F, 0.7F);
            snd("block.note_block.basedrum", 0.6F, 1.0F);
         }
      }

      if (false) {
         snd("block.note_block.bell", 1.2F, 0.8F);
         snd("entity.experience_orb.pickup", 0.8F, 0.6F);
      }

      if (this.crossed(t, this.tCharge)) {
         snd("block.beacon.power_select", 0.7F, 1.0F);
         snd("block.respawn_anchor.charge", 0.6F, 0.9F);
      }

      double iv = 520.0;
      int i = 0;

      for (double m = this.tCharge; m < this.tVerdict; m += iv) {
         if (this.crossed(t, (long)m)) {
            snd("entity.warden.heartbeat", 1.0F + i * 0.06F, 1.2F);
            snd("block.note_block.hat", 0.8F + i * 0.1F, 0.5F);
         }

         iv = Math.max(130.0, iv * 0.8);
         i++;
      }

      if (this.crossed(t, this.tVerdict)) {
         if (this.golden) {
            snd("ui.toast.challenge_complete", 1.0F, 1.0F);
            snd("entity.lightning_bolt.thunder", 1.4F, 0.6F);
            snd("block.end_portal.spawn", 1.3F, 0.6F);
            snd("entity.player.levelup", 0.6F, 1.0F);
         } else {
            snd("block.glass.break", 0.7F, 1.0F);
            snd("item.shield.break", 0.8F, 0.8F);
            snd("block.beacon.deactivate", 1.2F, 0.9F);
         }
      }

      if (this.crossed(t, this.tOpen - 450L)) {
         snd("entity.warden.sonic_charge", 1.4F, 0.6F);
      }
   }

   /** Item schwebt aus der Karte, dreht sich als 3D-Körper (Schichten = Dicke), Partikel kreisen davor/dahinter. */
   private void showItem(GuiGraphicsExtractor g, float cx, float cy, float size, long t) {
      long ra = t - this.tRev;
      float pop = 1.0F + 0.35F * easeOutBack(clamp(ra / 500.0F));
      float ang = (float)(Math.PI * 6.0 * easeOut(clamp(ra / 1600.0F)) + Math.max(0L, ra) / 900.0);
      float s = size * pop;
      float y = cy - 6.0F * clamp(ra / 500.0F) + (float)Math.sin(t / 420.0) * 2.5F;
      int oc = this.golden ? Theme.gold(t / 600.0) : (this.floor > 0 ? this.col : SlayerFx.accent(this.kind));
      ellipse(g, cx, y + s * 0.66F, s * 0.36F * (0.55F + 0.45F * Math.abs((float)Math.cos(ang))), s * 0.06F, a(-16777216, 0.4F));
      this.orbit(g, cx, y, s, t, oc, false);
      float c = (float)Math.cos(ang);
      this.drawItem3D(g, cx, y, s, ang, 0.2F, 0.1F * (float)Math.sin(t / 1100.0), 1.0F, oc, 0.5F, t);
      float shine = (float)Math.pow(Math.abs(c), 12.0);
      if (shine > 0.05F) {
         glow2(g, cx, y, s * 0.55F, s * 0.55F, -1, (int)(90.0F * shine));
      }

      this.orbit(g, cx, y, s, t, oc, true);
   }

   private void orbit(GuiGraphicsExtractor g, float cx, float cy, float s, long t, int c, boolean front) {
      for (int i = 0; i < 18; i++) {
         double an = i * Math.PI * 2.0 / 18.0 + t / 700.0 * (i % 3 == 0 ? -1.3 : 1.0);
         float z = (float)Math.sin(an);
         if (z >= 0.0F != front) {
            continue;
         }

         float tilt = i % 2 == 0 ? 0.3F : -0.2F;
         float x = cx + (float)Math.cos(an) * s * 0.85F;
         float y = cy + z * s * 0.2F + (float)Math.cos(an) * s * tilt;
         float r = (1.2F + 0.8F * (z + 1.0F)) * Math.max(1.0F, s / 60.0F);
         glow(g, x, y, r * 3.0F, c, (int)(70.0F + 60.0F * z));
         star(g, x, y, r, a(i % 4 == 0 ? -1 : c, 0.6F + 0.4F * z));
      }
   }

   private void frame(GuiGraphicsExtractor g, float hw, float hh, int c) {
      int x0 = (int)(-hw);
      int y0 = (int)(-hh);
      int x1 = (int)hw;
      int y1 = (int)hh;
      g.fill(x0 - 2, y0 - 2, x1 + 2, y0 - 1, -16777216);
      g.fill(x0 - 2, y1 + 1, x1 + 2, y1 + 2, -16777216);
      g.fill(x0 - 2, y0 - 2, x0 - 1, y1 + 2, -16777216);
      g.fill(x1 + 1, y0 - 2, x1 + 2, y1 + 2, -16777216);
      g.fill(x0 - 1, y0 - 1, x1 + 1, y0 + 2, c);
      g.fill(x0 - 1, y1 - 2, x1 + 1, y1 + 1, c);
      g.fill(x0 - 1, y0 - 1, x0 + 2, y1 + 1, c);
      g.fill(x1 - 2, y0 - 1, x1 + 1, y1 + 1, c);

      for (int[] k : new int[][]{{x0, y0}, {x1, y0}, {x0, y1}, {x1, y1}}) {
         g.fill(k[0] - 3, k[1] - 3, k[0] + 3, k[1] + 3, c);
      }
   }

   private void cardBack(GuiGraphicsExtractor g, long t, int rc, float charge) {
      float hw = this.cardW / 2.0F;
      float hh = this.cardH / 2.0F;
      g.fillGradient((int)(-hw), (int)(-hh), (int)hw, (int)hh, -15068120, -16382966);
      int nx = 7;
      int ny = 10;

      for (int i = 0; i <= nx; i++) {
         for (int j = 0; j <= ny; j++) {
            float px2 = -hw + 6.0F + (this.cardW - 12.0F) * i / nx;
            float py2 = -hh + 6.0F + (this.cardH - 12.0F) * j / ny;
            float d = (float)Math.hypot(px2, py2) / this.cardH;
            float wave = 0.5F + 0.5F * (float)Math.sin(d * 14.0F - t / 160.0);
            int c = a(rc, 0.12F + 0.45F * wave * (0.4F + charge));
            g.fill((int)px2 - 1, (int)py2 - 1, (int)px2 + 1, (int)py2 + 1, c);
         }
      }

      float r = this.cardW * 0.36F;
      ring(g, 0.0F, -hh * 0.08F, r, r, 1.5F, a(rc, 0.8F));

      for (int i = 0; i < 12; i++) {
         double an = i * Math.PI / 6.0 + t / 1200.0;
         star(g, (float)Math.cos(an) * r, -hh * 0.08F + (float)Math.sin(an) * r, 2.0F, a(rc, 0.9F));
      }

      ring(g, 0.0F, -hh * 0.08F, r * 0.78F, r * 0.78F, 1.0F, a(-1, 0.25F));
      int is = (int)(this.cardW * 0.38F);
      ItemTex.draw(g, this.floor > 0 ? net.skynet.dungeons.Gamble.ICON[this.floor] : this.type.iconId, null, -is / 2, (int)(-hh * 0.08F) - is / 2, is, this.dispColor());
      float qs = this.cardW / 30.0F * (1.0F + 0.08F * (float)Math.sin(t / 200.0));
      g.pose().pushMatrix();
      g.pose().translate(-this.font.width("?") * qs / 2.0F, -hh * 0.08F - 4.0F * qs);
      g.pose().scale(qs, qs);
      g.text(this.font, "?", 0, 0, a(-1, 0.55F + 0.3F * charge), true);
      g.pose().popMatrix();
      float ls = Math.max(0.6F, this.cardW / 120.0F);
      g.pose().pushMatrix();
      g.pose().translate(-this.font.width("SKYNET") * ls / 2.0F, hh - 16.0F * ls);
      g.pose().scale(ls, ls);
      g.text(this.font, "SKYNET", 0, 0, a(rc, 0.9F), false);
      g.pose().popMatrix();
      this.frame(g, hw, hh, rc);
      if (charge > 0.0F) {
         g.fill((int)(-hw), (int)(-hh), (int)hw, (int)hh, a(-1, 0.35F * charge * charge));
      }
   }

   private void cardFront(GuiGraphicsExtractor g, long t, int rc) {
      float hw = this.cardW / 2.0F;
      float hh = this.cardH / 2.0F;
      if (this.golden) {
         g.fillGradient((int)(-hw), (int)(-hh), (int)hw, (int)hh, -10863092, -15463422);
      } else {
         g.fillGradient((int)(-hw), (int)(-hh), (int)hw, (int)hh, shade(this.col, 0.35F) | 0xFF000000, -16317172);
      }

      for (int x = (int)(-hw); x < hw; x += 3) {
         double v = (double)x / this.cardW * 3.0 + t / 900.0;
         int hc = this.golden ? Theme.gold(v) : Theme.hue(v);
         g.fill(x, (int)(-hh), Math.min((int)hw, x + 3), (int)hh, a(hc, 0.07F + 0.05F * (float)Math.sin(v * 6.0)));
      }

      float iy = -hh * 0.2F;
      float is = this.cardH * 0.46F;

      for (int i = 0; i < 12; i++) {
         double an = i * Math.PI / 6.0 + t / 2000.0;
         line(g, 0.0F, iy, (float)Math.cos(an) * hw * 0.95F, iy + (float)Math.sin(an) * hw * 0.95F, 3.0F, a(rc, 0.18F));
      }

      glow(g, 0.0F, iy, is * 0.7F, rc, 120);
      String stars = "★".repeat(Math.max(1, this.rank));
      float ss = Math.max(0.7F, this.cardW / 110.0F);
      g.pose().pushMatrix();
      g.pose().translate(-this.font.width(stars) * ss / 2.0F, hh * 0.42F);
      g.pose().scale(ss, ss);
      g.text(this.font, stars, 0, 0, this.golden ? Theme.gold(t / 500.0) : -11702, true);
      g.pose().popMatrix();
      String n = this.clean;
      float ns = Math.min(Math.max(0.7F, this.cardW / 100.0F), (this.cardW - 12.0F) / Math.max(1.0F, this.font.width(n)));
      g.pose().pushMatrix();
      g.pose().translate(-this.font.width(n) * ns / 2.0F, hh * 0.62F);
      g.pose().scale(ns, ns);
      g.text(this.font, n, 0, 0, this.golden ? Theme.gold(t / 800.0) : this.col, true);
      g.pose().popMatrix();
      if (this.countLine != null) {
         float cs = Math.max(0.8F, this.cardW / 120.0F);
         g.pose().pushMatrix();
         g.pose().translate(-this.font.width(Theme.strip(this.countLine)) * cs / 2.0F, hh + 6.0F);
         g.pose().scale(cs, cs);
         g.text(this.font, this.countLine, 0, 0, -1, true);
         g.pose().popMatrix();
      }

      float ph = (float)(t % 1700L) / 1700.0F;
      float bx = -hw - this.cardH * 0.4F + (this.cardW + this.cardH * 0.8F) * ph;
      polyClip(g, a(-1, 0.28F), -hw, hw, bx - 7.0F, -hh, bx + 7.0F, -hh, bx + 7.0F - this.cardH * 0.35F, hh, bx - 7.0F - this.cardH * 0.35F, hh);
      polyClip(g, a(-1, 0.4F), -hw, hw, bx - 2.0F, -hh, bx + 2.0F, -hh, bx + 2.0F - this.cardH * 0.35F, hh, bx - 2.0F - this.cardH * 0.35F, hh);
      this.frame(g, hw, hh, rc);
   }

   private static void polyClip(GuiGraphicsExtractor g, int c, float xmin, float xmax, float... p) {
      int n = p.length / 2;
      float minY = Float.MAX_VALUE;
      float maxY = -Float.MAX_VALUE;

      for (int i = 0; i < n; i++) {
         minY = Math.min(minY, p[2 * i + 1]);
         maxY = Math.max(maxY, p[2 * i + 1]);
      }

      for (int y = (int)Math.floor(minY); y < Math.ceil(maxY); y += 2) {
         float yc = y + 1;
         float lo = Float.MAX_VALUE;
         float hi = -Float.MAX_VALUE;

         for (int i = 0; i < n; i++) {
            float ax = p[2 * i];
            float ay = p[2 * i + 1];
            float bx = p[(2 * i + 2) % (2 * n)];
            float by = p[(2 * i + 3) % (2 * n)];
            if (ay <= yc && by > yc || by <= yc && ay > yc) {
               float x = ax + (yc - ay) / (by - ay) * (bx - ax);
               lo = Math.min(lo, x);
               hi = Math.max(hi, x);
            }
         }

         lo = Math.max(lo, xmin);
         hi = Math.min(hi, xmax);
         if (hi > lo) {
            g.fill(Math.round(lo), y, Math.round(hi), y + 2, c);
         }
      }
   }

   private void banner(GuiGraphicsExtractor g, int w, int h, long t) {
      long rt = t - this.tOpen - 450L;
      float fade = t >= this.tCol ? 1.0F - clamp((float)(t - this.tCol) / 350.0F) : 1.0F;
      // Überschrift = echte Seltenheit des Items (Regenbogen nur für RNGesus)
      String banner = this.golden ? "★ GOLDEN DROP ★" : "✦ " + net.skynet.common.ItemData.rankName(this.rank) + " ✦";
      float sc = Math.min(this.golden ? 3.2F : 2.6F, (w - 20.0F) / this.font.width(banner));
      float bx = w / 2.0F - this.font.width(banner) * sc / 2.0F;
      float by = h * 0.055F;
      float cx = bx;

      for (int i = 0; i < banner.length(); i++) {
         String ch = String.valueOf(banner.charAt(i));
         float f = clamp((float)(rt - i * 32) / 260.0F);
         int cc = this.golden ? Theme.gold(i * 0.07 + t / 700.0) : this.rank < 4 ? this.col : Theme.hue((float)i / banner.length() * 0.85 + t / 1600.0);
         if (f > 0.0F) {
            float yo = -30.0F * (1.0F - easeOutBack(f));
            float s2 = sc * (1.0F + 0.5F * (1.0F - f));
            g.pose().pushMatrix();
            g.pose().translate(cx + this.font.width(ch) * (sc - s2) / 2.0F, by + yo);
            g.pose().scale(s2, s2);
            if (this.golden) {
               g.text(this.font, ch, -1, 0, a(-53200, 0.45F * f * fade), false);
               g.text(this.font, ch, 1, 0, a(-13598465, 0.45F * f * fade), false);
            }

            g.text(this.font, ch, 0, 0, a(cc, f * fade), true);
            g.pose().popMatrix();
         }

         cx += this.font.width(ch) * sc;
      }

      this.text(g, this.dispName().toUpperCase(Locale.ROOT), w / 2.0F, by + 9.0F * sc + 4.0F, 1.0F, a(this.dispColor(), clamp((float)rt / 400.0F) * fade));
   }

   private long letterAt(int i) {
      int j = 0;

      for (int k = 0; k < i; k++) {
         if (this.clean.charAt(k) != ' ') {
            j++;
         }
      }

      return this.tName + 250L + j * 105L;
   }

   private void letters(GuiGraphicsExtractor g, int w, int h, long t) {
      float fade = t >= this.tCol ? 1.0F - clamp((float)(t - this.tCol) / 350.0F) : 1.0F;
      float in = clamp((float)(t - this.tName) / 250.0F);
      int total = this.font.width(this.clean);
      float sc = Math.min(2.2F, (w - 30.0F) / Math.max(1, total));
      float x = w / 2.0F - total * sc / 2.0F;
      float y = this.cardY + this.cardH / 2.0F + 12.0F;
      int fc = this.golden ? Theme.gold(t / 800.0) : this.col;
      float bandH = 9.0F * sc + 8.0F + (t >= this.tRev + 500L ? 22 : 0);
      g.fillGradient(
         (int)(x - 14.0F), (int)(y - 5.0F), (int)(x + total * sc + 14.0F), (int)(y + bandH), a(-16777216, 0.6F * in * fade), a(-16777216, 0.35F * in * fade)
      );

      for (int i = 0; i < this.clean.length(); i++) {
         char ch = this.clean.charAt(i);
         int cw = this.font.width(String.valueOf(ch));
         if (ch != ' ') {
            long st = this.letterAt(i);
            float cxl = x + cw * sc / 2.0F;
            if (t < st) {
               char r = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789?#%&$"
                  .charAt((int)(rnd(i * 131 + (int)(t / 45L)) * "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789?#%&$".length()));
               String rs = String.valueOf(r);
               float jit = (rnd(i + (int)(t / 45L)) - 0.5F) * 3.0F;
               g.pose().pushMatrix();
               g.pose().translate(cxl - this.font.width(rs) * sc / 2.0F, y + jit);
               g.pose().scale(sc, sc);
               g.text(this.font, rs, 0, 0, a(-7697760, 0.75F * in * fade), false);
               g.pose().popMatrix();
               g.fill((int)(x + 1.0F), (int)(y + 9.0F * sc + 2.0F), (int)(x + cw * sc - 1.0F), (int)(y + 9.0F * sc + 3.0F), a(-7697760, 0.5F * in * fade));
            } else {
               float p = clamp((float)(t - st) / 220.0F);
               float s2 = sc * (1.0F + 0.6F * (1.0F - easeOut(p)));
               if (p < 1.0F) {
                  glow(g, cxl, y + 4.0F * sc, 10.0F * sc * (1.0F - p) + 2.0F, fc, (int)(150.0F * (1.0F - p)));

                  for (int k = 0; k < 6; k++) {
                     double an = k * Math.PI / 3.0 + i;
                     float rr = 4.0F + p * 16.0F * sc;
                     star(g, cxl + (float)Math.cos(an) * rr, y + 4.0F * sc + (float)Math.sin(an) * rr, 1.0F + 2.0F * (1.0F - p), a(fc, 1.0F - p));
                  }
               }

               g.pose().pushMatrix();
               g.pose().translate(cxl - cw * s2 / 2.0F, y - (s2 - sc) * 4.0F);
               g.pose().scale(s2, s2);
               g.text(this.font, String.valueOf(ch), 0, 0, a(p < 0.4F ? -1 : fc, fade), true);
               g.pose().popMatrix();
               g.fill((int)(x + 1.0F), (int)(y + 9.0F * sc + 2.0F), (int)(x + cw * sc - 1.0F), (int)(y + 9.0F * sc + 3.0F), a(fc, 0.8F * fade));
            }
         }

         x += cw * sc;
      }
   }

   private void price(GuiGraphicsExtractor g, int w, int h, long t) {
      long rt = t - this.tRev;
      float fade = t >= this.tCol ? 1.0F - clamp((float)(t - this.tCol) / 350.0F) : 1.0F;
      if (!Double.isNaN(this.price) && !(this.price <= 0.0) && rt >= 500L) {
         float pf = easeOut(clamp((float)(rt - 500L) / 1500.0F));
         int tick = (int)((rt - 500L) / 70L);
         if (pf < 1.0F && tick != this.lastPriceTick) {
            this.lastPriceTick = tick;
            snd("block.note_block.hat", 0.8F + pf * 1.2F, 0.45F);
         }

         if (pf >= 1.0F && this.lastPriceTick != Integer.MAX_VALUE) {
            this.lastPriceTick = Integer.MAX_VALUE;
            snd("block.note_block.bell", 1.6F, 0.9F);
            snd("entity.experience_orb.pickup", 1.2F, 0.7F);
         }

         float pin = clamp((float)(rt - 500L) / 250.0F);
         int total = this.font.width(this.clean);
         float sc = Math.min(2.2F, (w - 30.0F) / Math.max(1, total));
         float y = this.cardY + this.cardH / 2.0F + 21.0F + 9.0F * sc;
         float ps = 1.5F * (pf >= 1.0F ? 1.0F + 0.15F * (1.0F - clamp((float)(rt - 2000L) / 300.0F)) : 1.0F);
         this.text(g, "≈ " + Prices.coins(this.price * pf) + " coins", w / 2.0F, y, ps, a(-11702, pin * fade));
      }
   }

   private void revealFx(GuiGraphicsExtractor g, int w, int h, long t) {
      long rt = t - this.tRev;
      float fade = t >= this.tCol ? 1.0F - clamp((float)(t - this.tCol) / 350.0F) : 1.0F;
      float in = clamp((float)rt / 400.0F);
      int n = this.golden ? 22 : 14;
      float L = Math.max(w, h) * 0.8F;

      for (int i = 0; i < n; i++) {
         int rc = this.golden ? Theme.gold(i * 0.09 + t / 900.0) : Theme.hue((float)i / n + t / 3000.0);
         g.pose().pushMatrix();
         g.pose().translate(this.cardX, this.cardY);
         g.pose().rotate((float)(t / 2600.0 * (i % 2 == 0 ? 1.0 : -0.6) + i * Math.PI * 2.0 / n));

         for (int k = 0; k < 3; k++) {
            int wd = 4 + k * 9;
            g.fillGradient(-wd / 2, 0, wd / 2, (int)L, a(rc, (0.22F - k * 0.06F) * in * fade), a(rc, 0));
         }

         g.pose().popMatrix();
      }

      if (this.golden) {
         this.coinRain(g, w, h, t, rt, fade);
      } else {
         this.confetti(g, w, h, rt, fade);
      }

      for (int i = 0; i < 24; i++) {
         double an = i * Math.PI * 2.0 / 24.0 + t / 3000.0;
         float rr = this.cardH * (0.55F + 0.25F * rnd(i + 7000));
         float tw = (float)Math.max(0.0, Math.sin(t / 220.0 + i * 1.3));
         int sc = this.golden ? -8080 : Theme.hue(i / 24.0 + t / 2500.0);
         star(g, this.cardX + (float)Math.cos(an) * rr * 0.9F, this.cardY + (float)Math.sin(an) * rr, 2.0F + 4.0F * tw, a(sc, tw * in * fade));
      }
   }

   private void confetti(GuiGraphicsExtractor g, int w, int h, long rt, float fade) {
      for (int i = 0; i < 110; i++) {
         float delay = rnd(i + 8000) * 900.0F;
         float tt = (float)rt - delay;
         if (!(tt < 0.0F)) {
            float x = rnd(i + 8001) * w + (float)Math.sin(tt / 300.0 + i) * 18.0F;
            float y = -10.0F + tt * (0.12F + 0.12F * rnd(i + 8002));
            if (!(y > h + 10)) {
               g.pose().pushMatrix();
               g.pose().translate(x, y);
               g.pose().rotate(tt / (180.0F + 200.0F * rnd(i + 8003)) + i);
               g.pose().scale(1.0F, (float)Math.cos(tt / 150.0 + i));
               g.fill(-2, -4, 2, 4, a(Theme.hue(i / 110.0), 0.9F * fade));
               g.pose().popMatrix();
            }
         }
      }
   }

   private void coinRain(GuiGraphicsExtractor g, int w, int h, long t, long rt, float fade) {
      if (this.coins == null) {
         this.coins = new ItemStack[]{
            net.skynet.common.Chrome.stack(Items.GOLD_NUGGET), net.skynet.common.Chrome.stack(Items.GOLD_INGOT), net.skynet.common.Chrome.stack(Items.GOLD_BLOCK), net.skynet.common.Chrome.stack(Items.RAW_GOLD)
         };
      }

      if (!(fade <= 0.05F)) {
         for (int i = 0; i < 40; i++) {
            float delay = rnd(i + 9000) * 1600.0F;
            float tt = (float)rt - delay;
            if (!(tt < 0.0F)) {
               float x = rnd(i + 9001) * w;
               float y = -20.0F + tt * tt * 1.8E-4F * (0.7F + 0.6F * rnd(i + 9002)) + tt * 0.05F;
               if (!(y > h + 20)) {
                  float sz = 1.0F + rnd(i + 9003) * 0.8F;
                  g.pose().pushMatrix();
                  g.pose().translate(x, y);
                  g.pose().rotate(tt / (300.0F + 300.0F * rnd(i + 9004)) * (i % 2 == 0 ? 1 : -1));
                  g.pose().scale(sz * (float)Math.max(0.15, Math.abs(Math.cos(tt / 200.0 + i))), sz);
                  g.item(this.coins[i % this.coins.length], -8, -8);
                  g.pose().popMatrix();
               }
            }
         }

         for (int i = 0; i < 40; i++) {
            float x = rnd(i + 9500) * w;
            float y = (rnd(i + 9501) * h + (float)t / 12.0F) % h;
            float tw = (float)Math.max(0.0, Math.sin(t / 180.0 + i));
            star(g, x, y, 1.0F + 3.0F * tw, a(-5728, tw * 0.8F * fade));
         }
      }
   }

   private List<ItemStack> inv() {
      if (this.from != null || this.floor > 0) {
         return null;
      }

      Minecraft mc = Minecraft.getInstance();
      return mc.player == null ? null : mc.player.getInventory().getNonEquipmentItems();
   }

   private boolean shut;

   private void chooseTarget() {
      List<ItemStack> inv = this.inv();
      if (inv == null) {
         this.tgt = -1;
      } else {
         String dn = Theme.clean(this.name).toLowerCase(Locale.ROOT);
         int found = -1;
         int fresh = -1;
         int empty = -1;

         for (int i = 0; i < 36 && i < inv.size(); i++) {
            ItemStack st = inv.get(i);
            if (st.isEmpty()) {
               if (empty < 0) {
                  empty = i;
               }
            } else {
               String n = stackName(st);
               if (!dn.isEmpty() && n.contains(dn)) {
                  if (found < 0) {
                     found = i;
                  }

                  if (fresh < 0 && (this.before[i] == null || !this.before[i].contains(dn))) {
                     fresh = i;
                  }
               }
            }
         }

         if (fresh >= 0) {
            this.tgt = fresh;
            this.tgtReal = true;
         } else if (found >= 0) {
            this.tgt = found;
            this.tgtReal = true;
         } else {
            this.tgt = empty;
            this.tgtReal = false;
         }
      }
   }

   private float panelScale(int h) {
      return Math.max(1.0F, Math.min(1.6F, h / 250.0F));
   }

   private static float[] slotLocal(int idx) {
      if (idx < 0) {
         return new float[]{88.0F, 55.0F};
      }

      if (idx < 9) {
         return new float[]{7 + idx * 18 + 9, 84.0F};
      }

      int r = (idx - 9) / 9;
      int c = (idx - 9) % 9;
      return new float[]{7 + c * 18 + 9, 17 + r * 18 + 9};
   }

   private void collect(GuiGraphicsExtractor g, int w, int h, long t) {
      long ct = t - this.tCol;
      if (this.tgt == -2 || !this.landed && !this.tgtReal && t - this.lastScan > 250L) {
         this.lastScan = t;
         int old = this.tgt;
         this.chooseTarget();
         if (old == -2) {
            this.lastScan = t;
         }
      }

      float ps = this.panelScale(h);
      float slideIn = easeOutBack(clamp((float)ct / 450.0F));
      float slideOut = t >= this.tOut ? easeIn(clamp((float)(t - this.tOut) / 550.0F)) : 0.0F;
      float pxp = w / 2.0F - 176.0F * ps / 2.0F;
      float pyp = h + 4 - (100.0F * ps + 18.0F) * slideIn + (100.0F * ps + 40.0F) * slideOut;
      if (this.landed) {
         pyp += (float)Math.sin(clamp((float)(t - this.landAt) / 300.0F) * Math.PI) * 4.0F;
      }

      float[] sl = slotLocal(this.tgt);
      float tx = pxp + sl[0] * ps;
      float ty = pyp + sl[1] * ps;
      boolean box = this.floor > 0;
      float lid = box ? net.skynet.common.LootChest.lid(ct, this.landed ? t - this.landAt : -1L) : 0.0F;
      if (box) {
         tx = pxp + net.skynet.common.LootChest.X * ps;
         ty = pyp + net.skynet.common.LootChest.MOUTH * ps;
         glow(g, tx, ty, 90.0F * ps, this.col, (int)(30.0F + 70.0F * lid));
         net.skynet.common.LootChest.back(g, this.chest, pxp, pyp, ps, lid, this.col);
         long in = t - this.landAt;
         if (this.landed && in < 320L) {
            float k = easeIn(clamp(in / 320.0F));
            this.item(g, tx, ty + 22.0F * ps * k, 16.0F * ps * (1.0F - 0.25F * k), 1.0F);
         }
         net.skynet.common.LootChest.front(g, this.chest, pxp, pyp, ps, lid, this.col);
         if (this.landed && in >= 560L && !this.shut) {
            this.shut = true;
            snd("block.chest.close", 1.0F, 1.0F);
            snd("block.iron_trapdoor.close", 0.8F, 0.6F);
         }
      } else {
         this.panel(g, pxp, pyp, ps, t);
      }
      float f = clamp((float)(ct - 350L) / 900.0F);
      float S = this.cardH * 0.46F;
      if (ct < 350L) {
         float pop = 1.0F + 0.12F * (float)Math.sin((float)ct / 350.0F * Math.PI);
         glow(g, this.cardX, this.cardY - this.cardH * 0.2F, S, this.col, 160);
         this.item(g, this.cardX, this.cardY - this.cardH * 0.2F, S * pop, 1.0F);
      }

      if (ct >= 350L && !this.landed) {
         float e = easeInOut(f);
         float x0 = this.cardX;
         float y0 = this.cardY - this.cardH * 0.2F;
         float x1 = tx;
         float y1 = ty;
         float cxp = x0 + (x1 - x0) * 0.25F;
         float cyp = Math.min(y0, y1) - h * 0.28F;
         float bx = (1.0F - e) * (1.0F - e) * x0 + 2.0F * (1.0F - e) * e * cxp + e * e * x1;
         float by = (1.0F - e) * (1.0F - e) * y0 + 2.0F * (1.0F - e) * e * cyp + e * e * y1;
         float size = S + (16.0F * ps - S) * easeIn(f);
         this.trX[this.trN % this.trX.length] = bx;
         this.trY[this.trN % this.trY.length] = by;
         this.trT[this.trN % this.trT.length] = t;
         this.trN++;

         for (int i = 0; i < Math.min(this.trN, this.trX.length); i++) {
            long age = t - this.trT[i];
            if (age <= 280L) {
               float al = 1.0F - (float)age / 280.0F;
               int tc = this.golden ? Theme.gold(i * 0.1 + t / 500.0) : Theme.hue(i / 48.0 + t / 1200.0);
               glow(g, this.trX[i], this.trY[i], 6.0F * al + 2.0F, tc, (int)(110.0F * al));
               star(
                  g,
                  this.trX[i] + (rnd(i + (int)this.trT[i]) - 0.5F) * 14.0F,
                  this.trY[i] + (rnd(i + 31 + (int)this.trT[i]) - 0.5F) * 14.0F,
                  2.0F * al + 1.0F,
                  a(tc, al)
               );
            }
         }

         glow(g, bx, by, size * 0.8F, this.col, 90);
         this.item(g, bx, by, size, (float)Math.cos(f * Math.PI * 4.0));
         if (f >= 1.0F) {
            this.land(t);
         }
      } else if (ct >= 350L && f >= 1.0F && !this.landed) {
         this.land(t);
      }

      if (this.landed) {
         float lf = clamp((float)(t - this.landAt) / 650.0F);
         float s16 = 16.0F * ps;
         if (lf < 1.0F) {
            ring(g, tx, ty, s16 * (0.6F + 2.4F * easeOut(lf)), s16 * (0.6F + 2.4F * easeOut(lf)), 2.5F * (1.0F - lf) + 0.5F, a(this.col, 1.0F - lf));

            for (int i = 0; i < 12; i++) {
               double an = i * Math.PI / 6.0;
               float rr = s16 * (0.5F + 2.2F * easeOut(lf));
               star(
                  g,
                  tx + (float)Math.cos(an) * rr,
                  ty + (float)Math.sin(an) * rr,
                  2.0F + 2.0F * (1.0F - lf),
                  a(this.golden ? -8080 : Theme.hue(i / 12.0), 1.0F - lf)
               );
            }
         }

         float tf = clamp((float)(t - this.landAt) / 1100.0F);
         float outA = 1.0F - slideOut;
         this.text(g, (box ? "" : "+1 ") + Theme.clean(this.name), tx, (box ? pyp - 20.0F : ty - s16 - 8.0F) - 18.0F * easeOut(tf), 1.2F, a(this.col, (1.0F - tf * 0.4F) * outA));
         String where = box ? net.skynet.common.LootChest.label(this.chest, this.chestCost) : this.from != null
            ? "§b" + this.from + net.skynet.common.Theme.tr(" §7hat das gedroppt!", " §7got this drop!")
            : this.tgt < 0
            ?net.skynet.common.Theme.tr("Inventar voll – liegt am Boden", "Inventory full – it's on the ground")
            : (
                  this.tgtReal
                     ? net.skynet.common.Theme.tr("Im Inventar · ", "In your inventory · ")
                     : net.skynet.common.Theme.tr("Landet hier beim Aufheben · ", "Lands here when picked up · ")
               )
               + (this.tgt < 9 ? "Hotbar " + (this.tgt + 1) : net.skynet.common.Theme.tr("Slot ", "Slot ") + (this.tgt + 1));
         this.text(g, where, w / 2.0F, pyp - 14.0F, 1.0F, a(-2236963, clamp((float)(t - this.landAt) / 300.0F) * outA));
      }
   }

   private void land(long t) {
      this.landed = true;
      this.landAt = t;
      snd("entity.item.pickup", 0.9F, 1.0F);
      snd("entity.player.levelup", 1.4F, 0.7F);
      snd("block.amethyst_block.chime", 1.3F, 1.0F);
      if (this.golden) {
         snd("ui.toast.challenge_complete", 1.2F, 0.7F);
      }
   }

   private void panel(GuiGraphicsExtractor g, float x, float y, float ps, long t) {
      g.pose().pushMatrix();
      g.pose().translate(x, y);
      g.pose().scale(ps, ps);
      glow(g, 88.0F, 50.0F, 114.399994F, this.col, 26);
      g.fill(-1, -1, 177, 101, -16777216);
      g.fill(0, 0, 176, 100, -3750202);
      g.fill(0, 0, 175, 2, -1);
      g.fill(0, 0, 2, 99, -1);
      g.fill(1, 98, 176, 100, -11184811);
      g.fill(174, 1, 176, 100, -11184811);
      g.text(this.font, net.skynet.common.Theme.tr("Inventar", "Inventory"), 8, 6, -12566464, false);
      List<ItemStack> inv = this.inv();

      for (int idx = 0; idx < 36; idx++) {
         float[] c = slotLocal(idx);
         int sx = (int)c[0] - 9;
         int sy = (int)c[1] - 9;
         g.fill(sx, sy, sx + 18, sy + 18, -7631989);
         g.fill(sx, sy, sx + 17, sy + 1, -13158601);
         g.fill(sx, sy, sx + 1, sy + 17, -13158601);
         g.fill(sx + 1, sy + 17, sx + 18, sy + 18, -1);
         g.fill(sx + 17, sy + 1, sx + 18, sy + 18, -1);
         boolean target = idx == this.tgt;
         if (target && !this.landed) {
            float pulse = 0.5F + 0.5F * (float)Math.sin(t / 120.0);
            g.fill(sx + 1, sy + 1, sx + 17, sy + 17, a(this.col, 0.25F + 0.35F * pulse));
         }

         if (target && this.landed) {
            float lf = clamp((float)(t - this.landAt) / 500.0F);
            g.fill(sx + 1, sy + 1, sx + 17, sy + 17, a(-1, 0.85F * (1.0F - lf)));
            g.fill(sx + 1, sy + 1, sx + 17, sy + 17, a(this.col, 0.35F));
         }

         ItemStack st = inv != null && idx < inv.size() ? inv.get(idx) : ItemStack.EMPTY;
         // Ziel-Slot leer lassen, bis das Item gelandet ist – sonst sieht man den Drop (echtes Inventar) schon vorher
         if (target && !this.landed) {
            st = ItemStack.EMPTY;
         }
         if (!st.isEmpty()) {
            g.item(st, sx + 1, sy + 1);
            if (st.getCount() > 1) {
               String n = String.valueOf(st.getCount());
               g.text(this.font, n, sx + 18 - this.font.width(n), sy + 10, -1, true);
            }
         } else if (target && this.landed) {
            ItemTex.draw(g, this.id, this.name, sx + 1, sy + 1, 16, this.col);
         }
      }

      g.pose().popMatrix();
   }

   private int tierNow(long t) {
      int n = 0;

      for (long m : this.tierAt) {
         if (t >= m) {
            n++;
         }
      }

      return n;
   }

   private static int tierColor(int k, long t) {
      if (k >= 5) {
         return Theme.gold(t / 600.0);
      } else {
         return k == 4 ? Theme.hue(t / 900.0) : SkyItems.rankColor(Math.max(1, k));
      }
   }

   private boolean flickOn(long t) {
      if (t >= this.tFlickA && t < this.tFlickB) {
         float f = (float)(t - this.tFlickA) / (float)(this.tFlickB - this.tFlickA);
         double d = (this.tFlickB - this.tFlickA) / 1000.0;
         double ph = (Math.PI * 2) * d * (3.0F * f + 6.0F * f * f);
         float thr = 0.8F - 0.55F * f;
         if (!this.golden && f > 0.82F) {
            thr = 0.35F + (f - 0.82F) * 4.0F;
         }

         return Math.sin(ph) > thr;
      } else {
         return false;
      }
   }

   private static void bolt(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, long t, int c) {
      int seed = (int)(t / 40L);
      float px = x0;
      float py = y0;
      float nx = -(y1 - y0);
      float ny = x1 - x0;
      float nl = (float)Math.max(1.0, Math.hypot(nx, ny));
      nx /= nl;
      ny /= nl;

      for (int i = 1; i <= 7; i++) {
         float u = i / 7.0F;
         float off = i == 7 ? 0.0F : (rnd(seed * 13 + i) - 0.5F) * 26.0F;
         float qx = x0 + (x1 - x0) * u + nx * off;
         float qy = y0 + (y1 - y0) * u + ny * off;
         line(g, px, py, qx, qy, 2.2F, c);
         line(g, px, py, qx, qy, 0.8F, -1);
         px = qx;
         py = qy;
      }
   }

   private void tierLabel(GuiGraphicsExtractor g, int w, int h, long t) {
      int k = this.tierNow(t);
      if (k > 0) {
         float fade = t > this.tOpen ? 1.0F - clamp((float)(t - this.tOpen) / 450.0F) : 1.0F;
         if (this.proj(0.0F, 2.7F, 24.0F)) {
            boolean low = this.stage != null && this.stage.room != null;
            // im Bossraum unter dem Altar, damit der Boss frei steht
            float x = low ? w / 2.0F : this.PX;
            float y = low ? h * 0.76F : Math.max(h * 0.12F, this.PY);
            long since = t - this.tierAt[k - 1];
            boolean flick = t >= this.tFlickA && t < this.tFlickB;
            boolean on = this.flickOn(t);
            boolean fizz = !this.golden && t >= this.tFlickB && t < this.tFlickB + 650L;
            if (fizz) {
               since = t - this.tFlickB;
            }

            float slam = clamp((float)since / 260.0F);
            int c = on ? Theme.gold(t / 120.0) : tierColor(k, t);
            boolean chest = this.proj(0.0F, 1.45F, 24.0F);
            float cx = this.PX;
            float cy = this.PY;
            if (since < 500L && chest && !fizz) {
               float f = (float)since / 500.0F;
               ring(g, cx, cy, 20.0F + 160.0F * easeOut(f), 8.0F + 70.0F * easeOut(f), 3.0F * (1.0F - f) + 0.5F, a(c, 1.0F - f));
               glow(g, cx, cy, 80.0F + 60.0F * f, c, (int)(200.0F * (1.0F - f)));
               line(g, cx, cy, x, y + 8.0F, 7.0F * (1.0F - f) + 1.0F, a(c, 0.75F * (1.0F - f)));
               line(g, cx, cy, x, y + 8.0F, 2.0F, a(-1, 0.9F * (1.0F - f)));

               for (int i = 0; i < 12; i++) {
                  double an = i * Math.PI / 6.0 + k * 0.4;
                  float d0 = 18.0F + 110.0F * easeOut(f);
                  float d1 = d0 + 10.0F + 14.0F * (1.0F - f);
                  line(
                     g,
                     x + (float)Math.cos(an) * d0,
                     y + 8.0F + (float)Math.sin(an) * d0 * 0.5F,
                     x + (float)Math.cos(an) * d1,
                     y + 8.0F + (float)Math.sin(an) * d1 * 0.5F,
                     2.0F,
                     a(c, 1.0F - f)
                  );
               }

               if (k >= 5) {
                  for (int i = 0; i < 20; i++) {
                     double an = i * Math.PI / 10.0 + t / 900.0;
                     float len = (90.0F + 70.0F * rnd(i * 17)) * easeOut(clamp((float)since / 300.0F));
                     line(
                        g,
                        x,
                        y + 8.0F,
                        x + (float)Math.cos(an) * len,
                        y + 8.0F + (float)Math.sin(an) * len * 0.6F,
                        3.0F * (1.0F - f) + 0.5F,
                        a(Theme.gold(i / 5.0), 0.8F * (1.0F - f))
                     );
                  }
               }
            }

            if (flick && on && chest) {
               float f = (float)(t - this.tFlickA) / (float)(this.tFlickB - this.tFlickA);
               bolt(g, cx, cy, x, y + 8.0F, t, a(Theme.gold(t / 90.0), 0.85F));
               glow(g, x, y + 8.0F, 50.0F + 50.0F * f, -11702, (int)(90.0F + 80.0F * f));
               glow(g, cx, cy, 40.0F + 40.0F * f, -11702, 90);
            }

            if (fizz) {
               float f = (float)(t - this.tFlickB) / 650.0F;
               float wdt = this.font.width(TIER[5]) * 2.2F;

               for (int i = 0; i < 18; i++) {
                  float px = x + (rnd(i * 31) - 0.5F) * wdt;
                  float py = y + 6.0F + f * (30.0F + 40.0F * rnd(i * 7));
                  g.fill((int)px, (int)py, (int)px + 2, (int)py + 2, a(i % 3 == 0 ? -8355712 : -5207504, 1.0F - f));
               }
            }

            float sc = (k >= 5 ? 2.6F : 2.0F) * (1.0F + 0.9F * (1.0F - easeOutBack(slam)));
            if (on) {
               sc *= 1.1F;
            }

            String s = on ? TIER[5] : TIER[Math.min(5, k)];
            float jx = on ? (rnd((int)(t / 30L)) - 0.5F) * 5.0F : 0.0F;
            glow2(g, x + jx, y + 7.0F * sc / 2.0F, this.font.width(s) * sc * 0.75F, 12.0F * sc, c, (int)(110.0F * fade * (on ? 1.6F : 1.0F)));
            this.text(g, s, x + jx, y, sc, a(c, fade * Math.min(1.0F, 0.4F + slam)));
            int n = 5;
            float pw = 10.0F;
            float px0 = x - (n - 1) * pw / 2.0F;

            for (int i = 0; i < n; i++) {
               boolean lit = i < k;
               int pc = lit ? tierColor(i + 1, t) : (i == 4 && on ? -11702 : -12566448);
               float r = lit ? 3.0F : 2.0F;
               g.fill((int)(px0 + i * pw - r), (int)(y + 10.0F * sc + 6.0F - r), (int)(px0 + i * pw + r), (int)(y + 10.0F * sc + 6.0F + r), a(pc, fade));
            }
         }
      }
   }

   private void bossFace(GuiGraphicsExtractor g, int w, int h, long t, float sp) {
      float al = clamp(sp * 1.7F) * (1.0F - clamp((float)(t - this.tOpen) / 500.0F));
      if (!(al <= 0.01F)) {
         String[] f = FACES[this.kind];
         int[] pc = FACE_COL[this.kind];
         float cell = h * 0.03F;
         float gap = Math.max(1.0F, cell * 0.3F);
         float x0 = w * 0.3F - 4.0F * cell + (float)Math.sin(t / 1700.0) * 4.0F;
         float y0 = h * 0.11F + (float)Math.sin(t / 1300.0) * 3.0F;
         al *= 0.75F;
         float kn = this.knock(t);
         glow2(g, x0 + 4.0F * cell, y0 + 4.0F * cell, 7.0F * cell, 6.0F * cell, this.lk.glow, (int)(70.0F * al));

         for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
               char ch = f[r].charAt(c);
               int col = ch == 'a' ? pc[0] : (ch == 'b' ? pc[1] : (ch == 'e' ? pc[2] : pc[3]));
               float x = x0 + c * cell;
               float y = y0 + r * cell;
               float tw = 0.22F + 0.18F * (float)Math.sin(t / 400.0 + r * 0.7 + c * 1.3);
               if (ch == 'e') {
                  float eg = 0.7F + 0.3F * kn;
                  glow(g, x + cell / 2.0F, y + cell / 2.0F, cell * (1.4F + kn), pc[2], (int)(220.0F * al * eg));
                  g.fill((int)x, (int)y, (int)(x + cell - gap), (int)(y + cell - gap), a(mix(pc[2], -1, 0.3F * kn), al));
               } else {
                  g.fill((int)x, (int)y, (int)(x + cell - gap), (int)(y + cell - gap), a(col, al * tw));
               }
            }
         }
      }
   }

   private void debris(GuiGraphicsExtractor g, long t) {
      float s = (float)(t - this.tOpen) / 1000.0F;

      for (int i = 0; i < 30; i++) {
         float vx = (rnd(i + 13000) - 0.5F) * 5.0F;
         float vy = 2.5F + rnd(i + 13001) * 3.5F;
         float vz = (rnd(i + 13002) - 0.5F) * 3.0F;
         float x = vx * s;
         float y = 1.8499999F + vy * s - 4.9F * s * s;
         float z = 24.0F + vz * s;
         Voxel.Part p = this.splM.parts.get(i);
         p.hide = y < 0.02F;
         if (!p.hide) {
            float an = s * (6.0F + 10.0F * rnd(i + 13004)) + i;
            float al = 1.0F - clamp((s - 0.9F) / 0.5F);
            p.ox = x * 16.0F;
            p.oy = y * 16.0F;
            p.oz = (z - 24.0F) * 16.0F;
            p.rx = an;
            p.ry = an * 0.7F + i;
            p.col = a(-1, al);
            if (i % 3 == 0 && this.proj(x, y, z)) {
               glow(g, this.PX, this.PY, this.PS * 0.25F, this.golden ? -8080 : Theme.hue(i / 30.0), (int)(120.0F * al));
            }
         }
      }

      Voxel.draw(g, this.splM, this.vcam, this.fS, this.cxS, this.horS, 0.0F, 0.0F, 24.0F, 0.0F, 0.0625F, this.vl, -1.0F, 0, null);
   }

   private void shards(GuiGraphicsExtractor g, float x, float y, long t) {
      float f = clamp((float)(t - this.tCol) / 520.0F);
      if (!(f >= 1.0F)) {
         if (f < 0.25F) {
            glow(g, x, y, this.cardH * (0.6F + f * 2.0F), -1, (int)(230.0F * (1.0F - f * 4.0F)));
         }

         int nx = 4;
         int ny = 6;
         float cw = this.cardW / nx;
         float ch = this.cardH / ny;

         for (int i = 0; i < nx; i++) {
            for (int j = 0; j < ny; j++) {
               float lx = -this.cardW / 2.0F + cw * (i + 0.5F);
               float ly = -this.cardH / 2.0F + ch * (j + 0.5F);
               int id2 = i * 7 + j * 13;
               float len = (float)Math.max(1.0, Math.hypot(lx, ly));
               float dx = lx / len + (rnd(id2 + 14000) - 0.5F) * 0.8F;
               float dy = ly / len + (rnd(id2 + 14001) - 0.5F) * 0.8F;
               float dist = easeOut(f) * this.cardH * (0.6F + 0.6F * rnd(id2 + 14002));
               float px2 = x + lx + dx * dist;
               float py2 = y + ly + dy * dist + f * f * this.cardH * 0.7F;
               int c = this.golden ? Theme.gold(id2 * 0.05 + t / 500.0) : Theme.hue(id2 / 40.0 + t / 1500.0);
               g.pose().pushMatrix();
               g.pose().translate(px2, py2);
               g.pose().rotate((rnd(id2 + 14003) - 0.5F) * 8.0F * f);
               float sc = 1.0F - f * 0.6F;
               g.pose().scale(sc, sc);
               g.fill((int)(-cw / 2.0F), (int)(-ch / 2.0F), (int)(cw / 2.0F), (int)(ch / 2.0F), a(mix(this.col, -16777216, 0.55F), 1.0F - f));
               g.fill((int)(-cw / 2.0F), (int)(-ch / 2.0F), (int)(cw / 2.0F), (int)(-ch / 2.0F) + 1, a(c, 1.0F - f));
               g.fill((int)(-cw / 2.0F), (int)(-ch / 2.0F), (int)(-cw / 2.0F) + 1, (int)(ch / 2.0F), a(c, 1.0F - f));
               g.pose().popMatrix();
            }
         }
      }
   }

   private void fireworks(GuiGraphicsExtractor g, int w, int h, long t) {
      long rt = t - this.tRev;
      float fade = t >= this.tCol ? 1.0F - clamp((float)(t - this.tCol) / 350.0F) : 1.0F;

      for (int b = 0; b < FW.length; b++) {
         float age = (float)(rt - FW[b]) / 1100.0F;
         if (!(age < 0.0F) && !(age >= 1.0F)) {
            float bx = w * (0.12F + 0.76F * rnd(b * 3 + 15000));
            float by = h * (0.12F + 0.3F * rnd(b * 3 + 15001));
            if (Math.abs(bx - this.cardX) < this.cardW * 0.8F) {
               bx += (bx < this.cardX ? -1 : 1) * this.cardW;
            }

            float R = h * (0.12F + 0.06F * rnd(b + 15002));
            int n = 34;
            if (age < 0.15F) {
               glow(g, bx, by, R * 0.6F, -1, (int)(200.0F * (1.0F - age / 0.15F)));
            }

            for (int i = 0; i < n; i++) {
               double an = i * Math.PI * 2.0 / n + b;
               float e = easeOut(age);
               float x = bx + (float)Math.cos(an) * R * e;
               float y = by + (float)Math.sin(an) * R * e + age * age * R * 0.8F;
               int c = this.golden ? Theme.gold(i * 0.05 + b) : Theme.hue(b * 0.17 + (float)i / n * 0.25);
               float al = (1.0F - age) * fade;
               float tx = bx + (float)Math.cos(an) * R * easeOut(Math.max(0.0F, age - 0.06F));
               float ty = by + (float)Math.sin(an) * R * easeOut(Math.max(0.0F, age - 0.06F)) + age * age * R * 0.8F;
               line(g, tx, ty, x, y, 1.0F, a(c, al * 0.6F));
               boolean tw = age > 0.6F && rnd(i + (int)(t / 60L)) > 0.6F;
               if (!tw) {
                  g.fill((int)x, (int)y, (int)x + 2, (int)y + 2, a(c, al));
               }
            }
         }
      }
   }

   public boolean isPauseScreen() {
      return false;
   }

   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      return true;
   }

   public boolean keyPressed(KeyEvent e) {
      if (e.key() == InputConstants.KEY_R) {
         long t = this.el();
         if (t < this.tCol) {
            this.skipMs = this.skipMs + (this.tCol - t);
            this.last = this.tCol - 1L;
            this.skipped = true;
         } else {
            this.onClose();
         }

         return true;
      } else {
         return super.keyPressed(e);
      }
   }

   public void removed() {
      super.removed();
      if (this.perfN > 0) {
         LoggerFactory.getLogger("SkyNet")
            .info(
               "[SkyNet-Reveal] {} frames, avg {} ms, max {} ms (start {} ms)",
               new Object[]{
                  this.perfN,
                  String.format(Locale.ROOT, "%.2f", this.perfSum / 1000000.0 / this.perfN),
                  String.format(Locale.ROOT, "%.2f", this.perfMax / 1000000.0),
                  this.skipMs
               }
            );
      }

      SpinHooks.end();
      net.skynet.common.Clip.end(this.el() >= this.tName + 500L);
      if (this.floor == 0) {
         Drops.spinFinished(this.name);
      }
   }

   // ===== Dungeon-Floors (F1 Bonzo … F7 Necron) =====
   private static final int[] FLOOR_KIND = new int[]{0, 2, 0, 2, 1, 5, 4, 3};
   private static final float[] FLOOR_H = new float[]{5.6F, 5.4F, 5.6F, 5.2F, 6.0F, 5.6F, 8.6F, 6.6F};
   private static final int[] FLOOR_EYE = new int[]{-53200, -1, -65536, -11141121, -11141291, -5635926, -22016, -7667457};
   private static final RevealScreen.Look[] FLOOR_LOOKS = new RevealScreen.Look[]{
      null,
      new RevealScreen.Look("Bonzo's Circus", 0xFF14081E, 0xFF3A1640, 0xFF2A1A30, 0xFF120A14, 0xFFE060A0, 0xFFFF5555, 0xFF7A6A8A, 0xFFFFD040, 0xFF5A3A6A),
      new RevealScreen.Look("Scarf's Crypt", 0xFF0A0A12, 0xFF2A1418, 0xFF22161A, 0xFF0C0808, 0xFF8A3030, 0xFFAA0000, 0xFF5A5050, 0xFFFF6060, 0xFF3A2A2A),
      new RevealScreen.Look("Professor's Lab", 0xFF06101A, 0xFF0E2A3A, 0xFF143040, 0xFF061018, 0xFF40A0C0, 0xFF55FFFF, 0xFF5A7080, 0xFF80E0FF, 0xFF304858),
      new RevealScreen.Look("Thorn's Den", 0xFF061006, 0xFF14301A, 0xFF183A20, 0xFF081408, 0xFF60C060, 0xFF55FF55, 0xFF4A604A, 0xFFA0FF80, 0xFF2E4A2E),
      new RevealScreen.Look("Livid's Arena", 0xFF0A0614, 0xFF241038, 0xFF1E1230, 0xFF0A0612, 0xFF9050C0, 0xFFAA00AA, 0xFF5A4A6A, 0xFFE080FF, 0xFF3A2A4A),
      new RevealScreen.Look("Sadan's Tomb", 0xFF140A04, 0xFF3A2010, 0xFF40281A, 0xFF140A06, 0xFFC08040, 0xFFFFAA00, 0xFF8A6A4A, 0xFFFFD080, 0xFF5A4030),
      new RevealScreen.Look("Necron's Throne", 0xFF050208, 0xFF1A0A24, 0xFF1A1020, 0xFF060308, 0xFF6A3090, 0xFF8B00FF, 0xFF3A3040, 0xFFC080FF, 0xFF2A2030)
   };
   private static final int[] LIVID_C = new int[]{-1, 0xFFFF55FF, 0xFFFFFF55, 0xFF55FF55, 0xFFAAAAAA, 0xFF00AA00, 0xFF5555FF, 0xFFAA00AA, 0xFFFF5555};
   private static final int[] BALLOON_C = new int[]{0xFFFF5555, 0xFF55FF55, 0xFF5555FF, 0xFFFFFF55, 0xFFFF55FF, 0xFF55FFFF};

   private String dispName() {
      return this.floor == 0
         ? this.type.display
         : (this.master ? "Master Mode " : "Floor ") + this.floor + " · " + net.skynet.dungeons.Gamble.BOSS[this.floor];
   }

   private int dispColor() {
      return this.floor == 0 ? this.type.color : (this.master ? -43691 : net.skynet.dungeons.Gamble.COLOR[this.floor]);
   }

   private int eyeCol() {
      return this.floor > 0 ? FLOOR_EYE[this.floor] : EYE_C[this.kind];
   }

   private long fx0() {
      return this.tSum + 150L;
   }

   /** F6: Schritte des Giants (0..1 kurz nach jedem Aufstampfen). */
   private float stomp(long t) {
      long t0 = this.fx0();
      if (t >= t0 && t <= this.tOpen + 400L) {
         long ph = (t - t0) % 1100L;
         return ph < 260L ? 1.0F - (float)ph / 260.0F : 0.0F;
      } else {
         return 0.0F;
      }
   }

   private boolean beatCrossed(long t, long period) {
      long t0 = this.fx0();
      return this.last >= t0 && t <= this.tOpen + 400L && (t - t0) / period != (this.last - t0) / period;
   }

   private void floorSounds(long t) {
      if (this.crossed(t, this.tSum + 100L)) {
         switch (this.floor) {
            case 1 -> {
               snd("entity.firework_rocket.twinkle", 1.0F, 0.8F);
               snd("entity.villager.celebrate", 0.7F, 0.8F);
            }
            case 2 -> snd("entity.evoker.prepare_summon", 0.7F, 0.9F);
            case 3 -> snd("entity.elder_guardian.curse", 0.8F, 0.7F);
            case 4 -> snd("entity.ghast.warn", 0.6F, 0.7F);
            case 5 -> snd("entity.illusioner.cast_spell", 0.6F, 0.9F);
            case 6 -> snd("entity.ravager.roar", 0.5F, 1.0F);
            default -> snd("entity.wither.spawn", 0.9F, 0.6F);
         }

         if (this.master) {
            snd("entity.wither.ambient", 0.5F, 0.5F);
         }
      }

      this.actSounds(t);
      if (this.floor == 6 && this.beatCrossed(t, 1100L)) {
         snd("entity.ravager.step", 0.5F, 1.0F);
         snd("entity.generic.explode", 0.4F, 0.35F);
      }

      if (this.floor == 7 && this.beatCrossed(t, 700L)) {
         snd("entity.wither.shoot", 0.8F + rnd((int)(t / 700L)) * 0.3F, 0.45F);
      }

      if (this.floor == 3 && this.beatCrossed(t, 1600L)) {
         snd("entity.guardian.attack", 1.0F, 0.5F);
      }
   }

   /** Floor-Effekte über der Szene (gleiche Kamera/Shake wie der Boss). */
   private void floorFx(GuiGraphicsExtractor g, int w, int h, long t) {
      long t0 = this.fx0();
      if (t >= t0 - 300L && t <= this.tOpen + 1700L) {
         float k = clamp((float)(t - t0 + 300L) / 900.0F) * (1.0F - clamp((float)(t - this.tOpen - 900L) / 800.0F));
         if (!(k <= 0.0F)) {
            float ts = (float)(t - t0) / 1000.0F;
            float H = FLOOR_H[this.floor] * (this.golden ? 1.06F : 1.0F);
            switch (this.floor) {
               case 1 -> this.fxBonzo(g, w, h, ts, k);
               case 2 -> this.fxScarf(g, t, ts, k);
               case 3 -> this.fxProfessor(g, t, ts, k, H);
               case 4 -> this.fxThorn(g, w, h, ts, k);
               case 5 -> this.fxLivid(g, t, k);
               case 6 -> this.fxSadan(g, t, k);
               default -> this.fxWither(g, w, t, ts, k, H);
            }

            if (this.master) {
               g.fillGradient(0, 0, w, h, a(-5636096, 0.12F * k), a(-5636096, 0.03F * k));
            }
         }
      }
   }

   private void fxBonzo(GuiGraphicsExtractor g, int w, int h, float ts, float k) {
      for (int i = 0; i < 14; i++) {
         float x = (rnd(i + 30100) - 0.5F) * 16.0F;
         float z = 22.0F + rnd(i + 30101) * 14.0F;
         float ph = (ts * 0.18F + rnd(i + 30102)) % 1.0F;
         if (this.proj(x, ph * 10.0F, z)) {
            float r = this.PS * 0.45F;
            float bx = this.PX + (float)Math.sin(ts * 1.3F + i) * this.PS * 0.2F;
            float by = this.PY;
            float al = k * Math.min(1.0F, (1.0F - ph) * 3.0F);
            line(g, bx, by + r * 1.05F, bx + (float)Math.sin(ts * 2.0F + i) * r * 0.4F, by + r * 3.2F, 1.0F, a(-2236963, al * 0.7F));
            ellipse(g, bx, by, r * 0.85F, r * 1.05F, a(BALLOON_C[i % 6], al * 0.92F));
            disc(g, bx - r * 0.3F, by - r * 0.4F, r * 0.2F, a(-1, al * 0.6F));
         }
      }

      for (int i = 0; i < 50; i++) {
         float x = rnd(i + 30200) * w;
         float y = (rnd(i + 30201) * h + ts * (40.0F + 40.0F * rnd(i + 30202))) % h;
         float sw = (float)Math.sin(ts * 4.0F + i) * 3.0F;
         g.fill((int)(x + sw), (int)y, (int)(x + sw) + 2, (int)y + 3, a(BALLOON_C[i % 6], 0.7F * k));
      }
   }

   private void fxScarf(GuiGraphicsExtractor g, long t, float ts, float k) {
      int[] mc = new int[]{-1, -11184641, -11141291, -43691};
      if (t >= this.tOpen) {
         return;
      }

      // Aktion: die Diener spiralen in den Beschwörungskreis vor der Kamera.
      float cv = easeIn(clamp(this.actU(t)));

      for (int i = 0; i < 4; i++) {
         double an = ts * (1.1F + 3.0F * cv) + i * Math.PI / 2.0;
         float x = (float)Math.cos(an) * 4.4F * (1.0F - cv);
         float z = (29.0F + (float)Math.sin(an) * 3.2F) * (1.0F - cv) + 25.5F * cv;
         if (cv < 0.5F && this.proj(x, 0.02F, z)) {
            ring(g, this.PX, this.PY, this.PS * 0.9F, this.PS * 0.28F, 1.5F, a(-5636096, 0.75F * k * (1.0F - cv * 2.0F)));
         }

         if (this.proj(x, (2.2F + 0.4F * (float)Math.sin(ts * 2.0F + i)) * (1.0F - cv) + 0.5F * cv, z)) {
            float s = this.PS * 0.55F;
            glow(g, this.PX, this.PY, this.PS * 1.2F, mc[i], (int)(130.0F * k));
            g.fill((int)(this.PX - s / 2.0F), (int)(this.PY - s / 2.0F), (int)(this.PX + s / 2.0F), (int)(this.PY + s / 2.0F), a(-1513259, k));
            g.fill((int)(this.PX - s * 0.35F), (int)(this.PY - s * 0.15F), (int)(this.PX - s * 0.05F), (int)(this.PY + s * 0.1F), a(-16777216, k));
            g.fill((int)(this.PX + s * 0.05F), (int)(this.PY - s * 0.15F), (int)(this.PX + s * 0.35F), (int)(this.PY + s * 0.1F), a(-16777216, k));
            g.fill((int)(this.PX - s * 0.3F), (int)(this.PY + s * 0.25F), (int)(this.PX + s * 0.3F), (int)(this.PY + s * 0.35F), a(-16777216, k));
         }
      }
   }

   private void fxProfessor(GuiGraphicsExtractor g, long t, float ts, float k, float H) {
      float s = H / this.bossM.height;
      long cyc = (t - this.fx0()) % 1600L;
      float beam = cyc < 700L ? (float)Math.sin(cyc / 700.0 * Math.PI) : 0.0F;

      for (int i = 0; i < 4; i++) {
         double an = ts * 0.9 + i * Math.PI / 2.0;
         float gx = (float)Math.cos(an) * 17.0F * s;
         float gz = 29.0F + (float)Math.sin(an) * 12.0F * s;
         float gy = (20.0F + 3.0F * (float)Math.sin(ts * 1.6 + i)) * s;
         if (this.proj(gx, gy, gz)) {
            float x0 = this.PX;
            float y0 = this.PY;
            glow(g, x0, y0, this.PS * 0.9F, -11141121, (int)(90.0F * k));
            if (t >= this.tAct) {
               // Aktion: alle Laser auf einen Punkt bündeln.
               float e = easeIn(clamp(this.actU(t)));
               if (t < this.tOpen && this.proj(0.0F, 2.6F, 25.5F)) {
                  int lc = mix(-5635841, -1, e * 0.6F);
                  line(g, x0, y0, this.PX, this.PY, 1.0F + 4.0F * e, a(lc, 0.5F + 0.4F * e));
                  line(g, x0, y0, this.PX, this.PY, 1.0F, a(-1, 0.6F + 0.4F * e));
               }
            } else if (beam > 0.0F && this.proj((rnd(i + (int)(t / 1600L) * 7) - 0.5F) * 6.0F, 0.0F, 21.0F + i)) {
               line(g, x0, y0, this.PX, this.PY, 1.0F + 2.5F * beam, a(-5635841, 0.85F * beam * k));
               line(g, x0, y0, this.PX, this.PY, 1.0F, a(-1, beam * k));
               glow(g, this.PX, this.PY, this.PS * 0.8F * beam, -11141121, (int)(160.0F * beam * k));
            }
         }
      }
   }

   private void fxThorn(GuiGraphicsExtractor g, int w, int h, float ts, float k) {
      g.fillGradient(0, (int)this.horS - 20, w, h, a(-14054870, 0), a(-14054870, 0.28F * k));

      for (int i = 0; i < 24; i++) {
         float x = (rnd(i + 30400) * 34.0F + ts * 1.1F * (0.4F + rnd(i + 30401))) % 34.0F - 17.0F;
         float z = 19.0F + rnd(i + 30402) * 17.0F;
         float y = 0.5F + rnd(i + 30403) * 1.8F + 0.3F * (float)Math.sin(ts + i);
         if (this.proj(x, y, z)) {
            float r = this.PS * (2.0F + rnd(i + 30404) * 1.6F) * (1.0F + 0.1F * (float)Math.sin(ts * 1.7F + i));
            glow2(g, this.PX, this.PY, r, r * 0.45F, i % 3 == 0 ? -7798972 : -12277214, (int)(80.0F * k));
         }
      }

      for (int i = 0; i < 6; i++) {
         double an = ts * 1.7F + i * 1.05F;
         if (this.proj((float)Math.cos(an) * 5.5F, 3.5F + (float)Math.sin(ts * 3.0F + i) * 1.2F, 29.0F + (float)Math.sin(an) * 3.0F)) {
            float s = this.PS * 0.35F;
            float flap = (float)Math.sin(ts * 14.0F + i) * s * 0.6F;
            poly(g, a(-15132391, k), this.PX, this.PY, this.PX - s * 1.4F, this.PY - flap, this.PX - s * 0.5F, this.PY + s * 0.3F);
            poly(g, a(-15132391, k), this.PX, this.PY, this.PX + s * 1.4F, this.PY - flap, this.PX + s * 0.5F, this.PY + s * 0.3F);
            disc(g, this.PX, this.PY, s * 0.35F, a(-11141291, k));
         }
      }
   }

   private void fxLivid(GuiGraphicsExtractor g, long t, float k) {
      float ts = this.lividTs(t);
      int real = this.lividReal(t);
      float au = this.actU(t);

      for (int i = 0; i < 8; i++) {
         if (au >= 0.0F && au >= lividGone(i, real)) {
            continue;
         }

         double an = i * Math.PI * 2.0 / 8.0 + ts * 0.35F;
         float x = (float)Math.cos(an) * 6.8F;
         float z = 30.5F + (float)Math.sin(an) * 3.0F;
         if (this.proj(x, 0.0F, z)) {
            float u = this.PS * 0.42F;
            float fx = this.PX;
            float fy = this.PY;
            int c = LIVID_C[1 + i];
            float al = k * (i == real ? 1.0F : 0.75F);
            glow2(g, fx, fy, u * 1.6F, u * 0.4F, -16777216, (int)(150.0F * k));
            g.fill((int)(fx - u * 0.45F), (int)(fy - u * 1.5F), (int)(fx + u * 0.45F), (int)fy, a(shade(c, 0.35F), al));
            g.fill((int)(fx - u * 0.5F), (int)(fy - u * 3.0F), (int)(fx + u * 0.5F), (int)(fy - u * 1.5F), a(shade(c, 0.6F), al));
            g.fill((int)(fx - u * 0.45F), (int)(fy - u * 3.9F), (int)(fx + u * 0.45F), (int)(fy - u * 3.0F), a(c, al));
            g.fill((int)(fx - u * 0.3F), (int)(fy - u * 3.55F), (int)(fx - u * 0.1F), (int)(fy - u * 3.4F), a(-16777216, al));
            g.fill((int)(fx + u * 0.1F), (int)(fy - u * 3.55F), (int)(fx + u * 0.3F), (int)(fy - u * 3.4F), a(-16777216, al));
            if (i == real) {
               glow(g, fx, fy - u * 2.0F, u * 3.0F, c, (int)(110.0F * k));
            }

            this.text(g, "?", fx, fy - u * 5.0F, Math.max(0.6F, u / 10.0F), a(c, al));
         }
      }
   }

   private void fxSadan(GuiGraphicsExtractor g, long t, float k) {
      long t0 = this.fx0();
      if (t >= t0) {
         float ph = (float)((t - t0) % 1100L) / 1100.0F;
         if (this.proj(0.0F, 0.02F, 29.0F)) {
            float r = this.PS * (1.5F + ph * 9.0F);
            ring(g, this.PX, this.PY, r, r * 0.25F, 2.0F, a(-4161468, (1.0F - ph) * 0.8F * k));
            glow2(g, this.PX, this.PY, r * 0.8F, r * 0.2F, -6729165, (int)(120.0F * (1.0F - ph) * k));
         }

         for (int i = 0; i < 18; i++) {
            float fall = ph * 9.0F;
            float x = (rnd(i + 30600 + (int)((t - t0) / 1100L) * 31) - 0.5F) * 16.0F;
            if (this.proj(x, 9.0F - fall - rnd(i + 30601) * 2.0F, 24.0F + rnd(i + 30602) * 10.0F)) {
               int s = Math.max(2, (int)(this.PS * 0.22F));
               g.fill((int)this.PX, (int)this.PY, (int)this.PX + s, (int)this.PY + s, a(i % 2 == 0 ? -7376843 : -9682394, (1.0F - ph) * k));
            }
         }
      }
   }

   private void fxWither(GuiGraphicsExtractor g, int w, long t, float ts, float k, float H) {
      if (this.proj(0.0F, H * 0.6F, 29.0F)) {
         glow(g, this.PX, this.PY, this.PS * H * 0.9F, -10874752, (int)(90.0F * k));
      }

      for (int i = 0; i < 6; i++) {
         long per = 2100L;
         long tt = t - this.fx0() + i * 350L;
         if (tt >= 0L) {
            float ph = (float)(tt % per) / per;
            int n = (int)(tt / per) * 6 + i;
            float sx = (i % 3 - 1) * 1.6F;
            float x = sx + ((rnd(n + 30700) - 0.5F) * 9.0F - sx) * ph;
            float y = H * 0.9F + (1.5F + rnd(n + 30701) * 3.0F - H * 0.9F) * ph;
            float z = 29.0F - 24.0F * ph;
            if (this.proj(x, y, z)) {
               float s = this.PS * 0.55F;
               float al = k * Math.min(1.0F, (1.0F - ph) * 4.0F);
               for (int j = 1; j <= 3; j++) {
                  if (this.proj(sx + (x - sx) * (ph - j * 0.04F) / Math.max(0.01F, ph), y + j * 0.15F, z + j * 1.0F)) {
                     glow(g, this.PX, this.PY, s * (1.0F - j * 0.2F), -12566464, (int)(70.0F * al));
                  }
               }

               this.proj(x, y, z);
               g.fill((int)(this.PX - s / 2.0F), (int)(this.PY - s / 2.0F), (int)(this.PX + s / 2.0F), (int)(this.PY + s / 2.0F), a(-14540254, al));
               g.fill((int)(this.PX - s * 0.32F), (int)(this.PY - s * 0.12F), (int)(this.PX - s * 0.08F), (int)(this.PY + s * 0.08F), a(-11141121, al));
               g.fill((int)(this.PX + s * 0.08F), (int)(this.PY - s * 0.12F), (int)(this.PX + s * 0.32F), (int)(this.PY + s * 0.08F), a(-11141121, al));
            }
         }
      }

      long lc = (t - this.fx0()) % 900L;
      if (lc < 160L && this.proj((rnd((int)(t / 900L)) - 0.5F) * 3.0F, H * 0.95F, 29.0F)) {
         float bx = this.PX;
         float by = this.PY;
         float x0 = bx + (rnd((int)(t / 900L) + 5) - 0.5F) * w * 0.5F;
         bolt(g, x0, 0.0F, bx, by, t, a(-4161281, k));
         g.fill(0, 0, w, (int)this.horS * 2, a(-7667457, 0.12F * k * (1.0F - lc / 160.0F)));
      }
   }
   // ===== Floor-Aktion: der Drop kommt aus einer Boss-Mechanik statt aus der Truhe =====
   private static final long ACT_MS = 2200L;
   private static final float[] LIVID_HIT = new float[]{0.28F, 0.52F, 0.76F, 1.0F};
   private static final int[] CRIT_C = new int[]{-1, -171, -22016, -43691};

   /** 0 beim Start der Aktion (tAct), 1 beim Drop (tOpen), danach > 1. */
   private float actU(long t) {
      return (float)(t - this.tAct) / (float)ACT_MS;
   }

   private long actAt(float u) {
      return this.tAct + (long)(u * ACT_MS);
   }

   private float floorH() {
      return FLOOR_H[this.floor] * (this.golden ? 1.06F : 1.0F);
   }

   private float lividTs(long t) {
      return (float)(Math.min(t, this.tAct) - this.fx0()) / 1000.0F;
   }

   /** Echter Livid: vor der Aktion wechselnd, ab der Aktion der vorderste Klon. */
   private int lividReal(long t) {
      if (t < this.tAct) {
         return (int)(Math.max(0.0F, (float)(t - this.fx0()) / 1000.0F) * 1.2F) % 8;
      }

      float ts = this.lividTs(t);
      int best = 0;
      float bz = Float.MAX_VALUE;

      for (int i = 0; i < 8; i++) {
         float z = (float)Math.sin(i * Math.PI * 2.0 / 8.0 + ts * 0.35F);
         if (z < bz) {
            bz = z;
            best = i;
         }
      }

      return best;
   }

   private float[] lividPos(int i, long t) {
      double an = i * Math.PI * 2.0 / 8.0 + this.lividTs(t) * 0.35F;
      return new float[]{(float)Math.cos(an) * 6.8F, 0.0F, 30.5F + (float)Math.sin(an) * 3.0F};
   }

   /** u, bei dem Klon i getroffen wird: falsche Klone bei Krit 1–3, der echte beim Drop. */
   private static float lividGone(int i, int real) {
      int k = (i - real + 8) % 8;
      if (k == 0) {
         return LIVID_HIT[3];
      }

      int j = k - 1;
      return j < 3 ? LIVID_HIT[0] : (j < 5 ? LIVID_HIT[1] : LIVID_HIT[2]);
   }

   /** Weltpunkt, aus dem die Karte beim Drop kommt. */
   private float[] dropSrc() {
      switch (this.floor) {
         case 1:
            return new float[]{0.0F, 3.4F, 25.5F};
         case 2:
            return new float[]{0.0F, 0.35F, 25.5F};
         case 3:
            return new float[]{0.0F, 2.6F, 25.5F};
         case 4:
            return new float[]{0.0F, 0.25F + this.floorH() * 0.55F, 29.0F};
         case 5:
            float[] p = this.lividPos(this.lividReal(this.tOpen), this.tOpen);
            return new float[]{p[0], 1.3F, p[2]};
         case 6:
            return new float[]{0.0F, 0.25F, 25.6F};
         default:
            return new float[]{0.0F, 0.4F, 25.5F};
      }
   }

   private int floorCol() {
      return this.master ? -43691 : net.skynet.dungeons.Gamble.COLOR[this.floor];
   }

   private void floorAct(GuiGraphicsExtractor g, int w, int h, long t) {
      float u = this.actU(t);
      if (!(u < 0.0F) && !(u > 1.8F)) {
         float post = u >= 1.0F ? (u - 1.0F) * ACT_MS / 1000.0F : -1.0F;
         switch (this.floor) {
            case 1 -> this.actBonzo(g, t, u, post);
            case 2 -> this.actScarf(g, u, post);
            case 3 -> this.actProfessor(g, t, u, post);
            case 4 -> this.actThorn(g, t, u, post);
            case 5 -> this.actLivid(g, t, u, post);
            case 6 -> this.actSadan(g, t, u, post);
            default -> this.actWither(g, w, t, u, post);
         }

         if (post >= 0.0F && post < 0.6F) {
            float[] s = this.dropSrc();
            if (this.proj(s[0], s[1], s[2])) {
               float q = post / 0.6F;
               int c = this.floorCol();
               glow(g, this.PX, this.PY, this.PS * (1.0F + 5.0F * easeOut(q)), c, (int)(230.0F * (1.0F - q)));
               glow(g, this.PX, this.PY, this.PS * (0.6F + 2.0F * easeOut(q)), -1, (int)(220.0F * (1.0F - q)));
               float r = this.PS * (0.8F + 9.0F * easeOut(q));
               ring(g, this.PX, this.PY, r, r * 0.6F, 2.5F, a(c, 1.0F - q));

               for (int i = 0; i < 12; i++) {
                  double an = i * Math.PI / 6.0 + rnd(i + 31000);
                  float len = this.PS * (2.0F + 6.0F * easeOut(q)) * (0.6F + 0.4F * rnd(i + 31001));
                  line(g, this.PX, this.PY, this.PX + (float)Math.cos(an) * len, this.PY + (float)Math.sin(an) * len, 2.0F, a(mix(c, -1, 0.5F), 0.8F * (1.0F - q)));
               }
            }
         }
      }
   }

   /** F1: Bonzo lässt einen Geschenk-Ballon steigen, der beim Drop platzt. */
   private void actBonzo(GuiGraphicsExtractor g, long t, float u, float post) {
      float H = this.floorH();
      if (post < 0.0F) {
         float m = easeInOut(clamp(u / 0.8F));
         float inf = 1.0F + 0.55F * easeIn(clamp((u - 0.72F) / 0.28F));
         float jit = u > 0.8F ? (rnd((int)(t / 30L)) - 0.5F) * 0.6F * (u - 0.8F) : 0.0F;
         float x = 1.6F * (1.0F - m) + (float)Math.sin(u * 9.0F) * 0.25F * m + jit;
         float y = H * 0.8F * (1.0F - m) + 3.4F * m + 0.15F * (float)Math.sin(u * 14.0F);
         float z = 29.0F - 3.5F * m;
         if (this.proj(x, y, z)) {
            float r = this.PS * 0.8F * inf;
            float bx = this.PX;
            float by = this.PY;
            line(g, bx, by + r * 1.05F, bx + (float)Math.sin(u * 11.0F) * r * 0.15F, by + r * 2.1F, 1.0F, -2236963);
            g.fill((int)(bx - r * 0.42F), (int)(by + r * 2.1F), (int)(bx + r * 0.42F), (int)(by + r * 2.9F), -5635926);
            g.fill((int)(bx - r * 0.06F), (int)(by + r * 2.1F), (int)(bx + r * 0.06F), (int)(by + r * 2.9F), -10496);
            g.fill((int)(bx - r * 0.42F), (int)(by + r * 2.44F), (int)(bx + r * 0.42F), (int)(by + r * 2.56F), -10496);
            glow(g, bx, by, r * 2.0F, -10496, 90);
            ellipse(g, bx, by, r * 0.85F, r * 1.05F, -10496);
            ellipse(g, bx, by, r * 0.72F, r * 0.92F, -12256);
            disc(g, bx - r * 0.3F, by - r * 0.45F, r * 0.18F, a(-1, 0.8F));
            this.text(g, "?", bx, by - r * 0.35F, Math.max(0.8F, r / 9.0F), -5635926);
         }
      } else if (post < 1.4F && this.proj(0.0F, 3.4F, 25.5F)) {
         float cx = this.PX;
         float cy = this.PY;
         float ps = this.PS;

         for (int i = 0; i < 70; i++) {
            double an = rnd(i + 31100) * Math.PI * 2.0;
            float v = ps * (2.0F + 5.0F * rnd(i + 31101));
            float px = cx + (float)Math.cos(an) * v * post;
            float py = cy + (float)Math.sin(an) * v * post * 0.7F + ps * 3.5F * post * post;
            int s = Math.max(2, (int)(ps * 0.12F));
            g.fill((int)px, (int)py, (int)px + s, (int)py + s * 2, a(BALLOON_C[i % 6], 1.0F - post / 1.4F));
         }

         if (post < 0.7F) {
            this.text(g, "POP!", cx, cy - ps * (1.5F + post * 2.0F), Math.max(1.5F, ps / 5.0F) * (1.0F + post), a(-10496, 1.0F - post / 0.7F));
         }
      }
   }

   /** F2: Scarfs Diener fliegen in den Beschwörungskreis, daraus steigt der Drop. */
   private void actScarf(GuiGraphicsExtractor g, float u, float post) {
      float k = post < 0.0F ? 1.0F : 1.0F - clamp(post / 1.2F);
      if (!(k <= 0.0F) && this.proj(0.0F, 0.02F, 25.5F)) {
         float cx = this.PX;
         float cy = this.PY;
         float R = this.PS * (0.6F + 2.0F * easeOut(clamp(u)));
         glow2(g, cx, cy, R * 1.4F, R * 0.4F, -5636096, (int)(140.0F * k));
         ring(g, cx, cy, R, R * 0.27F, 2.5F, a(-43691, 0.9F * k));
         ring(g, cx, cy, R * 0.75F, R * 0.2F, 1.5F, a(-5636096, 0.8F * k));
         float[] px = new float[5];
         float[] py = new float[5];

         for (int i = 0; i < 5; i++) {
            double an = i * Math.PI * 2.0 / 5.0 + u * 2.0F;
            px[i] = cx + (float)Math.cos(an) * R * 0.75F;
            py[i] = cy + (float)Math.sin(an) * R * 0.2F;
         }

         for (int i = 0; i < 5; i++) {
            line(g, px[i], py[i], px[(i + 2) % 5], py[(i + 2) % 5], 1.5F, a(-43691, 0.7F * k));
         }

         if (post >= 0.0F && post < 1.0F) {
            float q = 1.0F - post;
            g.fillGradient((int)(cx - R * 0.35F), 0, (int)(cx + R * 0.35F), (int)cy, a(-5636096, 0), a(-43691, 0.6F * q));
            g.fillGradient((int)(cx - R * 0.12F), 0, (int)(cx + R * 0.12F), (int)cy, a(-1, 0), a(-1, 0.8F * q));
         }
      }
   }

   /** F3: Die Guardians bündeln ihre Laser in einem Punkt, der beim Drop platzt. */
   private void actProfessor(GuiGraphicsExtractor g, long t, float u, float post) {
      if (post < 0.0F && this.proj(0.0F, 2.6F, 25.5F)) {
         float cx = this.PX;
         float cy = this.PY;
         float e = easeIn(clamp(u));
         int c = mix(-11141121, -1, e * 0.7F);
         glow(g, cx, cy, this.PS * (0.4F + 1.6F * e), c, (int)(120.0F + 120.0F * e));

         for (int i = 0; i < 8; i++) {
            double an = rnd(i + (int)(t / 60L) * 9) * Math.PI * 2.0;
            float len = this.PS * (0.5F + 1.5F * e) * rnd(i + 31300 + (int)(t / 60L));
            line(g, cx, cy, cx + (float)Math.cos(an) * len, cy + (float)Math.sin(an) * len, 1.5F, a(-1, 0.8F * e));
         }
      }
   }

   /** F4: Pfeile auf Thorn – der letzte, leuchtende Pfeil lässt ihn platzen. */
   private void actThorn(GuiGraphicsExtractor g, long t, float u, float post) {
      float H = this.floorH();
      float tx = 0.0F;
      float ty = 0.25F + H * 0.55F;
      float tz = 29.0F;
      float sx = 0.5F;
      float sy = 1.1F;
      float sz = this.camZ + 2.0F;
      float[] launch = new float[]{0.0F, 0.3F, 0.62F};

      for (int s = 0; s < 3; s++) {
         boolean fin = s == 2;
         float d = fin ? 0.38F : 0.28F;
         float p = (u - launch[s]) / d;
         if (p >= 0.0F && p < 1.0F) {
            float[] q0 = new float[3];
            float[] q1 = new float[3];

            for (int j = 0; j < 2; j++) {
               float pp = Math.max(0.0F, p - j * 0.05F);
               float[] q = j == 0 ? q0 : q1;
               q[0] = sx + (tx - sx) * pp + (s - 1) * 0.6F * (float)Math.sin(pp * Math.PI);
               q[1] = sy + (ty - sy) * pp + (float)Math.sin(pp * Math.PI) * 0.8F;
               q[2] = sz + (tz - sz) * pp;
            }

            if (this.proj(q1[0], q1[1], q1[2])) {
               float bx = this.PX;
               float by = this.PY;
               if (this.proj(q0[0], q0[1], q0[2])) {
                  float wd = Math.max(1.5F, this.PS * 0.06F) * (fin ? 2.0F : 1.0F);
                  if (fin) {
                     glow(g, this.PX, this.PY, this.PS * 1.2F, -11141291, 200);
                     line(g, bx, by, this.PX, this.PY, wd * 3.0F, a(-11141291, 0.4F));
                  }

                  line(g, bx, by, this.PX, this.PY, wd, fin ? -5570646 : -7569920);
                  disc(g, this.PX, this.PY, wd * 1.2F, fin ? -1 : -5592406);
                  line(g, bx, by - wd, bx + (bx - this.PX) * 0.15F, by - wd * 2.5F, 1.0F, -1);
                  line(g, bx, by + wd, bx + (bx - this.PX) * 0.15F, by + wd * 2.5F, 1.0F, -1);
               }
            }
         } else if (!fin && p >= 1.0F && p < 1.6F && this.proj(tx, ty, tz)) {
            float q = (p - 1.0F) / 0.6F;
            glow(g, this.PX, this.PY, this.PS * (1.0F + 2.0F * q), -11141291, (int)(200.0F * (1.0F - q)));

            for (int i = 0; i < 6; i++) {
               double an = rnd(i + s * 17 + 31400) * Math.PI * 2.0;
               float len = this.PS * 2.5F * easeOut(q);
               star(g, this.PX + (float)Math.cos(an) * len, this.PY + (float)Math.sin(an) * len, 2.0F, a(-5570646, 1.0F - q));
            }
         }
      }

      if (post >= 0.0F && post < 1.3F && this.proj(tx, ty, tz)) {
         float q = post / 1.3F;
         float cx = this.PX;
         float cy = this.PY;
         float ps = this.PS;

         for (int i = 0; i < 40; i++) {
            double an = rnd(i + 31500) * Math.PI * 2.0;
            float v = ps * (2.0F + 6.0F * rnd(i + 31501));
            int s2 = Math.max(2, (int)(ps * 0.15F));
            g.fill(
               (int)(cx + Math.cos(an) * v * easeOut(q)),
               (int)(cy + Math.sin(an) * v * easeOut(q)),
               (int)(cx + Math.cos(an) * v * easeOut(q)) + s2,
               (int)(cy + Math.sin(an) * v * easeOut(q)) + s2,
               a(i % 2 == 0 ? -11141291 : -5570646, 1.0F - q)
            );
         }

         for (int i = 0; i < 8; i++) {
            double an = i * Math.PI / 4.0 + 0.3;
            float d = ps * 7.0F * easeOut(q);
            float bx = cx + (float)Math.cos(an) * d;
            float by = cy + (float)Math.sin(an) * d * 0.6F - ps * 2.0F * q;
            float s3 = ps * 0.4F;
            float flap = (float)Math.sin(t / 40.0 + i) * s3 * 0.6F;
            poly(g, a(-15132391, 1.0F - q), bx, by, bx - s3 * 1.4F, by - flap, bx - s3 * 0.5F, by + s3 * 0.3F);
            poly(g, a(-15132391, 1.0F - q), bx, by, bx + s3 * 1.4F, by - flap, bx + s3 * 0.5F, by + s3 * 0.3F);
         }

         if (post < 0.8F) {
            this.text(g, "POP!", cx, cy - ps * (3.0F + post * 2.0F), Math.max(1.5F, ps / 5.0F), a(-11141291, 1.0F - post / 0.8F));
         }
      }
   }

   /** F5: Das Item huscht zwischen den Klonen herum, Krits entlarven die Fälschungen, der echte Livid lässt es fallen. */
   private void actLivid(GuiGraphicsExtractor g, long t, float u, float post) {
      int real = this.lividReal(t);
      if (u < LIVID_HIT[2]) {
         float seg = u * 9.0F;
         int a0 = ((int)seg * 3 + real) % 8;
         int a1 = (a0 + 3) % 8;
         float f = easeInOut(seg - (int)seg);
         float[] p0 = this.lividPos(a0, t);
         float[] p1 = this.lividPos(a1, t);
         if (this.proj(p0[0] + (p1[0] - p0[0]) * f, 2.4F + (float)Math.sin(f * Math.PI) * 1.2F, p0[2] + (p1[2] - p0[2]) * f)) {
            glow(g, this.PX, this.PY, this.PS * 1.1F, Theme.hue(t / 400.0), 200);
            disc(g, this.PX, this.PY, this.PS * 0.3F, -1);
            this.text(g, "?", this.PX, this.PY - this.PS * 0.25F, Math.max(0.8F, this.PS / 12.0F), -16777216);
         }
      } else if (post < 0.0F) {
         float[] p = this.lividPos(real, t);
         if (this.proj(p[0], 1.6F, p[2])) {
            glow(g, this.PX, this.PY, this.PS * (1.0F + 0.3F * (float)Math.sin(t / 60.0)), -5635926, 170);
         }
      }

      for (int hi = 0; hi < 4; hi++) {
         float dt = (u - LIVID_HIT[hi]) * ACT_MS / 1000.0F;
         if (!(dt < 0.0F) && !(dt >= 0.8F)) {
            for (int i = 0; i < 8; i++) {
               if (lividGone(i, real) == LIVID_HIT[hi]) {
                  float[] p = this.lividPos(i, t);
                  if (this.proj(p[0], 1.3F, p[2])) {
                     float cx = this.PX;
                     float cy = this.PY;
                     float ps = this.PS;
                     float q = dt / 0.8F;
                     if (dt < 0.15F) {
                        line(g, cx - ps * 1.6F, cy - ps * 1.8F, cx + ps * 1.6F, cy + ps * 0.6F, 3.0F, a(-1, 1.0F - dt / 0.15F));
                     }

                     glow(g, cx, cy, ps * (1.0F + 2.0F * q), hi == 3 ? -5635926 : -5592406, (int)(160.0F * (1.0F - q)));

                     for (int s = 0; s < 12; s++) {
                        double an = rnd(s + i * 13 + 31600) * Math.PI * 2.0;
                        float len = ps * (1.0F + 3.0F * rnd(s + i * 13 + 31601)) * easeOut(q);
                        star(g, cx + (float)Math.cos(an) * len, cy + (float)Math.sin(an) * len - ps * q, 1.5F, a(-1, 1.0F - q));
                     }

                     int dmg = 100000 + (int)(rnd(hi * 31 + i) * (hi == 3 ? 9000000 : 900000));
                     String txt = "✧" + String.format(Locale.ROOT, "%,d", dmg) + "✧";
                     int c = CRIT_C[(int)(dt * 10.0F) % 4];
                     this.text(g, txt, cx, cy - ps * (3.5F + 2.0F * q), Math.max(0.9F, ps / 9.0F) * (hi == 3 ? 1.5F : 1.0F), a(c, 1.0F - q * q));
                  }
               }
            }
         }
      }
   }

   /** F6: Ein Loch reißt im Boden auf, der Giant greift hinein und zieht den Drop heraus. */
   private void actSadan(GuiGraphicsExtractor g, long t, float u, float post) {
      float open = easeOut(clamp(u / 0.3F));
      float k = post < 0.0F ? 1.0F : 1.0F - clamp((post - 0.8F) / 0.6F);
      if (!(k <= 0.0F) && this.proj(0.0F, 0.02F, 25.6F)) {
         float cx = this.PX;
         float cy = this.PY;
         float R = this.PS * 1.6F * open;
         float heat = 0.6F + 0.4F * (float)Math.sin(t / 90.0);
         glow2(g, cx, cy, R * 1.6F, R * 0.45F, -22016, (int)(110.0F * k * heat));

         for (int i = 0; i < 9; i++) {
            double an = i * Math.PI * 2.0 / 9.0 + rnd(i + 31700);
            float l = R * (1.2F + 0.8F * rnd(i + 31701));
            line(g, cx + (float)Math.cos(an) * R * 0.9F, cy + (float)Math.sin(an) * R * 0.25F, cx + (float)Math.cos(an) * l, cy + (float)Math.sin(an) * l * 0.28F, 1.5F, a(-26624, 0.8F * k));
         }

         ellipse(g, cx, cy, R, R * 0.28F, a(-16447739, k));
         ellipse(g, cx, cy + R * 0.04F, R * 0.7F, R * 0.17F, a(-10930688, 0.55F * k * heat));
         ring(g, cx, cy, R, R * 0.28F, 2.0F, a(-22016, 0.9F * k));

         for (int i = 0; i < 14; i++) {
            float ph = ((float)(t - this.tAct) / 900.0F + rnd(i + 31800)) % 1.0F;
            float x = cx + (rnd(i + 31801) - 0.5F) * R * 1.4F;
            float y = cy - ph * this.PS * 2.5F;
            int s = Math.max(2, (int)(this.PS * 0.1F));
            g.fill((int)x, (int)y, (int)x + s, (int)y + s, a(i % 3 == 0 ? -22016 : -7376843, (1.0F - ph) * open * k));
         }

         if (post >= 0.0F && post < 1.2F) {
            float q = post / 1.2F;
            g.fillGradient((int)(cx - R * 0.5F), 0, (int)(cx + R * 0.5F), (int)cy, a(-22016, 0), a(-10496, 0.65F * (1.0F - q)));

            for (int i = 0; i < 18; i++) {
               float v = this.PS * (4.0F + 4.0F * rnd(i + 31900));
               float x = cx + (rnd(i + 31901) - 0.5F) * R * 1.2F * (1.0F + q);
               float y = cy - v * post + this.PS * 6.0F * post * post;
               int s = Math.max(2, (int)(this.PS * (0.15F + 0.15F * rnd(i + 31902))));
               g.fill((int)x, (int)y, (int)x + s, (int)y + s, a(i % 2 == 0 ? -7376843 : -9682394, 1.0F - q));
            }
         }
      }
   }

   /** F7: Wither-Skulls sammeln Energie, ein Blitz schlägt ein und hinterlässt den Drop. */
   private void actWither(GuiGraphicsExtractor g, int w, long t, float u, float post) {
      float H = this.floorH();
      if (post < 0.0F) {
         for (int i = 0; i < 6; i++) {
            float st = i * 0.11F;
            float p = (u - st) / 0.35F;
            if (p >= 0.0F && p < 1.0F) {
               float hx = (i % 3 - 1) * 1.6F;
               float x = hx * (1.0F - p);
               float y = H * 0.9F + (0.6F - H * 0.9F) * easeIn(p);
               float z = 29.0F - 3.5F * p;
               if (this.proj(x, y, z)) {
                  float s = this.PS * 0.5F;
                  glow(g, this.PX, this.PY, s * 1.5F, -12566464, 120);
                  g.fill((int)(this.PX - s / 2.0F), (int)(this.PY - s / 2.0F), (int)(this.PX + s / 2.0F), (int)(this.PY + s / 2.0F), -14540254);
                  g.fill((int)(this.PX - s * 0.32F), (int)(this.PY - s * 0.12F), (int)(this.PX - s * 0.08F), (int)(this.PY + s * 0.08F), -11141121);
                  g.fill((int)(this.PX + s * 0.08F), (int)(this.PY - s * 0.12F), (int)(this.PX + s * 0.32F), (int)(this.PY + s * 0.08F), -11141121);
               }
            }
         }

         if (this.proj(0.0F, 0.6F, 25.5F)) {
            float e = easeIn(clamp((u - 0.35F) / 0.65F));
            glow(g, this.PX, this.PY, this.PS * (0.3F + 2.2F * e), -7667457, (int)(80.0F + 170.0F * e));
            disc(g, this.PX, this.PY, this.PS * 0.35F * e, a(-1, e));
         }
      } else if (post < 1.0F && this.proj(0.0F, 0.02F, 25.5F)) {
         float q = post;
         float cx = this.PX;
         float cy = this.PY;
         if (post < 0.4F) {
            for (int b = 0; b < 3; b++) {
               bolt(g, cx + (rnd(b + (int)(t / 70L) * 3) - 0.5F) * w * 0.3F, 0.0F, cx, cy, t + b * 37L, a(b == 0 ? -1 : -4161281, 1.0F - post / 0.4F));
            }

            g.fill(0, 0, w, (int)cy, a(-7667457, 0.25F * (1.0F - post / 0.4F)));
         }

         float r = this.PS * (1.0F + 8.0F * easeOut(q));
         ring(g, cx, cy, r, r * 0.27F, 3.0F, a(-4161281, 1.0F - q));
         ring(g, cx, cy, r * 0.7F, r * 0.19F, 2.0F, a(-1, 0.8F * (1.0F - q)));

         for (int i = 0; i < 8; i++) {
            double an = i * Math.PI / 4.0 + rnd(i + 32000);
            float l = this.PS * (2.0F + 2.0F * rnd(i + 32001));
            line(g, cx, cy, cx + (float)Math.cos(an) * l, cy + (float)Math.sin(an) * l * 0.28F, 2.0F, a(-7667457, 1.0F - q));
         }
      }
   }

   private void actSounds(long t) {
      if (this.crossed(t, this.tAct)) {
         switch (this.floor) {
            case 1 -> snd("entity.puffer_fish.blow_up", 0.8F, 0.8F);
            case 2 -> snd("entity.evoker.prepare_summon", 0.8F, 1.0F);
            case 3 -> snd("entity.guardian.attack", 0.8F, 1.0F);
            case 5 -> snd("entity.illusioner.prepare_mirror", 1.0F, 0.9F);
            case 6 -> {
               snd("block.deepslate.break", 0.5F, 1.0F);
               snd("entity.ravager.roar", 0.6F, 0.8F);
            }
            case 7 -> snd("entity.wither.ambient", 0.6F, 1.0F);
         }
      }

      if (this.floor == 4) {
         for (float l : new float[]{0.0F, 0.3F, 0.62F}) {
            if (this.crossed(t, this.actAt(l))) {
               snd("entity.arrow.shoot", l > 0.5F ? 0.7F : 1.0F, 1.0F);
            }
         }

         for (float l : new float[]{0.28F, 0.58F}) {
            if (this.crossed(t, this.actAt(l))) {
               snd("entity.arrow.hit", 1.0F, 1.0F);
               snd("entity.bat.hurt", 0.8F, 0.6F);
            }
         }
      }

      if (this.floor == 5) {
         for (int i = 0; i < 3; i++) {
            if (this.crossed(t, this.actAt(LIVID_HIT[i]))) {
               snd("entity.player.attack.crit", 1.0F, 1.0F);
               snd("entity.illusioner.mirror_move", 1.2F, 0.7F);
            }
         }
      }

      if (this.floor == 3 && this.crossed(t, this.actAt(0.5F))) {
         snd("entity.guardian.attack", 1.2F, 1.0F);
      }

      if (this.floor == 7) {
         for (int i = 0; i < 6; i++) {
            if (this.crossed(t, this.actAt(i * 0.11F))) {
               snd("entity.wither.shoot", 0.9F + i * 0.05F, 0.6F);
            }
         }
      }

      if (this.crossed(t, this.tOpen)) {
         switch (this.floor) {
            case 1 -> {
               snd("entity.firework_rocket.large_blast", 1.0F, 1.0F);
               snd("entity.firework_rocket.twinkle", 1.2F, 0.8F);
            }
            case 2 -> {
               snd("entity.evoker.cast_spell", 0.8F, 1.0F);
               snd("entity.wither_skeleton.death", 0.8F, 0.7F);
            }
            case 3 -> {
               snd("entity.elder_guardian.curse", 1.0F, 0.8F);
               snd("entity.generic.explode", 1.2F, 0.6F);
            }
            case 4 -> {
               snd("entity.arrow.hit", 0.8F, 1.0F);
               snd("entity.firework_rocket.large_blast", 0.8F, 1.0F);
               snd("entity.ghast.death", 1.2F, 0.6F);
            }
            case 5 -> {
               snd("entity.player.attack.crit", 0.8F, 1.0F);
               snd("entity.player.attack.strong", 0.8F, 1.0F);
               snd("entity.illusioner.death", 1.0F, 0.8F);
            }
            case 6 -> {
               snd("entity.generic.explode", 0.7F, 0.9F);
               snd("block.stone.break", 0.5F, 1.0F);
            }
            default -> {
               snd("entity.lightning_bolt.thunder", 1.0F, 1.0F);
               snd("entity.lightning_bolt.impact", 0.8F, 1.0F);
            }
         }
      }
   }

   private record Look(String place, int skyTop, int skyBot, int far, int near, int fog, int glow, int stone, int part, int altar) {
   }
}
