package net.skynet.qol;

import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;
import net.skynet.common.Chat;
import net.skynet.common.Fx;
import net.skynet.common.Marks;
import net.skynet.common.World;

/** Wegpunkte: Koordinaten aus dem Chat (zwei Minuten) und eigene je Insel (/skynet waypoint add Name). */
public final class Pins {
   private static final Pattern COORDS = Pattern.compile("(?i)\\bx: ?(-?\\d{1,4}),? +y: ?(-?\\d{1,3}),? +z: ?(-?\\d{1,4})\\b(.*)");
   private static final Pattern SENDER = Pattern.compile("([A-Za-z0-9_]{2,16})(?: \\[[^\\]]{1,10}\\])?: ");
   private static final Pattern MOBS = Pattern.compile("(?i)inquisitor|sphinx|manticore|king minos|minotaur|champion");
   private static final long STAY = 120_000L;
   private static final int MAX = 12;

   /** eigener Wegpunkt, wird gespeichert */
   public static final class Own {
      public String island = "";
      public String name = "";
      public int x;
      public int y;
      public int z;
   }

   record Seen(String name, String from, BlockPos at) {
   }

   private record Pin(Seen s, String island, long until) {
   }

   private static final List<Pin> PINS = new ArrayList<>();
   private static String island = "";
   private static int ticks;

   private Pins() {
   }

   static void register() {
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(ClientCommands.literal("skynet").then(ClientCommands.literal("waypoint")
         .then(ClientCommands.literal("add").then(ClientCommands.argument("name", StringArgumentType.greedyString()).executes(c -> {
            add(StringArgumentType.getString(c, "name").trim());
            return 1;
         })))
         .then(ClientCommands.literal("remove").executes(c -> {
            remove();
            return 1;
         }))
         .then(ClientCommands.literal("clear").executes(c -> {
            PINS.clear();
            Fx.msg("§6[SkyNet]", "§7Waypoints from chat removed");
            return 1;
         }))
         .then(ClientCommands.literal("list").executes(c -> {
            List<Own> l = QolConfig.D.ownWaypoints;
            Fx.msg("§6[SkyNet]", l.isEmpty() ? "§7No waypoints yet. Add one with §e/skynet waypoint add <name>" : "§7Your waypoints:");
            l.forEach(o -> Fx.msg("§8-", "§f" + o.name + " §7" + o.x + " " + o.y + " " + o.z + " §8" + o.island));
            return 1;
         })))));
   }

   private static void add(String name) {
      Minecraft mc = Minecraft.getInstance();
      String i = World.island();
      if (mc.player == null || name.isEmpty()) {
         return;
      }
      if (i.isEmpty()) {
         Fx.msg("§6[SkyNet]", "§cThis island was not recognized (tab list, line \"Area\")");
         return;
      }
      Own o = new Own();
      o.island = i;
      o.name = name.length() > 32 ? name.substring(0, 32) : name;
      o.x = mc.player.getBlockX();
      o.y = mc.player.getBlockY();
      o.z = mc.player.getBlockZ();
      QolConfig.D.ownWaypoints.add(o);
      QolConfig.save();
      Fx.msg("§6[SkyNet]", "§7Waypoint §e" + o.name + " §7saved for " + i);
   }

   private static void remove() {
      Minecraft mc = Minecraft.getInstance();
      Own best = null;
      double d = Double.MAX_VALUE;
      for (Own o : QolConfig.D.ownWaypoints) {
         if (mc.player != null && o.island.equals(World.island())) {
            double e = mc.player.distanceToSqr(o.x + 0.5, o.y, o.z + 0.5);
            if (e < d) {
               d = e;
               best = o;
            }
         }
      }
      if (best == null) {
         Fx.msg("§6[SkyNet]", "§7No waypoint of yours on this island");
         return;
      }
      QolConfig.D.ownWaypoints.remove(best);
      QolConfig.save();
      Fx.msg("§6[SkyNet]", "§7Removed the nearest waypoint: §e" + best.name);
   }

   /** Koordinaten aus einer Spielernachricht oder null */
   static Seen read(String l, String me) {
      if (!Chat.isPlayer(l)) {
         return null;
      }
      Matcher s = SENDER.matcher(l);
      Matcher m = COORDS.matcher(l);
      if (!s.find() || !m.find() || s.group(1).equals(me) || l.startsWith("To ")) {
         return null;
      }
      int x = Integer.parseInt(m.group(1)), y = Integer.parseInt(m.group(2)), z = Integer.parseInt(m.group(3));
      if (y < -64 || y > 320) {
         return null;
      }
      String rest = m.group(4).replaceAll("^[\\s|:,\\-]+", "").replaceAll("\\s+", " ").trim();
      return new Seen(rest.isEmpty() ? s.group(1) : rest.length() > 32 ? rest.substring(0, 32) : rest, s.group(1), new BlockPos(x, y, z));
   }

   static void onChat(String l) {
      Minecraft mc = Minecraft.getInstance();
      // in den Crystal Hollows liest das eigene Modul mit
      if (!QolConfig.D.chatWaypoints || mc.player == null || !Gui.inSkyBlock() || World.island().equals("Crystal Hollows")) {
         return;
      }
      Seen s = read(l, mc.player.getGameProfile().name());
      if (s != null && !(World.island().equals("Hub") && MOBS.matcher(s.name).find())) { // Diana hat eigene Markierungen
         PINS.removeIf(p -> p.s.at.closerThan(s.at, 4) || p.s.from.equals(s.from));
         island = World.island(); // ohne Punkte läuft tick() nicht, die Insel wäre noch die alte
         PINS.add(new Pin(s, island, System.currentTimeMillis() + STAY));
         if (PINS.size() > MAX) {
            PINS.remove(0);
         }
      }
   }

   static void tick(Minecraft mc) {
      if (mc.level == null || mc.player == null || PINS.isEmpty() && QolConfig.D.ownWaypoints.isEmpty()) {
         return;
      }
      if (ticks++ % 20 == 0) {
         island = Gui.inSkyBlock() ? World.island() : "";
      }
      if (island.isEmpty()) {
         return;
      }
      long t = System.currentTimeMillis();
      for (Iterator<Pin> it = PINS.iterator(); it.hasNext(); ) {
         Pin p = it.next();
         if (t > p.until || !p.island.equals(island) || p.s.at.closerToCenterThan(mc.player.position(), 5)) {
            it.remove();
         }
      }
      try (Gizmos.TemporaryCollection c = mc.collectPerTickGizmos()) {
         for (Pin p : PINS) {
            draw(mc, p.s.at, p.s.name.equals(p.s.from) ? p.s.name : p.s.name + " (" + p.s.from + ")", 0x50E0FF);
         }
         for (Own o : QolConfig.D.ownWaypoints) {
            if (o.island.equals(island)) {
               draw(mc, new BlockPos(o.x, o.y, o.z), o.name, 0xB57CFF);
            }
         }
      } catch (Throwable ignored) {
      }
   }

   private static void draw(Minecraft mc, BlockPos p, String name, int color) {
      if (p.closerToCenterThan(mc.player.position(), 64)) {
         Marks.block(p, color, true);
      }
      Marks.label(mc, Vec3.atCenterOf(p).add(0, 1.4, 0), name, color);
   }

   public static String debug() {
      return "pins " + PINS.size() + ", own " + QolConfig.D.ownWaypoints.size() + ", island " + island;
   }
}
