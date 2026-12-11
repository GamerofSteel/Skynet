package net.skynet.slayer;
import net.minecraft.resources.Identifier;
public class I3Test {
  static int t(String[] rows) {
    Item3D m = new Item3D("x", "x");
    int h = rows.length, w = rows[0].length();
    boolean ok = m.build(Identifier.fromNamespaceAndPath("t", "t"), (x, y) -> rows[y].charAt(x) == '#' ? 0xFF336699 : 0, w, h);
    return ok ? m.nq : -1;
  }
  public static void main(String[] a) {
    System.out.println("square=" + t(new String[]{"....", ".##.", ".##.", "...."}) + " (4)");
    System.out.println("L=" + t(new String[]{"#..", "#..", "###"}) + " (6)");
    System.out.println("ring=" + t(new String[]{"###", "#.#", "###"}) + " (8)");
    System.out.println("empty=" + t(new String[]{"..", ".."}) + " (-1)");
  }
}