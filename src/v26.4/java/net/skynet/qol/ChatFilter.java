package net.skynet.qol;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * Chat-Spam ausblenden (je Gruppe abschaltbar) und die Stash-Erinnerung auf eine klickbare Zeile kürzen.
 * Alle Muster gelten für die ganze Zeile (^…$): Spieler-Chat („[MVP+] Name: …“) wird nie versteckt.
 * Läuft in einer späten ALLOW_GAME-Phase, damit Slayer-/Hollows-Parser die Zeilen vorher sehen.
 */
public final class ChatFilter {
   static final String NUM = "-?[0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9])?";
   static final Pattern ABILITY = Pattern.compile("^(?:This ability is on cooldown for " + NUM + "s\\.|No more charges, next one in " + NUM + "s!)$");
   static final Pattern COMBO = Pattern.compile(
      "^(?:\\+\\d+ Kill Combo(?: \\+\\d+(?:% \\S+ Magic Find| coins per kill|\\S? Combat Wisdom))?|Your Kill Combo has expired! You reached a \\d+ Kill Combo!)$");
   static final Pattern SLAYER = Pattern.compile("^(?:No [A-Za-z ]+ Boss found!|Removed \\d+ Bloodfrenzy!)$");
   static final Pattern HEAL = Pattern.compile("^(?:You healed yourself for " + NUM + " health!|[A-Za-z0-9_]{2,16} healed you for " + NUM + " health!)$");
   static final Pattern DAMAGE = Pattern.compile("^Your (?:Implosion|Molten Wave|Spirit Sceptre|Witherborn) hit " + NUM + " enem(?:y|ies) for " + NUM + " damage\\.$");
   static final Pattern BLOCKS = Pattern.compile("^There are blocks in the way!$");
   static final Pattern PAD = Pattern.compile("^(?:Warped from the .* Teleport Pad to the .* Teleport Pad!|This Teleport Pad does not have a destination set!)$");
   static final Pattern BUFFS = Pattern.compile("^(?:New day! Your (?:Sky Mall|Lottery|Beekeeper) buff changed!|New buff: .*\\.|You can disable this messaging by toggling (?:Sky Mall|Lottery|BeeKeeper) in your /ho[tf][mf]!)$");
   static final Pattern AUTOPET = Pattern.compile("^Autopet equipped your .+! VIEW RULE$");
   static final Pattern PROGRESS = Pattern.compile("^(?:\\[(?:Bazaar|Auction)] )?(?:Executing instant (?:sell|buy)|Putting (?:goods|item|coins) in escrow|Claiming order|Submitting (?:sell offer|buy order)|Cancelling order|Processing (?:bid|purchase)|Setting up the auction)\\.\\.\\.$");
   static final Pattern TRAVEL = Pattern.compile("^(?:Warping(?: you to your SkyBlock island)?\\.\\.\\.|Sending to server \\S+\\.\\.\\.|Profile ID: [0-9a-f-]{36})$");
   static final Pattern KILL_HEAL = Pattern.compile("^Your Slayer Kill gave you " + NUM + " HP healing for " + NUM + " seconds!$");
   static final Pattern SWEEP = Pattern.compile("^\\s*(?:Sweep Details: .+ Sweep|[A-Za-z ]+ Tree Toughness: .+ Logs|Axe throw: -\\d+% Sweep .+ Logs|Wrong Style: -\\d+% Sweep .+)$");
   static final Pattern STASH = Pattern.compile("^You have ([\\d,]+) (items|materials) stashed away!$");
   static final Pattern STASH_TYPES = Pattern.compile("^\\(This totals (\\d+) types? of materials stashed!\\)$");
   static final Pattern STASH_CLICK = Pattern.compile("^>>> CLICK HERE to pick them up! <<<$");

   private static String stashCount;
   private static boolean stashMaterials;
   private static String stashTypes;
   private static long stashAt;
   private static long buffAt;

   private ChatFilter() {
   }

   /** ALLOW_GAME: false = Zeile ausblenden. */
   public static boolean allow(Component msg) {
      String s = Gui.strip(msg.getString());
      QolConfig.Data d = QolConfig.D;
      long now = System.currentTimeMillis();
      if (d.compactStash) {
         Matcher m = STASH.matcher(s);
         if (m.matches()) {
            stashCount = m.group(1);
            stashMaterials = m.group(2).equals("materials");
            stashTypes = null;
            stashAt = now;
            return false;
         }
         if (now - stashAt < 1500L) {
            Matcher t = STASH_TYPES.matcher(s);
            if (t.matches()) {
               stashTypes = t.group(1);
               return false;
            }
            if (STASH_CLICK.matcher(s).matches() && stashCount != null) {
               show(compactStash(stashCount, stashMaterials, stashTypes, clickOf(msg)));
               stashCount = null;
               stashAt = now; // Leerzeilen danach (und vor dem zweiten Block) gehören noch dazu
               return false;
            }
            // Leerzeilen nach einem Stash-Block. Die erste Leerzeile davor kommt zu früh und bleibt.
            if (s.isEmpty()) {
               return false;
            }
         }
      }
      if (s.isEmpty()) {
         return true;
      }
      if (d.hideAbilityCooldown && ABILITY.matcher(s).matches()) {
         Cooldowns.onChat(s); // GAME feuert für versteckte Zeilen nicht: Restzeit hier korrigieren
         return false;
      }
      if (d.hideKillCombo && COMBO.matcher(s).matches()) {
         return false;
      }
      if (d.hideAutopet && d.petDisplay && AUTOPET.matcher(s).matches()) {
         // versteckte Zeilen loesen GAME nicht aus: Pet-Fenster und Diana selbst fuettern
         PetHud.onChat(s, msg);
         net.skynet.Safe.run("pet hidden", () -> net.skynet.diana.Pet.onChat(msg.getString()));
         return false;
      }
      if (d.hideProgress && PROGRESS.matcher(s).matches()) {
         return false;
      }
      if (d.hideTravel && TRAVEL.matcher(s).matches()) {
         return false;
      }
      if (d.hideHealMessages && KILL_HEAL.matcher(s).matches()) {
         return false;
      }
      if (d.hideSweepDetails && SWEEP.matcher(s).matches()) {
         net.skynet.foraging.Foraging.onChat(msg);
         return false;
      }
      if (d.hideSlayerSpam && SLAYER.matcher(s).matches()) {
         return false;
      }
      if (d.hideHealMessages && HEAL.matcher(s).matches()) {
         return false;
      }
      if (d.hideAbilityDamage && DAMAGE.matcher(s).matches()) {
         return false;
      }
      if (d.hideBlocksInTheWay && BLOCKS.matcher(s).matches()) {
         return false;
      }
      if (d.hideTeleportPad && PAD.matcher(s).matches()) {
         return false;
      }
      if (d.hideDailyBuffs) {
         // „New buff: …“ ist allgemein formuliert → nur direkt nach „New day! …“ ausblenden
         if (s.startsWith("New day! Your ") && BUFFS.matcher(s).matches()) {
            buffAt = now;
            return false;
         }
         if (now - buffAt < 3000L && BUFFS.matcher(s).matches()) {
            return false;
         }
      }
      return true;
   }

   static ClickEvent clickOf(Component msg) {
      ClickEvent[] out = new ClickEvent[1];
      msg.visitUnbounded((Style st, String txt) -> {
         if (out[0] == null && st.getClickEvent() != null) {
            out[0] = st.getClickEvent();
         }
         return Optional.empty();
      }, Style.EMPTY);
      return out[0];
   }

   static String compactText(String count, boolean materials, String types) {
      return materials
         ? "§3✦ Stash §8· §b" + count + " §7materials" + (types != null ? " §8(" + types + " types)" : "") + " §8· §b§l[PICK UP]"
         : "§6✦ Stash §8· §a" + count + " §7items §8· §e§l[PICK UP]";
   }

   static Component compactStash(String count, boolean materials, String types, ClickEvent click) {
      MutableComponent c = Component.literal(compactText(count, materials, types));
      if (click != null) {
         c = c.withStyle(st -> st.withClickEvent(click).withHoverEvent(new HoverEvent.ShowText(Component.literal("§7Click to pick them up"))));
      }
      return c;
   }

   private static void show(Component c) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         mc.player.sendSystemMessage(c);
      }
   }
}
