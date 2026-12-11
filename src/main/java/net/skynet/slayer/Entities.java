package net.skynet.slayer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;

public final class Entities {
   public static volatile List<Entities.Target> targets = List.of();
   public static volatile Entities.Target ownBoss = null;
   public static volatile String info = "";
   private static final Pattern HP = Pattern.compile("([\\d.,]+[kKmMbB]?)(?:/[\\d.,]+[kKmMbB]?)?❤");
   private static final Pattern HITS = Pattern.compile("(\\d+) Hits?\\b");
   private static final Pattern TIMER = Pattern.compile("^\\d{1,2}:\\d{2}$");
   private static final Set<Integer> SEEN = new HashSet<>();
   private static Object lastLevel = null;
   private static final Set<Integer> OTHER_NEAR = new HashSet<>();
   public static volatile boolean otherBossNear = false;
   public static volatile long otherBossGoneAt = 0L;

   private Entities() {
   }

   public static void tick(Minecraft mc) {
      if (mc.level != null && mc.player != null) {
         if (mc.level != lastLevel) {
            lastLevel = mc.level;
            SEEN.clear();
         }

         List<Entities.Tag> tags = new ArrayList<>();
         List<LivingEntity> mobs = new ArrayList<>();

         for (Entity e : mc.level.entitiesForRendering()) {
            if (e != mc.player && !e.isRemoved()) {
               Component cn = e.getCustomName();
               boolean nameTag = e instanceof ArmorStand || !(e instanceof LivingEntity);
               if (cn != null && nameTag) {
                  String raw = Theme.strip(cn.getString());
                  if (!raw.isBlank()) {
                     tags.add(new Entities.Tag(e, raw, Theme.clean(raw)));
                  }
               } else if (e instanceof LivingEntity le
                  && !(e instanceof ArmorStand)
                  && le.isAlive()
                  && !(e instanceof Player p && mc.getConnection() != null && mc.getConnection().getPlayerInfo(p.getUUID()) != null)) {
                  mobs.add(le);
               }
            }
         }

         lastTags = tags;
         String me = mc.player.getName().getString();
         List<Entities.Target> out = new ArrayList<>();
         Entities.Target own = null;

         for (Entities.Tag t : tags) {
            if (!t.clean.startsWith("Spawned by")) {
               SlayerType type = null;
               String name = null;
               Entities.Kind kind = null;

               for (SlayerType st : SlayerType.values()) {
                  for (String mb : st.minibosses) {
                     if (t.clean.contains(mb)) {
                        type = st;
                        name = mb;
                        kind = Entities.Kind.MINIBOSS;
                        break;
                     }
                  }

                  if (kind != null) {
                     break;
                  }

                  for (String b : st.bosses) {
                     if (t.clean.contains(b)) {
                        type = st;
                        name = b;
                        kind = Entities.Kind.OTHER_BOSS;
                        break;
                     }
                  }

                  if (kind != null) {
                     break;
                  }
               }

               if (kind != null) {
                  String owner = "";
                  String timer = "";
                  if (kind == Entities.Kind.OTHER_BOSS) {
                     for (Entities.Tag o : tags) {
                        if (o != t && near(o.e, t.e, 2.0, 3.5)) {
                           if (o.clean.startsWith("Spawned by")) {
                              // Rang-Präfix ([MVP+] …) und Reste entfernen, sonst passt der Name nie.
                              owner = o.clean.substring(o.clean.indexOf(58) + 1).replaceAll("\\[[^\\]]*\\]", "").trim();
                              int sp = owner.lastIndexOf(' ');
                              if (sp >= 0) {
                                 owner = owner.substring(sp + 1);
                              }
                           } else if (TIMER.matcher(o.clean).matches()) {
                              timer = o.clean;
                           }
                        }
                     }

                     if (!owner.isEmpty() && owner.equalsIgnoreCase(me)) {
                        kind = Entities.Kind.OWN_BOSS;
                     }
                  }

                  Matcher m = HP.matcher(t.raw.replace(" ", ""));
                  String hp = m.find() ? m.group(1) + "❤" : "";
                  if (hp.isEmpty()) {
                     Matcher hm = HITS.matcher(t.clean);
                     if (hm.find()) {
                        hp = hm.group(1) + " Hits";
                     }
                  }

                  LivingEntity mob = findMob(t.e, mobs);
                  Entities.Target tg = new Entities.Target(kind, (Entity)(mob != null ? mob : t.e), t.e, name, hp, timer, owner, type);
                  out.add(tg);
                  if (kind == Entities.Kind.OWN_BOSS && (own == null || dist2(mc.player, tg.mob) < dist2(mc.player, own.mob))) {
                     own = tg;
                  }

                  if (kind == Entities.Kind.MINIBOSS) {
                     alertMiniboss(mc, tg);
                  }
               }
            }
         }

         // Fallback im Kampf: kein „Spawned by“ gefunden → nächster Boss des aktiven Slayers ohne fremden Besitzer (≤ 30 Blöcke).
         if (own == null && Slayer.status == Slayer.Status.BOSS) {
            double best = 900.0;
            for (Entities.Target tg : out) {
               boolean foreign = !tg.owner.isEmpty() && !tg.owner.equalsIgnoreCase(me);
               if (tg.kind == Entities.Kind.OTHER_BOSS && !foreign && (Slayer.type == null || tg.type == Slayer.type)) {
                  double d2 = dist2(mc.player, tg.mob);
                  if (d2 < best) {
                     best = d2;
                     own = tg;
                  }
               }
            }
         }

         if (own != null && Slayer.bossSpawnAt == 0L && Slayer.questActive) {
            Slayer.bossSpawnAt = System.currentTimeMillis();
         }

         if (own != null) {
            Slayer.lastActivityAt = System.currentTimeMillis();
         }

         long now = System.currentTimeMillis();
         Set<Integer> near = new HashSet<>();

         for (Entities.Target tg : out) {
            if (tg.kind == Entities.Kind.OTHER_BOSS && dist2(mc.player, tg.mob) < 1600.0) {
               near.add(tg.mob.getId());
            }
         }

         for (Integer id : OTHER_NEAR) {
            if (!near.contains(id)) {
               otherBossGoneAt = now;
            }
         }

         OTHER_NEAR.clear();
         OTHER_NEAR.addAll(near);
         otherBossNear = !near.isEmpty();
         targets = out;
         ownBoss = own;
         info = tags.size() + Theme.tr(" Schilder · ", " name tags · ") + mobs.size() + " Mobs · " + out.size() + Theme.tr(" markiert", " marked");
      } else {
         targets = List.of();
         ownBoss = null;
      }
   }

   private static LivingEntity findMob(Entity stand, List<LivingEntity> mobs) {
      LivingEntity best = null;
      double bd = Double.MAX_VALUE;

      for (LivingEntity m : mobs) {
         double dx = m.getX() - stand.getX();
         double dz = m.getZ() - stand.getZ();
         double hd = dx * dx + dz * dz;
         if (!(hd > 2.5600000000000005)) {
            double dy = stand.getY() - m.getY();
            if (!(dy < -0.5) && !(dy > m.getBbHeight() + 3.2)) {
               double score = hd + Math.abs(dy - m.getBbHeight()) * 0.5;
               if (score < bd) {
                  bd = score;
                  best = m;
               }
            }
         }
      }

      return best;
   }

   private static volatile List<Entities.Tag> lastTags = List.of();

   /** /skynets boss: Namensschilder im Umkreis von 12 Blöcken (Text, Höhe) zum Prüfen der Boss-Erkennung. */
   public static List<String> dump(Minecraft mc) {
      List<String> out = new ArrayList<>();
      Entities.Target ob = ownBoss;
      out.add("ownBoss: " + (ob == null ? "–" : ob.name + " hp=" + ob.hp + " owner=" + ob.owner + " kind=" + ob.kind));
      for (Entities.Tag t : lastTags) {
         if (mc.player != null && dist2(mc.player, t.e) < 144.0) {
            out.add(String.format(java.util.Locale.ROOT, "%.1f/%.1f/%.1f  %s", t.e.getX(), t.e.getY(), t.e.getZ(), t.clean));
         }
      }
      return out;
   }

   private static boolean near(Entity a, Entity b, double h, double v) {
      double dx = a.getX() - b.getX();
      double dz = a.getZ() - b.getZ();
      return dx * dx + dz * dz <= h * h && Math.abs(a.getY() - b.getY()) <= v;
   }

   private static double dist2(Entity a, Entity b) {
      double dx = a.getX() - b.getX();
      double dy = a.getY() - b.getY();
      double dz = a.getZ() - b.getZ();
      return dx * dx + dy * dy + dz * dz;
   }

   private static void alertMiniboss(Minecraft mc, Entities.Target t) {
      if (SEEN.add(t.stand.getId())) {
         if (Config.D.minibossAlert && Slayer.questActive && !(dist2(mc.player, t.mob) > 400.0)) {
            try {
               mc.gui.hud.setTimes(3, 30, 8);
               mc.gui.hud.setSubtitle(Component.literal("§f" + t.name + (t.hp.isEmpty() ? "" : " §c" + t.hp)));
               mc.gui.hud.setTitle(Component.literal("§d§lMINIBOSS!"));
            } catch (Exception var3) {
            }

            mc.player.playSound((SoundEvent)SoundEvents.NOTE_BLOCK_PLING.value(), 1.0F, 1.6F);
         }
      }
   }

   static int mix(int a, int b) {
      int r = ((a >> 16 & 0xFF) + (b >> 16 & 0xFF)) / 2;
      int g = ((a >> 8 & 0xFF) + (b >> 8 & 0xFF)) / 2;
      int bl = ((a & 0xFF) + (b & 0xFF)) / 2;
      return 0xFF000000 | r << 16 | g << 8 | bl;
   }

   public enum Kind {
      OWN_BOSS,
      OTHER_BOSS,
      MINIBOSS;
   }

   private record Tag(Entity e, String raw, String clean) {
   }

   public static final class Target {
      public final Entities.Kind kind;
      public final Entity mob;
      public final Entity stand;
      public final String name;
      public final String hp;
      public final String timer;
      public final String owner;
      public final SlayerType type;

      Target(Entities.Kind kind, Entity mob, Entity stand, String name, String hp, String timer, String owner, SlayerType type) {
         this.kind = kind;
         this.mob = mob;
         this.stand = stand;
         this.name = name;
         this.hp = hp;
         this.timer = timer;
         this.owner = owner;
         this.type = type;
      }

      public int color() {
         return switch (this.kind) {
            case OWN_BOSS -> -18905;
            case OTHER_BOSS -> -6642758;
            case MINIBOSS -> this.type != null ? Entities.mix(this.type.color, -43521) : -43521;
         };
      }
   }
}
