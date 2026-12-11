package net.skynet.slayer;
import net.minecraft.resources.Identifier;
public class SpinTest {
  static final int N = 220;
  static boolean[] cov = new boolean[N * N];
  static int culled;
  static java.util.function.IntBinaryOperator mask;
  static boolean headMode;
  static void raster(float ox, float oy, float e1x, float e1y, float e2x, float e2y, int u0, int v0, int uw, int vh, boolean tex) {
    float det = e1x * e2y - e1y * e2x;
    if (det <= 0) { if (det < 0) culled++; return; }
    float minx = Math.min(Math.min(ox, ox + e1x), Math.min(ox + e2x, ox + e1x + e2x));
    float maxx = Math.max(Math.max(ox, ox + e1x), Math.max(ox + e2x, ox + e1x + e2x));
    float miny = Math.min(Math.min(oy, oy + e1y), Math.min(oy + e2y, oy + e1y + e2y));
    float maxy = Math.max(Math.max(oy, oy + e1y), Math.max(oy + e2y, oy + e1y + e2y));
    for (int y = Math.max(0, (int)miny); y <= Math.min(N - 1, (int)maxy); y++)
      for (int x = Math.max(0, (int)minx); x <= Math.min(N - 1, (int)maxx); x++) {
        float px = x + 0.5f - ox, py = y + 0.5f - oy;
        float s = (px * e2y - py * e2x) / det, t = (e1x * py - e1y * px) / det;
        if (s < 0 || s > 1 || t < 0 || t > 1) continue;
        if (tex) {
          int u = (int)Math.floor(u0 + s * uw - (uw < 0 ? 1e-4 : -1e-4)); int v = (int)Math.floor(v0 + t * vh - 1e-4);
          if (uw < 0) u = (int)Math.floor(u0 + s * uw - 1e-4);
          if (mask.applyAsInt(u, v) >>> 24 < 110) continue;
        }
        cov[y * N + x] = true;
      }
  }
  static final Item3D.Sink SINK = new Item3D.Sink() {
    public void fill(float ox, float oy, float e1x, float e1y, float e2x, float e2y, int c) { raster(ox, oy, e1x, e1y, e2x, e2y, 0, 0, 1, 1, false); }
    public void tex(Identifier id, float ox, float oy, float e1x, float e1y, float e2x, float e2y, int u0, int v0, int uw, int vh, int tw, int th, int c) { raster(ox, oy, e1x, e1y, e2x, e2y, u0, v0, uw, vh, true); }
  };
  static boolean near(boolean[] b, int x, int y, int r) {
    for (int dy = -r; dy <= r; dy++) for (int dx = -r; dx <= r; dx++) { int X = x + dx, Y = y + dy; if (X >= 0 && Y >= 0 && X < N && Y < N && b[Y * N + X]) return true; }
    return false;
  }
  static int fails;
  static void check(Item3D m, String label, float yaw, float pitch, float roll, float k, boolean[] truth) {
    int miss = 0, extra = 0;
    for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) {
      if (truth[y * N + x] && !near(cov, x, y, 1)) miss++;
      if (cov[y * N + x] && !near(truth, x, y, 2)) extra++;
    }
    if (culled > 0 || extra > 0 || (k == 1f && miss > 0) || miss > 3) { fails++; if (fails < 15) System.out.printf("FAIL %s yaw=%.0f pitch=%.1f roll=%.1f k=%.2f miss=%d extra=%d culled=%d%n", label, Math.toDegrees(yaw), pitch, roll, k, miss, extra, culled); }
  }
  public static void main(String[] a) {
    String[] sword = {
      "..............##", ".............#a#", "............#a#.", "...........#a#..", "..........#a#...", ".........#a#....", "........#a#.....", ".......#a#......",
      "..#...#a#.......", "...#.#a#........", "....#b#.........", "....##..........", "...#b#c.........", "..#b#..#........", ".#b#............", "##.............." };
    int cnt = 0;
    final float S = 120, cx = 110, cy = 110, hd = 0.085f / 2;
    // Schwert (asymmetrisch) + Kopf
    for (int mode = 0; mode < 2; mode++) {
      Item3D m = new Item3D("t", "t");
      if (mode == 0) {
        mask = (x, y) -> (x >= 0 && y >= 0 && x < 16 && y < 16 && sword[y].charAt(x) != '.') ? 0xFF808080 : 0;
        m.build(Identifier.fromNamespaceAndPath("t", "t"), mask, 16, 16);
      } else {
        mask = (x, y) -> x < 32 ? 0xFFFFFFFF : 0; // Basis deckend, Hut leer
        m.testHead(Identifier.fromNamespaceAndPath("t", "h"));
      }
      for (float k : new float[]{1f, -0.35f})
      for (float pitch : new float[]{-0.45f, 0f, 0.22f, 0.5f})
      for (float roll : new float[]{0f, 0.35f})
      for (int deg = 0; deg < 360; deg += 3) {
        float yaw = (float)Math.toRadians(deg);
        java.util.Arrays.fill(cov, false); culled = 0;
        float y0 = cy + 40;
        m.render(SINK, cx, cy, S, yaw, pitch, roll, 1f, 0xFFFFFFFF, 0.5f, 0L, y0, k);
        boolean[] truth = new boolean[N * N];
        if (mode == 0) {
          for (int gy = 0; gy < 16; gy++) for (int gx = 0; gx < 16; gx++) if (sword[gy].charAt(gx) != '.')
            for (int i = 0; i <= 4; i++) for (int j = 0; j <= 4; j++) for (int l = 0; l <= 4; l++) {
              float X = (gx + i / 4f) / 16f - 0.5f, Y = (gy + j / 4f) / 16f - 0.5f, Z = -hd + 2 * hd * l / 4f;
              int px = (int)(cx + S * m.tx(X, Y, Z)), py0 = (int)(cy + S * m.ty(X, Y, Z));
              int py = (int)(y0 + (py0 - y0) * k);
              if (px >= 0 && py >= 0 && px < N && py < N) truth[py * N + px] = true;
            }
        } else {
          float Sh = S * 0.72f;
          for (int i = 0; i <= 24; i++) for (int j = 0; j <= 24; j++) for (int l = 0; l <= 24; l++) {
            float X = i / 24f - 0.5f, Y = j / 24f - 0.5f, Z = l / 24f - 0.5f;
            int px = (int)(cx + Sh * m.tx(X, Y, Z)), py0 = (int)(cy + Sh * m.ty(X, Y, Z));
            int py = (int)(y0 + (py0 - y0) * k);
            if (px >= 0 && py >= 0 && px < N && py < N) truth[py * N + px] = true;
          }
        }
        check(m, mode == 0 ? "sword" : "head", yaw, pitch, roll, k, truth);
        cnt++;
      }
    }
    System.out.println("Spins getestet: " + cnt + ", Fehler: " + fails);
  }
}