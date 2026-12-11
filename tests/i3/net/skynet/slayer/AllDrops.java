package net.skynet.slayer;
import net.minecraft.resources.Identifier;
import java.awt.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;
import com.google.gson.*;
public class AllDrops {
  static BufferedImage tex, out;
  static int OX, OY;
  static final HttpClient H = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build();
  static void raster(float ox, float oy, float e1x, float e1y, float e2x, float e2y, int u0, int v0, int uw, int vh, int tw, int th, int col, boolean t) {
    ox += OX; oy += OY;
    float det = e1x * e2y - e1y * e2x; if (det == 0) return;
    float minx = Math.min(Math.min(ox, ox + e1x), Math.min(ox + e2x, ox + e1x + e2x)), maxx = Math.max(Math.max(ox, ox + e1x), Math.max(ox + e2x, ox + e1x + e2x));
    float miny = Math.min(Math.min(oy, oy + e1y), Math.min(oy + e2y, oy + e1y + e2y)), maxy = Math.max(Math.max(oy, oy + e1y), Math.max(oy + e2y, oy + e1y + e2y));
    for (int y = Math.max(0, (int)miny); y <= Math.min(out.getHeight() - 1, (int)maxy); y++)
      for (int x = Math.max(0, (int)minx); x <= Math.min(out.getWidth() - 1, (int)maxx); x++) {
        float px = x + 0.5f - ox, py = y + 0.5f - oy;
        float s = (px * e2y - py * e2x) / det, q = (e1x * py - e1y * px) / det;
        if (s < 0 || s > 1 || q < 0 || q > 1) continue;
        int c = col;
        float k = ((col >> 16) & 255) / 255f;
        if (t) {
          int u = (int)Math.floor(u0 + s * uw); int v = (int)Math.floor(v0 + q * vh);
          if (uw < 0) u = (int)Math.floor(u0 + s * uw - 1e-4);
          u = Math.max(0, Math.min(tex.getWidth() - 1, u * tex.getWidth() / tw)); v = Math.max(0, Math.min(tex.getHeight() - 1, v * tex.getHeight() / th));
          int p = tex.getRGB(u, v);
          if ((p >>> 24) < 110) continue;
          c = p;
        } else k = 1f;
        int r = (int)(((c >> 16) & 255) * (t ? k : 1)), g = (int)(((c >> 8) & 255) * (t ? k : 1)), b = (int)((c & 255) * (t ? k : 1));
        out.setRGB(x, y, 0xFF000000 | r << 16 | g << 8 | b);
      }
  }
  static byte[] get(String url) {
    try { HttpResponse<byte[]> r = H.send(HttpRequest.newBuilder(URI.create(url)).header("User-Agent", "Mozilla/5.0").build(), HttpResponse.BodyHandlers.ofByteArray()); return r.statusCode() == 200 ? r.body() : null; } catch (Exception e) { return null; }
  }
  static BufferedImage img(byte[] b) { try { return b == null ? null : ImageIO.read(new ByteArrayInputStream(b)); } catch (Exception e) { return null; } }
  static java.util.List<String> ids(SlayerType.DropInfo d) {
    try { return d.coflIds(); } catch (Throwable e) {
      java.util.List<String> l = new ArrayList<>(); if (d.fixedId() != null && !d.fixedId().equals("RUNE") && !d.fixedId().equals("ENCHANTED_BOOK")) l.add(d.fixedId());
      l.add(d.name().toUpperCase(Locale.ROOT).replace("'", "").replaceAll("[^A-Z0-9]+", "_").replaceAll("^_|_$", "")); return l; }
  }
  static final Set<String> PH = Set.of("994376227dac7b5a257df63c5f5bea3d22bc2e32df9b7d203c4a9d1c07f6721d");
  static boolean ph(byte[] b) { try { byte[] d = java.security.MessageDigest.getInstance("SHA-256").digest(b); StringBuilder sb = new StringBuilder(); for (byte x : d) sb.append(String.format("%02x", x & 255)); return PH.contains(sb.toString()); } catch (Exception e) { return false; } }
  static String webSrc; 
  static BufferedImage web(SlayerType.DropInfo d) {
    java.util.List<String> l = new ArrayList<>(ids(d)); String w = SlayerType.DropInfo.wikiUrl(d.name()); if (!l.contains(w)) l.add(w);
    for (String id : l) { boolean wiki = id.startsWith("https://"); byte[] b = get(wiki ? id : "https://sky.coflnet.com/static/icon/" + id); if (b == null || (!wiki && ph(b))) continue; BufferedImage im = img(b); if (im != null) { webSrc = (wiki ? "wiki " : "cofl ") + im.getWidth() + "x" + im.getHeight(); return im; } }
    return null;
  }
  static Map<String, String> SB = new HashMap<>();
  static ZipFile JAR;
  static BufferedImage vanilla(String item) throws Exception {
    String p = item.replace("minecraft:", "");
    for (String d : new String[]{"item/", "block/"}) { ZipEntry e = JAR.getEntry("assets/minecraft/textures/" + d + p + ".png"); if (e != null) return ImageIO.read(JAR.getInputStream(e)); }
    return null;
  }
  public static void main(String[] a) throws Exception {
    JAR = new ZipFile(a[0]);
    JsonObject cfg = JsonParser.parseString(new String(java.nio.file.Files.readAllBytes(new File(a[1]).toPath()), "UTF-8")).getAsJsonObject();
    JsonObject looks = null;
    for (Map.Entry<String, JsonElement> e : cfg.entrySet()) if (e.getValue().isJsonObject() && e.getValue().getAsJsonObject().has("shredded sinew")) looks = e.getValue().getAsJsonObject();
    for (JsonElement e : JsonParser.parseString(new String(java.nio.file.Files.readAllBytes(new File(a[3]).toPath()), "UTF-8")).getAsJsonObject().getAsJsonArray("items")) {
      JsonObject o = e.getAsJsonObject(); if (o.has("skin") && o.has("name")) { JsonElement sv = o.get("skin"); String v = sv.isJsonObject() ? sv.getAsJsonObject().get("value").getAsString() : sv.getAsString(); SB.put(o.get("name").getAsString().replaceAll("\u00a7.", "").toLowerCase(Locale.ROOT), v); } }
    java.lang.reflect.Field fh = Item3D.class.getDeclaredField("SKIN_H"); fh.setAccessible(true);
    @SuppressWarnings("unchecked") Map<Identifier, Integer> skinH = (Map<Identifier, Integer>)fh.get(null);
    java.util.List<String[]> rows = new ArrayList<>();
    java.util.List<BufferedImage> texs = new ArrayList<>();
    java.util.List<Boolean> heads = new ArrayList<>();
    Set<String> seen = new HashSet<>();
    for (SlayerType t : SlayerType.values()) for (SlayerType.DropInfo d : t.allDrops()) {
      if (!seen.add(d.name())) continue;
      JsonObject lk = looks == null ? null : (JsonObject)looks.get(d.name().toLowerCase(Locale.ROOT));
      String src = "?"; BufferedImage im = null; boolean head = false;
      if (lk != null && lk.has("skin") && !lk.get("skin").getAsString().isEmpty()) {
        String json = new String(Base64.getDecoder().decode(lk.get("skin").getAsString()), "UTF-8");
        Matcher m = Pattern.compile("\"url\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
        if (m.find()) { im = img(get(m.group(1).replace("http://", "https://"))); head = true; src = "head " + (im == null ? "-" : im.getWidth() + "x" + im.getHeight()); }
      } else if (lk != null) {
        String model = lk.has("model") ? lk.get("model").getAsString() : "";
        if (!model.isEmpty() && !model.startsWith("minecraft:")) {
          im = web(d); if (im != null) src = webSrc + " (model)";
        }
        if (im == null) { im = vanilla(lk.get("item").getAsString()); src = "vanilla " + lk.get("item").getAsString().replace("minecraft:", ""); }
      } else {
        String sk = SB.get(d.name().toLowerCase(Locale.ROOT));
        if (sk != null) { String json = new String(Base64.getDecoder().decode(sk), "UTF-8"); Matcher m = Pattern.compile("\"url\"\\s*:\\s*\"([^\"]+)\"").matcher(json); if (m.find()) { im = img(get(m.group(1).replace("http://", "https://"))); head = true; src = "sb-head " + (im == null ? "-" : im.getWidth() + "x" + im.getHeight()); } }
        if (im == null) { im = web(d); if (im != null) src = webSrc; }
      }
      rows.add(new String[]{t.name().substring(0, 3) + " " + d.name(), src});
      texs.add(im); heads.add(head);
    }
    int cols = 6, cw = 200, chh = 130;
    out = new BufferedImage(cols * cw, ((rows.size() + cols - 1) / cols) * chh, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = out.createGraphics(); g.setColor(new Color(0x2B2F38)); g.fillRect(0, 0, out.getWidth(), out.getHeight());
    Item3D.Sink sink = new Item3D.Sink() {
      public void fill(float ox, float oy, float e1x, float e1y, float e2x, float e2y, int c) { raster(ox, oy, e1x, e1y, e2x, e2y, 0, 0, 1, 1, 1, 1, c, false); }
      public void tex(Identifier id, float ox, float oy, float e1x, float e1y, float e2x, float e2y, int u0, int v0, int uw, int vh, int tw, int th, int c) { raster(ox, oy, e1x, e1y, e2x, e2y, u0, v0, uw, vh, tw, th, c, true); }
    };
    for (int i = 0; i < rows.size(); i++) {
      int bx = (i % cols) * cw, by = (i / cols) * chh;
      tex = texs.get(i);
      g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.PLAIN, 10));
      g.drawString(rows.get(i)[0], bx + 4, by + 11); g.setColor(Color.LIGHT_GRAY); g.drawString(rows.get(i)[1], bx + 4, by + 23);
      if (tex == null) { g.setColor(Color.RED); g.drawString("NO TEXTURE", bx + 60, by + 70); continue; }
      Item3D m = new Item3D("t", "t");
      Identifier id = Identifier.fromNamespaceAndPath("t", "h" + i);
      if (heads.get(i)) { skinH.put(id, tex.getHeight() >= 64 ? 64 : 32); m.testHead(id); }
      else { final BufferedImage T = tex; if (!m.build(id, (x, y) -> T.getRGB(x, y), T.getWidth(), T.getHeight())) { g.setColor(Color.RED); g.drawString("BUILD FAIL", bx + 60, by + 70); continue; } }
      for (int k = 0; k < 2; k++) { OX = bx + 50 + k * 95; OY = by + 78; m.render(sink, 0, 0, 70, (float)Math.toRadians(k == 0 ? 20 : 145), -0.3f, 0f, 1f, 0xFFFFFFFF, 0f, 0L, 0f, 1f); }
      g.drawImage(tex, bx + 180, by + 112, 16, 16, null);
    }
    ImageIO.write(out, "png", new File(a[2]));
    System.out.println("items: " + rows.size());
  }
}