package net.skynet.common;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.skynet.Modules;

/**
 * Fehlerbericht zum Weitergeben (/skynet report): Versionen, Mods, Insel, Fehler aus dem Log, letzte Spielmeldungen, Diana- und
 * Leistungsprotokoll in einer Textdatei. Es wird nichts verschickt; Namen, IDs, Pfade und Adressen werden vorher entfernt.
 */
public final class Report {
   private static final Pattern UUID = Pattern.compile("\\b[0-9a-fA-F]{8}-?(?:[0-9a-fA-F]{4}-?){3}[0-9a-fA-F]{12}\\b");
   private static final Pattern HOME = Pattern.compile("(?i)([A-Z]:[\\\\/]+Users[\\\\/]+|/home/|/Users/)[^\\\\/\\s\"']+");
   private static final Pattern MAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.]+");
   private static final Pattern IP = Pattern.compile("\\b\\d{1,3}(?:\\.\\d{1,3}){3}\\b");
   private static final Pattern SECRET = Pattern.compile("(?i)((?:token|api[-_ ]?key|session(?:[-_ ]?id)?|password|secret|authorization)\\b[\"']?\\s*[:=]\\s*)\\S+(?: [A-Za-z0-9._-]{20,})?");
   /** Rang davor oder eine Handlung dahinter: hier steht ein Spielername, auch wenn er nicht mehr in der Liste ist */
   private static final Pattern RANKED = Pattern.compile("(\\[(?:VIP|MVP|YOUTUBE|ADMIN|GM|MOD)[^\\]]*\\]\\s*)[A-Za-z0-9_]{2,16}");
   private static final Pattern DOES = Pattern.compile("\\b(?!just\\b)[A-Za-z0-9_]{2,16}(?= (?:joined|left|has (?:joined|left|been|invited)|invited|entered|(?:just )?found an?|was removed|disbanded|is traveling|is now ready|is no longer ready|opened an? |was killed|was revived|died|fell |burned|disconnected|reconnected|became|selected the|picked up|has obtained|completed a|activated a|unlocked))");
   private static final Pattern PRIVATE = Pattern.compile("^(?:From|To|Friend|Friends|Guild|Officer|Party|Co-op|Bank|Your new API) ?[>\\[A-Za-z0-9_ ]*(?:>|:|\\[)");

   private Report() {
   }

   private static final Pattern SPEAKER = Pattern.compile("(?:\\[(?:VIP|MVP|YOUTUBE|ADMIN|GM|MOD)[^\\]]*\\]\\s*|\\[CHAT\\] (?:\\[\\d+\\] )?(?:\\S )?)([A-Za-z0-9_]{3,16})(?=:| \\[[^\\]]*\\]:| (?:joined|left|entered|is now ready))");

   /** Namen aus dem ganzen Log, auch von Spielern, die schon weg sind */
   static java.util.Set<String> speakers(List<String> log) {
      java.util.Set<String> out = new java.util.HashSet<>();
      for (String l : log) {
         if (l.contains("[CHAT]")) {
            var m = SPEAKER.matcher(Theme.strip(l));
            while (m.find()) {
               String n = m.group(1);
               if (!WORDS.contains(n)) {
                  out.add(n);
               }
            }
         }
      }
      return out;
   }

   /** Meldungen des Spiels, die wie „Name: …“ aussehen */
   private static final java.util.Set<String> WORDS = java.util.Set.of("You", "Your", "The", "Party", "Guild", "Friend", "Server", "Warning", "Profile", "Reward", "Rewards", "Status", "Error", "Note", "Tip", "Cost", "Total", "Score", "Time", "Drops", "SkyNet", "Someone", "Player");

   /** Alles raus, was auf eine Person zeigt. names: Spieler in der Nähe und man selbst */
   static String clean(String s, Collection<String> names) {
      s = HOME.matcher(s).replaceAll("$1user");
      s = UUID.matcher(s).replaceAll("<id>");
      s = MAIL.matcher(s).replaceAll("<mail>");
      s = SECRET.matcher(s).replaceAll("$1<removed>");
      s = IP.matcher(s).replaceAll("<ip>");
      s = RANKED.matcher(s).replaceAll("$1Player");
      s = DOES.matcher(s).replaceAll("Player");
      for (String n : names) {
         if (n != null && n.length() >= 3) {
            s = s.replaceAll("(?i)(?<![A-Za-z0-9_])" + Pattern.quote(n) + "(?![A-Za-z0-9_])", "Player");
         }
      }
      return s;
   }

   /** Fehler mit ihren Stapelzeilen (höchstens 14 je Fehler), gleiche nur einmal; dazu Zeilen von SkyNet selbst */
   static List<String> errors(List<String> log) {
      List<String> out = new ArrayList<>();
      java.util.Set<String> seen = new java.util.HashSet<>();
      int keep = 0;
      for (String l : log) {
         boolean head = l.startsWith("[");
         if (head) {
            boolean bad = (l.contains("/ERROR]") || l.contains("/WARN]") || l.contains("/FATAL]")) && !l.contains("[CHAT]");
            boolean own = l.contains("SkyNet") && !l.contains("[CHAT]");
            keep = (bad || own) && seen.add(UUID.matcher(l.replaceFirst("^\\[[^]]*]", "")).replaceAll("#").replaceAll("\\d+", "#")) ? 14 : 0;
            if (keep > 0) {
               out.add(l);
            }
         } else if (keep > 0) {
            keep--;
            out.add(l);
         }
      }
      return out;
   }

   /** Meldungen des Spiels ohne alles, was Spieler geschrieben haben */
   static List<String> game(List<String> log) {
      List<String> out = new ArrayList<>();
      for (String l : log) {
         int i = l.indexOf("[CHAT] ");
         if (i >= 0) {
            String s = Theme.strip(l.substring(i + 7)).trim();
            if (!s.isEmpty() && !Chat.isPlayer(s) && !PRIVATE.matcher(s).find()) {
               out.add(l.substring(0, Math.min(l.length(), 10)) + " " + s);
            }
         }
      }
      return out;
   }

   private static List<String> tail(List<String> l, int n) {
      return l.size() > n ? l.subList(l.size() - n, l.size()) : l;
   }

   private static List<String> read(Path p) {
      try {
         return new String(Files.readAllBytes(p), StandardCharsets.UTF_8).lines().toList();
      } catch (Exception e) {
         return List.of();
      }
   }

   private static void part(StringBuilder b, String title, List<String> lines) {
      b.append("\n==== ").append(title).append(" ====\n");
      if (lines.isEmpty()) {
         b.append("(nothing)\n");
      }
      for (String l : lines) {
         b.append(l.length() > 400 ? l.substring(0, 400) + " …" : l).append('\n');
      }
   }

   private static String build(List<String> game, List<String> state, Path logs, Path cfg, List<String> names) {
      StringBuilder b = new StringBuilder();
      state.forEach(s -> b.append(s).append('\n'));
      List<String> log = read(logs.resolve("latest.log"));
      part(b, "Errors and SkyNet lines", tail(errors(log), 220));
      part(b, "Game messages (no player chat)", tail(game, 90));
      part(b, "Slowest parts", tail(read(cfg.resolve("perf.txt")), 26));
      List<String> diana = read(cfg.resolve("diana-log.txt")).stream().filter(s -> !s.startsWith("  ")).toList();
      part(b, "Diana", tail(diana, 60));
      return clean(b.toString(), names);
   }

   private static List<String> state(Minecraft mc) {
      List<String> l = new ArrayList<>();
      FabricLoader f = FabricLoader.getInstance();
      l.add("SkyNet " + Modules.version() + " · Minecraft " + f.getRawGameVersion() + " · Java " + System.getProperty("java.version"));
      l.add("OS " + System.getProperty("os.name") + " · FPS " + mc.getFps() + " · Memory " + (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory() >> 20) + " / " + (Runtime.getRuntime().maxMemory() >> 20) + " MB");
      l.add("Island " + World.island() + " · Area " + World.area());
      if (mc.player != null) {
         l.add("Position " + mc.player.blockPosition().toShortString());
      }
      l.add("Screen " + (mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getSimpleName()));
      List<String> off = new ArrayList<>();
      for (String[] m : Modules.ALL) {
         if (!Modules.on(m[0])) {
            off.add(m[0]);
         }
      }
      l.add("Switched off: " + (off.isEmpty() ? "nothing" : String.join(", ", off)));
      l.add("Mods: " + String.join(", ", f.getAllMods().stream().filter(m -> m.getContainingMod().isEmpty()).map(m -> m.getMetadata().getId() + " " + m.getMetadata().getVersion().getFriendlyString()).sorted().toList()));
      return l;
   }

   public static void write() {
      Minecraft mc = Minecraft.getInstance();
      List<String> names = new ArrayList<>();
      names.add(mc.getUser().getName());
      if (mc.getConnection() != null) {
         mc.getConnection().getOnlinePlayers().forEach(p -> {
            String n = p.getProfile().name();
            if (n != null && n.matches("[A-Za-z0-9_]{3,16}")) {
               names.add(n);
            }
         });
      }
      List<String> state = state(mc);
      Path root = FabricLoader.getInstance().getGameDir(), cfg = FabricLoader.getInstance().getConfigDir().resolve("skynet");
      Thread t = new Thread(() -> {
         try {
            List<String> log = read(root.resolve("logs").resolve("latest.log"));
            names.addAll(speakers(log));
            String s = build(game(log), state, root.resolve("logs"), cfg, names);
            Path dir = root.resolve("skynet-reports");
            Files.createDirectories(dir);
            Path file = dir.resolve("skynet-report-" + DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss", Locale.ROOT).format(LocalDateTime.now()) + ".txt");
            Files.writeString(file, s, StandardCharsets.UTF_8);
            try (Stream<Path> old = Files.list(dir)) {
               List<Path> l = old.filter(p -> p.getFileName().toString().startsWith("skynet-report-")).sorted().toList();
               for (int i = 0; i < l.size() - 10; i++) {
                  Files.deleteIfExists(l.get(i));
               }
            }
            mc.execute(() -> done(mc, file, dir));
         } catch (Exception e) {
            mc.execute(() -> Fx.msg("§6[SkyNet]", "§cReport could not be written: " + e.getMessage()));
         }
      }, "SkyNet report");
      t.setDaemon(true);
      t.start();
   }

   private static void done(Minecraft mc, Path file, Path dir) {
      last = file;
      if (mc.player == null) {
         return;
      }
      mc.player.sendSystemMessage(Component.literal("§6[SkyNet] §aBug report saved. §7Player names, chat and ids are left out, nothing was sent."));
      mc.player.sendSystemMessage(Component.literal("§6[SkyNet] ").append(link("§e§n[Open folder]", new ClickEvent.OpenFile(dir.toAbsolutePath().toString())))
         .append(Component.literal(" ")).append(link("§e§n[Read it]", new ClickEvent.OpenFile(file.toAbsolutePath().toString())))
         .append(Component.literal(" §7Drop the file into the SkyNet Discord and write what went wrong.")));
   }

   private static Component link(String s, ClickEvent c) {
      return Component.literal(s).withStyle(x -> x.withClickEvent(c));
   }

   static volatile Path last = null;

   /** für den Test: Name der letzten Datei */
   public static String debug() {
      return last == null ? "no report" : "report " + last.getFileName();
   }
}
