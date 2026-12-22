package net.skynet.qol;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.skynet.common.Marks;
import net.skynet.common.World;
import net.skynet.compat.Pkt;

/** Karneval, Effigies im Rift, Pilze auf der Farminsel, Bodenfunde beim Jagen, Rechenaufgaben beim Great Spook. */
public final class Events {
   private static final AABB FISH = new AABB(-69, 65, 25, -87, 84, 52);
   private static final AABB ZOMBIES = new AABB(-121, 65, 30, -90, 90, 66);
   private static final String YELLOW = "360f4f99c78adddeab276ebdf6ab9a0fcffabd49f0b543e1981ac7bd3d55b18a";
   private static final int[][] LAMPS = {{-96, 76, 61}, {-99, 77, 62}, {-102, 75, 62}, {-106, 77, 61}, {-109, 75, 60}, {-112, 76, 58}, {-115, 77, 55}, {-117, 76, 52},
      {-118, 76, 49}, {-119, 75, 45}, {-119, 77, 42}, {-118, 76, 39}};
   private static final int[][] EFFIGY = {{150, 79, 95}, {193, 93, 119}, {235, 110, 147}, {293, 96, 134}, {262, 99, 94}, {240, 129, 118}};
   private static final Pattern MATH = Pattern.compile("^QUICK MATHS! Solve: ([\\d(][\\d()x*+/\\- .]*)$");
   private static final long STAY = 60_000L;

   private static final Map<BlockPos, Long> SPOTS = new HashMap<>();
   private static List<Integer> effigies = List.of();
   private static int ticks;
   private static String island = "";

   private Events() {
   }

   static void tick(Minecraft mc) {
      if (mc.level == null || mc.player == null) {
         SPOTS.clear();
         return;
      }
      if (ticks++ % 20 == 0) {
         String now = Gui.inSkyBlock() ? World.island() : "";
         if (!now.equals(island)) {
            SPOTS.clear();
         }
         island = now;
         effigies = island.equals("The Rift") && QolConfig.D.effigies && World.area().contains("Stillgore") ? effigies(sidebar(mc)) : List.of();
      }
      boolean carnival = island.equals("Hub") && QolConfig.D.carnivalHelper;
      Vec3 at = mc.player.position();
      if (!carnival && SPOTS.isEmpty() && effigies.isEmpty()) {
         return;
      }
      try (Gizmos.TemporaryCollection c = mc.collectPerTickGizmos()) {
         if (carnival && FISH.contains(at)) {
            for (ArmorStand a : mc.level.getEntitiesOfClass(ArmorStand.class, FISH)) {
               ItemStack h = a.getItemBySlot(EquipmentSlot.HEAD);
               String s = h.is(Items.PLAYER_HEAD) ? PetHud.skinOf(h) : null;
               if (s != null && has(s, YELLOW)) {
                  Marks.box(AABB.ofSize(a.position().add(0, 1.7, 0), 0.8, 0.8, 0.8), 0xFFE040, 3.0F, true);
               }
            }
         } else if (carnival && ZOMBIES.contains(at)) {
            for (Zombie z : mc.level.getEntitiesOfClass(Zombie.class, ZOMBIES)) {
               int col = zombie(z.getItemBySlot(EquipmentSlot.CHEST));
               if (col != 0) {
                  Marks.box(z.getBoundingBox().inflate(0.05), col, 3.0F, true);
               }
            }
            for (int[] l : LAMPS) {
               BlockState b = mc.level.getBlockState(new BlockPos(l[0], l[1], l[2]));
               if (b.is(Blocks.REDSTONE_LAMP) && b.getValue(BlockStateProperties.LIT)) {
                  Marks.block(new BlockPos(l[0], l[1], l[2]), 0xFF4040, true);
                  Marks.line(mc.player.getEyePosition().add(mc.player.getViewVector(1.0F)), new Vec3(l[0] + 0.5, l[1] + 0.5, l[2] + 0.5), 0xFF4040);
               }
            }
         }
         for (int i : effigies) {
            BlockPos p = new BlockPos(EFFIGY[i][0], EFFIGY[i][1], EFFIGY[i][2]);
            Marks.block(p, 0xFF3030, true);
            Marks.label(mc, Vec3.atCenterOf(p).add(0, 1.5, 0), "Effigy " + (i + 1), 0xFF5050);
         }
         long t = System.currentTimeMillis();
         SPOTS.entrySet().removeIf(e -> t - e.getValue() > STAY || !stays(mc, e.getKey()));
         for (BlockPos p : SPOTS.keySet()) {
            Marks.block(p, island.equals("The Farming Islands") ? 0xFFB040 : 0x50FF80, true);
         }
      } catch (Throwable ignored) {
      }
   }

   private static boolean has(String base64, String tex) {
      try {
         return new String(java.util.Base64.getDecoder().decode(base64), java.nio.charset.StandardCharsets.UTF_8).contains(tex);
      } catch (IllegalArgumentException e) {
         return false;
      }
   }

   /** Punkte nach Rüstung: Diamant 120, Gold 80, Eisen 50, Leder 30 */
   static int zombie(ItemStack st) {
      return st.is(Items.DIAMOND_CHESTPLATE) ? 0x40E0FF : st.is(Items.GOLDEN_CHESTPLATE) ? 0xFFD030 : st.is(Items.IRON_CHESTPLATE) ? 0xE0E0E0 : st.is(Items.LEATHER_CHESTPLATE) ? 0xB06A30 : 0;
   }

   private static boolean stays(Minecraft mc, BlockPos p) {
      if (island.equals("The Farming Islands")) {
         BlockState b = mc.level.getBlockState(p);
         return b.is(Blocks.RED_MUSHROOM) || b.is(Blocks.BROWN_MUSHROOM);
      }
      return !p.closerToCenterThan(mc.player.position(), 24) || strings(mc, p) > 0;
   }

   private static int strings(Minecraft mc, BlockPos p) {
      int n = 0;
      for (Display.ItemDisplay d : mc.level.getEntitiesOfClass(Display.ItemDisplay.class, AABB.ofSize(Vec3.atCenterOf(p), 1, 1, 1))) {
         n += d.getSlot(0).get().is(Items.STRING) ? 1 : 0;
      }
      return n;
   }

   public static void onParticle(ClientboundLevelParticlesPacket packet) {
      Minecraft mc = Minecraft.getInstance();
      boolean barn = island.equals("The Farming Islands") && QolConfig.D.barnHelper;
      boolean hunt = QolConfig.D.floorDrops && (island.equals("Galatea") || island.startsWith("Torrhus") || island.contains("Safari"));
      if (mc.level == null || mc.player == null || !barn && !hunt) {
         return;
      }
      Pkt p = Pkt.of(packet);
      if (barn && p.type().getType() == ParticleTypes.ENTITY_EFFECT) {
         BlockPos b = BlockPos.containing(p.x(), p.y(), p.z());
         if (stays(mc, b)) {
            SPOTS.put(b, System.currentTimeMillis());
         }
      } else if (hunt && p.type().getType() == ParticleTypes.HAPPY_VILLAGER) {
         BlockPos b = BlockPos.containing(p.x(), p.y() - 1, p.z());
         if (strings(mc, b) == 3) {
            SPOTS.put(b, System.currentTimeMillis());
         }
      }
   }

   /** Nummern (0 bis 5) der Effigies, die in der Seitenleiste noch grau sind. */
   static List<Integer> effigies(List<Component> side) {
      List<Integer> out = new ArrayList<>();
      for (Component line : side) {
         if (!line.getString().contains("Effigies")) {
            continue;
         }
         StringBuilder text = new StringBuilder();
         List<Boolean> gray = new ArrayList<>();
         boolean[] legacy = {false, false}; // [aktiv, grau]
         walk(line, null, text, gray, legacy);
         int k = 0;
         for (int i = text.indexOf("Effigies") + 8; i < text.length() && k < 6; i++) {
            if (text.charAt(i) == ':' || Character.isWhitespace(text.charAt(i))) {
               continue;
            }
            if (gray.get(i)) {
               out.add(k);
            }
            k++;
         }
      }
      return out;
   }

private static void walk(Component c, TextColor parent, StringBuilder text, List<Boolean> gray, boolean[] legacy) {
   TextColor col = c.getStyle().getColor() != null ? c.getStyle().getColor() : parent;
   boolean g = TextColor.fromLegacyFormat(ChatFormatting.GRAY).equals(col);
   String s = c.plainCopy().getString(); // ohne Geschwister
   for (int i = 0; i < s.length(); i++) {
      if (s.charAt(i) == '§' && i + 1 < s.length()) {
         legacy[0] = true;
         legacy[1] = s.charAt(++i) == '7';
      } else {
         text.append(s.charAt(i));
         gray.add(legacy[0] ? legacy[1] : g);
      }
   }
   for (Component x : c.getSiblings()) {
      walk(x, col, text, gray, legacy);
   }
}

private static List<Component> sidebar(Minecraft mc) {
      List<Component> out = new ArrayList<>();
      for (PlayerTeam t : mc.level.getScoreboard().getPlayerTeams()) {
         out.add(Component.empty().append(t.getPlayerPrefix()).append(t.getPlayerSuffix()));
      }
      return out;
   }

   /** Ergebnis der Rechenaufgabe oder null */
   static String math(String l) {
      Matcher m = MATH.matcher(l.trim());
      return m.find() ? CalcMath.solve(m.group(1)) : null;
   }

   static void onChat(String l) {
      String r = QolConfig.D.quickMaths ? math(l) : null;
      Minecraft mc = Minecraft.getInstance();
      if (r != null && mc.player != null) {
         mc.player.sendSystemMessage(Component.literal("§6[SkyNet] §7Answer: §b§l" + r + " §a[put in chat]").withStyle(s -> s.withClickEvent(new ClickEvent.SuggestCommand(r))
            .withHoverEvent(new HoverEvent.ShowText(Component.literal("§7Opens the chat with the answer")))));
      }
   }

   public static String debug() {
      return "events " + island + ", spots " + SPOTS.size() + ", effigies " + effigies;
   }
}
