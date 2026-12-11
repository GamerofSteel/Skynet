package net.skynet;

import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.skynet.diana.DianaScreen;
import net.skynet.diana.HudMoveScreen;
import net.skynet.diana.MythMob;
import net.skynet.dungeons.DungeonsScreen;
import net.skynet.dungeons.HudEditScreen;
import net.skynet.gui.SkyNetScreen;
import net.skynet.hollows.Gamble;
import net.skynet.hollows.HollowsScreen;
import net.skynet.music.MusicScreen;
import net.skynet.slayer.Drops;
import net.skynet.slayer.ItemTex;
import net.skynet.slayer.RevealScreen;
import net.skynet.slayer.SlayerScreen;
import net.skynet.slayer.SlayerType;
import net.skynet.slayer.SlayerType.DropInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SelfTest {
   private static final Logger LOG = LoggerFactory.getLogger("SkyNet-Selftest");
   private static final List<SelfTest.Step> STEPS = new ArrayList<>();
   private static int index = -1;
   private static int wait = 0;
   private static int startDelay = 60;
   private static int fails = 0;
   private static String shotName = null;
   private static int shotAt = -1;
   private static int renameAt = -1;
   private static long shotTime = 0L;

   private SelfTest() {
   }

   public static void register() {
      if (Boolean.getBoolean("skynet.selftest")) {
         LOG.info("Selftest active");
         ClientTickEvents.END_CLIENT_TICK.register(SelfTest::tick);
      }
   }

   private static void audit(boolean report) {
      List<String> bad = new ArrayList<>();
      int n = 0;
      if (Modules.on("slayer")) {
         for (SlayerType t : SlayerType.values()) {
            for (DropInfo d : t.allDrops()) {
               n++;
               String s = ItemTex.source(null, d.name());
               if (s == null || s.equals("steve")) {
                  bad.add("slayer/" + t.name() + ": " + d.name() + " -> " + s + " " + d.coflIds());
               }
            }
         }
      }

      if (Modules.on("diana")) {
         for (MythMob t : MythMob.values()) {
            for (MythMob.DropInfo d : t.allDrops()) {
               n++;
               String s = net.skynet.diana.ItemTex.source(null, d.name());
               if (s == null || s.equals("steve")) {
                  bad.add("diana/" + t.name() + ": " + d.name() + " -> " + s + " " + d.coflIds());
               }
            }
         }
      }

      if (report) {
         for (String b : bad) {
            LOG.warn("[SkyNet-Audit] {}", b);
         }

         LOG.info("[SkyNet-Audit] drops={} missing={}", n, bad.size());
      }
   }

   private static void build() {
      STEPS.add(new SelfTest.Step("audit_load", () -> audit(false), 20));
      int[][] sizes = new int[][]{{1920, 1080, 3}, {1366, 768, 3}};

      for (int[] s : sizes) {
         String p = s[0] + "x" + s[1] + "_";
         STEPS.add(new SelfTest.Step(p + "resize", () -> resize(s[0], s[1], s[2]), 30));

         for (int i = 0; i < SkyNetScreen.TAB_KEYS.size(); i++) {
            int t = i;
            STEPS.add(screen(p + "main_" + SkyNetScreen.TAB_KEYS.get(i), () -> new SkyNetScreen(t), 50));
         }

         if (Modules.on("dungeons")) {
            STEPS.add(screen(p + "dungeons", DungeonsScreen::new, 30));
            STEPS.add(screen(p + "dungeons_hud", () -> new HudEditScreen(null), 30));
         }

         if (Modules.on("hollows")) {
            STEPS.add(screen(p + "hollows", HollowsScreen::new, 30));
         }

         if (Modules.on("slayer")) {
            for (int i = 0; i < 2; i++) {
               int t = i;
               STEPS.add(screen(p + "slayer_tab" + i, () -> {
                  SlayerScreen sc = new SlayerScreen();
                  setField(sc, "tab", t);
                  return sc;
               }, 30));
            }

            STEPS.add(screen(p + "slayer_tab0_scrolled", () -> {
               SlayerScreen sc = new SlayerScreen();
               setDouble(sc, "setScroll", 9999.0);
               return sc;
            }, 30));
            STEPS.add(screen(p + "slayer_hud", () -> new net.skynet.slayer.HudEditScreen(null), 30));
         }

         if (Modules.on("diana")) {
            for (int i = 0; i < 7; i++) {
               int t = i;
               STEPS.add(screen(p + "diana_tab" + i, () -> {
                  setStatic(DianaScreen.class, "tab", t);
                  return new DianaScreen();
               }, 30));
            }

            STEPS.add(screen(p + "diana_hud", () -> new HudMoveScreen(null), 30));
         }

         if (Modules.on("music")) {
            STEPS.add(screen(p + "music", MusicScreen::new, 40));
         }
      }

      STEPS.add(
         new SelfTest.Step(
            "world_create", () -> CreateWorldScreen.testWorld(Minecraft.getInstance(), () -> Minecraft.getInstance().gui.setScreen(new TitleScreen())), 60
         )
      );
      STEPS.add(new SelfTest.Step("world_confirm", () -> {
         Screen sc = Minecraft.getInstance().gui.screen();
         if (sc == null) {
            throw new IllegalStateException("no create screen");
         }

         try {
            Method m = sc.getClass().getDeclaredMethod("onCreate");
            m.setAccessible(true);
            m.invoke(sc);
         } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
         }
      }, 80));
      STEPS.add(new SelfTest.Step("world_yes", () -> {
         if (Minecraft.getInstance().gui.screen() instanceof ConfirmScreen cs) {
            try {
               Field f = ConfirmScreen.class.getDeclaredField("callback");
               f.setAccessible(true);
               ((BooleanConsumer)f.get(cs)).accept(true);
            } catch (ReflectiveOperationException e) {
               throw new RuntimeException(e);
            }
         }
      }, 600));
      STEPS.add(new SelfTest.Step("world_check", () -> {
         if (Minecraft.getInstance().player == null) {
            throw new IllegalStateException("world did not load");
         }
      }, 5));
      STEPS.add(new SelfTest.Step("world_hud", () -> Minecraft.getInstance().gui.setScreen(null), 80));
      STEPS.add(
         new SelfTest.Step(
            "world_mobs",
            () -> {
               Minecraft mc = Minecraft.getInstance();
               if (mc.player == null) {
                  throw new IllegalStateException("not in a world");
               }

               for (String c : new String[]{
                  "time set day",
                  "gamemode creative",
                  "summon zombie ~4 ~ ~ {CustomName:'Revenant Horror',NoAI:1b}",
                  "summon spider ~-4 ~ ~ {CustomName:'Tarantula Broodfather',NoAI:1b}",
                  "summon wolf ~ ~ ~4 {CustomName:'Sven Packmaster',NoAI:1b}",
                  "summon enderman ~ ~ ~-4 {CustomName:'Voidgloom Seraph',NoAI:1b}",
                  "summon zombie ~6 ~ ~6 {CustomName:'Minos Inquisitor',NoAI:1b}",
                  "summon armor_stand ~-6 ~ ~6 {CustomName:'Minos Champion',CustomNameVisible:1b}",
                  "summon item ~2 ~1 ~2 {Item:{id:'minecraft:diamond',count:1}}"
               }) {
                  mc.player.connection.sendCommand(c);
               }
            },
            120
         )
      );
      STEPS.add(screen("world_main", () -> new SkyNetScreen(0), 40));
      if (Modules.on("dungeons")) {
         STEPS.add(screen("world_dungeons", DungeonsScreen::new, 30));
      }

      if (Modules.on("slayer")) {
         STEPS.add(screen("world_slayer", SlayerScreen::new, 30));
      }

      if (Modules.on("diana")) {
         STEPS.add(screen("world_diana", DianaScreen::new, 30));
      }

      STEPS.add(new SelfTest.Step("world_hud2", () -> Minecraft.getInstance().gui.setScreen(null), 60));
      if (Modules.on("hollows")) {
         STEPS.add(new SelfTest.Step("spin_hollows", Gamble::simulate, 220));
      }

      if (Modules.on("slayer")) {
         for (SlayerType t : SlayerType.values()) {
            STEPS.add(new SelfTest.Step("spin_slayer_" + t.name(), () -> Drops.simulate(t), 220));
         }
      }

      if (Modules.on("diana")) {
         STEPS.add(new SelfTest.Step("spin_diana", () -> net.skynet.diana.Drops.simulate(null), 220));
      }

      if (Modules.on("slayer")) {
         for (SlayerType t : SlayerType.values()) {
            for (int ph : new int[]{0, 1, 3, 4, 5}) {
               int p2 = ph;
               STEPS.add(screen("reveal_" + t.name() + "_" + ph, () -> RevealScreen.test(t, 4, p2), 22));
            }
         }
      }

      if (Modules.on("slayer")) {
         for (int ph : new int[]{0, 1, 2, 3, 4, 5}) {
            int p2 = ph;
            STEPS.add(screen("reveal_golden_" + ph, () -> RevealScreen.test(SlayerType.REVENANT, 5, p2), 22));
         }
      }

      STEPS.add(new SelfTest.Step("audit_report", () -> audit(true), 5));
      STEPS.add(new SelfTest.Step("world_leave", () -> Minecraft.getInstance().disconnectWithProgressScreen(), 200));
      STEPS.add(new SelfTest.Step("back_to_title", () -> Minecraft.getInstance().gui.setScreen(new TitleScreen()), 40));
   }

   private static SelfTest.Step screen(String name, Supplier<Screen> s, int ticks) {
      return new SelfTest.Step(name, () -> Minecraft.getInstance().gui.setScreen(s.get()), ticks);
   }

   private static void tick(Minecraft mc) {
      if (index == -1) {
         if (--startDelay <= 0) {
            if (!(mc.gui.screen() instanceof TitleScreen)) {
               LOG.info("[SkyNet-Selftest] skipping start screen {}", mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getName());
               mc.gui.setScreen(new TitleScreen());
               startDelay = 40;
            } else {
               build();
               index = 0;
               begin(mc);
            }
         }
      } else if (index < STEPS.size()) {
         wait++;
         if (wait == shotAt && shotName != null) {
            shotTime = System.currentTimeMillis();

            try {
               Screenshot.grab(mc, false);
            } catch (Throwable t) {
               LOG.warn("screenshot failed", t);
            }
         }

         if (wait == renameAt && shotName != null) {
            rename(mc, shotName);
         }

         if (wait >= STEPS.get(index).ticks()) {
            LOG.info(
               "[SkyNet-Selftest] OK   {} (screen: {})", STEPS.get(index).name(), mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getSimpleName()
            );
            index++;
            if (index >= STEPS.size()) {
               LOG.info("[SkyNet-Selftest] DONE steps={} fails={}", STEPS.size(), fails);
               mc.stop();
               return;
            }

            begin(mc);
         }
      }
   }

   private static void begin(Minecraft mc) {
      SelfTest.Step s = STEPS.get(index);
      wait = 0;
      shotName = !s.name().endsWith("resize") && !s.name().equals("back_to_title") ? s.name() : null;
      shotAt = Math.max(5, s.ticks() * 2 / 3);
      if (s.name().startsWith("spin_")) {
         shotAt = 70;
      }

      renameAt = shotAt + 10;
      LOG.info("[SkyNet-Selftest] STEP {}/{} {}", index + 1, STEPS.size(), s.name());

      try {
         s.run().run();
      } catch (Throwable t) {
         fails++;
         LOG.error("[SkyNet-Selftest] FAIL {}", s.name(), t);
      }
   }

   private static void resize(int w, int h, int scale) {
      Minecraft mc = Minecraft.getInstance();
      mc.gui.setScreen(new TitleScreen());
      mc.options.guiScale().set(scale);
      mc.getWindow().setWindowed(w, h);
      mc.resizeGui();
   }

   private static void rename(Minecraft mc, String name) {
      File dir = new File(mc.gameDirectory, "screenshots");
      File[] files = dir.listFiles((d, n) -> n.endsWith(".png") && !n.startsWith("selftest_"));
      if (files != null && files.length != 0) {
         File newest = files[0];

         for (File f : files) {
            if (f.lastModified() > newest.lastModified()) {
               newest = f;
            }
         }

         if (newest.lastModified() + 2000L < shotTime) {
            LOG.warn("[SkyNet-Selftest] screenshot not written yet for {}", name);
         } else {
            File target = new File(dir, String.format("selftest_%03d_%s.png", index + 1, name));
            if (target.exists() && !target.delete()) {
               LOG.warn("[SkyNet-Selftest] old screenshot locked: {}", target.getName());
            }

            if (!newest.renameTo(target)) {
               LOG.warn("[SkyNet-Selftest] rename failed for {}", name);
            }
         }
      } else {
         LOG.warn("[SkyNet-Selftest] no screenshot for {}", name);
      }
   }

   private static void setStatic(Class<?> c, String field, int v) {
      try {
         Field f = c.getDeclaredField(field);
         f.setAccessible(true);
         f.setInt(null, v);
      } catch (Exception e) {
         throw new RuntimeException(e);
      }
   }

   private static void setDouble(Object o, String field, double v) {
      try {
         Field f = o.getClass().getDeclaredField(field);
         f.setAccessible(true);
         f.setDouble(o, v);
      } catch (Exception e) {
         throw new RuntimeException(e);
      }
   }

   private static void setField(Object o, String field, int v) {
      try {
         Field f = o.getClass().getDeclaredField(field);
         f.setAccessible(true);
         f.setInt(o, v);
      } catch (Exception e) {
         throw new RuntimeException(e);
      }
   }

   private record Step(String name, Runnable run, int ticks) {
   }
}
