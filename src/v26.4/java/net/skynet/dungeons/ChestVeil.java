package net.skynet.dungeons;

import java.util.Locale;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Spoiler-Schutz: verdeckt eine Dungeon-Reward-Chest, bis Gamble entschieden hat (Spin startet oder nicht). */
public final class ChestVeil implements ClientModInitializer {
    static final long HOLD = 500, MAX = 2500;
    private static final net.skynet.common.Weak screen = new net.skynet.common.Weak();
    private static long opened, changed;
    private static String sig;
    private static boolean shown;
    /** Inhalte, die schon einmal frei waren: beim erneuten Oeffnen kein Verdecken. */
    private static final java.util.LinkedHashSet<String> SEEN = new java.util.LinkedHashSet<>();
    private static int seenRun = -1;

    @Override
    public void onInitializeClient() {
        ScreenEvents.AFTER_INIT.register((mc, s, w, h) -> {
            if (s instanceof AbstractContainerScreen<?> cs)
                ScreenEvents.afterExtract(s).register((sc, g) -> { int mx = g.mouseX(); int my = g.mouseY(); float d = g.partialTicks(); 
                    try { draw(cs, g, mc); } catch (Throwable ignored) {}
                });
        });
    }

    /** Verdecken, solange der Inhalt noch nicht HOLD ms ruhig ist (Gamble braucht 3 Ticks), max. MAX ms. */
    static boolean veil(long now, long opened, long changed) {
        return now - opened < MAX && now - changed < HOLD;
    }

    static boolean isOpenButton(String n) {
        n = n.toLowerCase(Locale.ROOT);
        return n.contains("open reward chest") || (n.startsWith("open") && n.contains("chest"));
    }

    private static void draw(AbstractContainerScreen<?> cs, GuiGraphicsExtractor g, Minecraft mc) {
        if (Config.D == null || !Config.D.gamble) return;
        long now = System.currentTimeMillis();
        if (!screen.is(cs)) { screen.set(cs); opened = now; changed = now; sig = null; shown = false; }
        boolean reward = ChestProfit.isRewardChest(Gamble.strip(Gui.title(cs)));
        StringBuilder sb = new StringBuilder();
        for (Slot sl : Gui.chestSlots(cs)) {
            ItemStack it = sl.getItem();
            if (it == null || it.isEmpty()) continue;
            String n = Gamble.strip(Gui.name(it));
            if (isOpenButton(n)) reward = true;
            sb.append('|').append(n).append('#').append(it.getCount());
        }
        if (!reward || sb.length() == 0 || shown) return; // leer = nichts zu sehen; einmal frei = bleibt frei
        if (seenRun != Gamble.run) { SEEN.clear(); seenRun = Gamble.run; } // neuer Run → alles wieder verdecken
        String s = Gamble.strip(Gui.title(cs)) + sb;
        if (!s.equals(sig)) { sig = s; changed = now; }
        // Schon gerollt/ausgewertet (erneutes Oeffnen) → nie verdecken.
        boolean again = SEEN.contains(s) || Gamble.rolled(cs);
        // Nur verdecken, wenn die Kiste auch rollt (wertvolles Item / Bedrock S+). Sonst frei, aber nicht festhalten:
        // kommt beim Nachfuellen noch was Wertvolles dazu, wird ab da verdeckt.
        if (!again && Gamble.wouldRoll(cs) != 1) return;
        boolean v = !again && veil(now, opened, changed);
        if (!v) {
            if (Gamble.debug) System.out.println("[SkyNet] ChestVeil aus" + (again ? " (schon gerollt)" : "") + " nach " + (now - opened) + " ms");
            shown = true;
            SEEN.add(s);
            if (SEEN.size() > 200) SEEN.remove(SEEN.iterator().next());
            return;
        }
        g.nextStratum();
        g.fill(0, 0, cs.width, cs.height, 0xFF0A0A0E); // voll deckend, sonst schimmert das Item durch
        String t = "Rolling...";
        g.text(mc.font, t, cs.width / 2 - t.length() * 3, cs.height / 2 - 4, 0xFFFFD45A, true);
    }
}
