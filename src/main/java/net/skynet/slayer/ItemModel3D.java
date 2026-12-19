package net.skynet.slayer;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Liest das echte Item-Modell (items/*.json → models/*.json samt Eltern) so, wie Minecraft es zeichnet:
 * entweder flache Ebenen (layer0 …) oder Quader mit Textur je Seite. Ohne Minecraft-Klassen, damit es offline testbar ist.
 */
final class ItemModel3D {
   /** Dateizugriff: Namespace + Pfad (mit Endung) → JSON-Text, null wenn nicht da. */
   interface Files {
      String read(String ns, String path);
   }

   /** Flache Ebene: Textur „ns:pfad“ und Farbe (-1 = keine). */
   record Layer(String tex, int tint) {
   }

   /**
    * Seite eines Quaders im Bildschirmraum (x rechts, y unten, z zum Betrachter, Mitte = 0):
    * Ursprung o gehört zu (u0, v0), e1 läuft entlang u, e2 entlang v. UV in 0..16.
    */
   static final class Face {
      final float[] o = new float[3];
      final float[] e1 = new float[3];
      final float[] e2 = new float[3];
      float u0, v0, uw, vh;
      String tex;
      int tint = -1;
   }

   final List<Layer> layers = new ArrayList<>();
   final List<Face> faces = new ArrayList<>();
   /** Spezial-Renderer (Köpfe, Truhen, Schild …): hat kein JSON-Modell. */
   boolean special;

   private final Files files;
   private final int dye;

   private ItemModel3D(Files files, int dye) {
      this.files = files;
      this.dye = dye;
   }

   /** @param dye Farbe aus DYED_COLOR oder -1 */
   static ItemModel3D load(Files files, String ns, String path, int dye) {
      ItemModel3D m = new ItemModel3D(files, dye);
      String s = files.read(ns, "items/" + path + ".json");
      if (s == null) {
         return null;
      }
      JsonObject root = JsonParser.parseString(s).getAsJsonObject();
      m.item(root.get("model"));
      if (!m.faces.isEmpty()) {
         m.fit();
      }
      return m.layers.isEmpty() && m.faces.isEmpty() && !m.special ? null : m;
   }

   private static String str(JsonObject o, String k) {
      return o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : "";
   }

   /** Ruhezustand des Items: bei Bedingungen der „nicht benutzt“-Zweig. */
   private void item(JsonElement e) {
      if (e == null || !e.isJsonObject()) {
         return;
      }
      JsonObject o = e.getAsJsonObject();
      switch (str(o, "type").replace("minecraft:", "")) {
         case "model" -> this.model(str(o, "model"), o.getAsJsonArray("tints"));
         case "composite" -> {
            for (JsonElement x : o.getAsJsonArray("models")) {
               this.item(x);
            }
         }
         case "condition" -> this.item(o.get("on_false"));
         case "select" -> {
            if (o.has("fallback")) {
               this.item(o.get("fallback"));
            } else if (!o.getAsJsonArray("cases").isEmpty()) {
               this.item(o.getAsJsonArray("cases").get(0).getAsJsonObject().get("model"));
            }
         }
         case "range_dispatch" -> {
            if (o.has("fallback")) {
               this.item(o.get("fallback"));
            } else if (!o.getAsJsonArray("entries").isEmpty()) {
               this.item(o.getAsJsonArray("entries").get(0).getAsJsonObject().get("model"));
            }
         }
         case "special" -> this.special = true;
         default -> {
         }
      }
   }

   private int tint(JsonArray tints, int i) {
      if (tints == null || i < 0 || i >= tints.size()) {
         return -1;
      }
      JsonObject t = tints.get(i).getAsJsonObject();
      String type = str(t, "type").replace("minecraft:", "");
      if (type.equals("dye") && this.dye != -1) {
         return this.dye | 0xFF000000;
      }
      JsonElement v = t.has("value") ? t.get("value") : t.get("default");
      if (v == null) {
         return -1;
      }
      if (v.isJsonArray()) {
         JsonArray a = v.getAsJsonArray();
         int r = Math.round(a.get(0).getAsFloat() * 255.0F), g = Math.round(a.get(1).getAsFloat() * 255.0F), b = Math.round(a.get(2).getAsFloat() * 255.0F);
         return 0xFF000000 | r << 16 | g << 8 | b;
      }
      return v.getAsInt() | 0xFF000000;
   }

   private void model(String id, JsonArray tints) {
      Map<String, String> tex = new HashMap<>();
      JsonArray elements = null;
      float guiYaw = Float.NaN;
      for (int depth = 0; depth < 12 && !id.isEmpty(); depth++) {
         int c = id.indexOf(':');
         String ns = c < 0 ? "minecraft" : id.substring(0, c);
         String path = id.substring(c + 1);
         String s = path.startsWith("builtin/") ? null : this.files.read(ns, "models/" + path + ".json");
         if (s == null) {
            break;
         }
         JsonObject o = JsonParser.parseString(s).getAsJsonObject();
         if (o.has("textures")) {
            for (Map.Entry<String, JsonElement> t : o.getAsJsonObject("textures").entrySet()) {
               String v = t.getValue().isJsonObject() ? str(t.getValue().getAsJsonObject(), "sprite") : t.getValue().getAsString();
               tex.putIfAbsent(t.getKey(), v);
            }
         }
         if (elements == null && o.has("elements")) {
            elements = o.getAsJsonArray("elements");
         }
         if (Float.isNaN(guiYaw) && o.has("display") && o.getAsJsonObject("display").has("gui")) {
            JsonObject gui = o.getAsJsonObject("display").getAsJsonObject("gui");
            guiYaw = gui.has("rotation") ? gui.getAsJsonArray("rotation").get(1).getAsFloat() : 0.0F;
         }
         id = str(o, "parent");
      }
      if (elements == null) {
         for (int i = 0; tex.containsKey("layer" + i); i++) {
            this.layers.add(new Layer(resolve(tex, "#layer" + i), this.tint(tints, i)));
         }
         return;
      }
      // Im Inventar (GUI-Drehung ~225°) zeigt das Modell seine Nordseite nach vorne
      float gy = Float.isNaN(guiYaw) ? 0.0F : ((guiYaw % 360.0F) + 360.0F) % 360.0F;
      boolean north = gy > 90.0F && gy < 270.0F;
      for (JsonElement e : elements) {
         this.element(e.getAsJsonObject(), tex, tints, north);
      }
   }

   private static String resolve(Map<String, String> tex, String ref) {
      for (int i = 0; i < 10 && ref != null && ref.startsWith("#"); i++) {
         ref = tex.get(ref.substring(1));
      }
      return ref == null || ref.startsWith("#") ? null : ref;
   }

   private static float[] vec(JsonArray a) {
      float[] v = new float[a.size()];
      for (int i = 0; i < v.length; i++) {
         v[i] = a.get(i).getAsFloat();
      }
      return v;
   }

   private void element(JsonObject o, Map<String, String> tex, JsonArray tints, boolean north) {
      float[] a = vec(o.getAsJsonArray("from"));
      float[] b = vec(o.getAsJsonArray("to"));
      Matrix4f rot = null;
      if (o.has("rotation")) {
         JsonObject r = o.getAsJsonObject("rotation");
         float[] p = r.has("origin") ? vec(r.getAsJsonArray("origin")) : new float[]{8.0F, 8.0F, 8.0F};
         rot = new Matrix4f().translate(p[0], p[1], p[2]);
         if (r.has("axis")) {
            String ax = str(r, "axis");
            float an = (float)Math.toRadians(r.get("angle").getAsFloat());
            rot.rotate(an, ax.equals("x") ? 1.0F : 0.0F, ax.equals("y") ? 1.0F : 0.0F, ax.equals("z") ? 1.0F : 0.0F);
            if (r.has("rescale") && r.get("rescale").getAsBoolean()) {
               float k = 1.0F / (float)Math.cos(an);
               rot.scale(ax.equals("x") ? 1.0F : k, ax.equals("y") ? 1.0F : k, ax.equals("z") ? 1.0F : k);
            }
         } else {
            rot.rotateZYX(rad(r, "z"), rad(r, "y"), rad(r, "x"));
         }
         rot.translate(-p[0], -p[1], -p[2]);
      }
      for (Map.Entry<String, JsonElement> fe : o.getAsJsonObject("faces").entrySet()) {
         JsonObject f = fe.getValue().getAsJsonObject();
         // Ecken von außen gesehen: oben links, unten links, unten rechts, oben rechts (wie FaceInfo)
         float[][] v;
         float[] uv;
         switch (fe.getKey()) {
            case "up" -> {
               v = new float[][]{{a[0], b[1], a[2]}, {a[0], b[1], b[2]}, {b[0], b[1], b[2]}, {b[0], b[1], a[2]}};
               uv = new float[]{a[0], a[2], b[0], b[2]};
            }
            case "down" -> {
               v = new float[][]{{a[0], a[1], b[2]}, {a[0], a[1], a[2]}, {b[0], a[1], a[2]}, {b[0], a[1], b[2]}};
               uv = new float[]{a[0], 16.0F - b[2], b[0], 16.0F - a[2]};
            }
            case "north" -> {
               v = new float[][]{{b[0], b[1], a[2]}, {b[0], a[1], a[2]}, {a[0], a[1], a[2]}, {a[0], b[1], a[2]}};
               uv = new float[]{16.0F - b[0], 16.0F - b[1], 16.0F - a[0], 16.0F - a[1]};
            }
            case "south" -> {
               v = new float[][]{{a[0], b[1], b[2]}, {a[0], a[1], b[2]}, {b[0], a[1], b[2]}, {b[0], b[1], b[2]}};
               uv = new float[]{a[0], 16.0F - b[1], b[0], 16.0F - a[1]};
            }
            case "west" -> {
               v = new float[][]{{a[0], b[1], a[2]}, {a[0], a[1], a[2]}, {a[0], a[1], b[2]}, {a[0], b[1], b[2]}};
               uv = new float[]{a[2], 16.0F - b[1], b[2], 16.0F - a[1]};
            }
            default -> {
               v = new float[][]{{b[0], b[1], b[2]}, {b[0], a[1], b[2]}, {b[0], a[1], a[2]}, {b[0], b[1], a[2]}};
               uv = new float[]{16.0F - b[2], 16.0F - b[1], 16.0F - a[2], 16.0F - a[1]};
            }
         }
         if (f.has("uv")) {
            uv = vec(f.getAsJsonArray("uv"));
         }
         for (float[] p : v) {
            if (rot != null) {
               Vector3f q = rot.transformPosition(new Vector3f(p[0], p[1], p[2]));
               p[0] = q.x;
               p[1] = q.y;
               p[2] = q.z;
            }
            // Modell (y oben, Süden = +z vorne) → Bildschirm (y unten); Nordansicht = 180° gedreht
            p[0] = (p[0] - 8.0F) / 16.0F * (north ? -1.0F : 1.0F);
            p[1] = -(p[1] - 8.0F) / 16.0F;
            p[2] = (p[2] - 8.0F) / 16.0F * (north ? -1.0F : 1.0F);
         }
         int q = f.has("rotation") ? (f.get("rotation").getAsInt() / 90 % 4 + 4) % 4 : 0;
         float[] o0 = v[(4 - q) % 4];
         float[] pu = v[(7 - q) % 4];
         float[] pv = v[(5 - q) % 4];
         Face out = new Face();
         for (int i = 0; i < 3; i++) {
            out.o[i] = o0[i];
            out.e1[i] = pu[i] - o0[i];
            out.e2[i] = pv[i] - o0[i];
         }
         out.u0 = uv[0];
         out.v0 = uv[1];
         out.uw = uv[2] - uv[0];
         out.vh = uv[3] - uv[1];
         out.tex = resolve(tex, str(f, "texture").startsWith("#") ? str(f, "texture") : "#" + str(f, "texture"));
         out.tint = f.has("tintindex") ? this.tint(tints, f.get("tintindex").getAsInt()) : -1;
         if (out.tex != null && Math.abs(out.uw) > 0.001F && Math.abs(out.vh) > 0.001F) {
            this.faces.add(out);
         }
      }
   }

   private static float rad(JsonObject r, String k) {
      return r.has(k) ? (float)Math.toRadians(r.get(k).getAsFloat()) : 0.0F;
   }

   /** Mitte auf 0 und so groß, dass es beim Drehen den gleichen Platz füllt wie ein Kopf. */
   private void fit() {
      float[] lo = {9.0F, 9.0F, 9.0F};
      float[] hi = {-9.0F, -9.0F, -9.0F};
      for (Face f : this.faces) {
         for (int i = 0; i < 3; i++) {
            for (int k = 0; k < 4; k++) {
               float p = f.o[i] + ((k & 1) != 0 ? f.e1[i] : 0.0F) + ((k & 2) != 0 ? f.e2[i] : 0.0F);
               lo[i] = Math.min(lo[i], p);
               hi[i] = Math.max(hi[i], p);
            }
         }
      }
      float dx = hi[0] - lo[0], dy = hi[1] - lo[1], dz = hi[2] - lo[2];
      float k = Math.min(1.146F / Math.max(0.01F, (float)Math.sqrt(dx * dx + dz * dz)), 1.0F / Math.max(0.01F, dy));
      for (Face f : this.faces) {
         for (int i = 0; i < 3; i++) {
            f.o[i] = (f.o[i] - (lo[i] + hi[i]) / 2.0F) * k;
            f.e1[i] *= k;
            f.e2[i] *= k;
         }
      }
   }
}
