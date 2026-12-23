package net.skynet.slayer;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ResolvableProfile;
import net.skynet.common.ItemData;
import net.skynet.common.LocalIcons;
import net.skynet.common.SbItems;
import net.skynet.common.WebIcons;
import org.joml.Matrix3x2f;

/**
 * Echtes 3D-Item für den Reveal: Pixel der Item-Textur werden extrudiert (Vorder-/Rückseite als affine Textur,
 * Seitenwände je Pixelkante), Köpfe als Skin-Würfel mit Hut-Ebene. Orthografisch, Painter-Sortierung, Licht + Randlicht.
 */
final class Item3D {
   private static final Map<String, Item3D> CACHE = new HashMap<>();
   private static final Map<String, Identifier> SKINS = new HashMap<>();
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8L)).followRedirects(HttpClient.Redirect.NORMAL).build();
   private static final Pattern URL = Pattern.compile("\"url\"\\s*:\\s*\"([^\"]+)\"");
   private static final Matrix3x2f AFF = new Matrix3x2f();
   private static final float DEPTH = 0.085F;
   private static final float LX = -0.42F;
   private static final float LY = -0.62F;
   private static final float LZ = 0.66F;

   private final String id;
   private final String name;
   private long nextTry;
   private final long born = System.currentTimeMillis();
   private int tries;
   private volatile boolean ready;
   private volatile boolean dead;
   /** Seit wann nur das Vanilla-Grunditem steht, weil das richtige Bild noch lädt; 0 = fertig */
   private long interim;
   // Extrusion
   private Identifier tex;
   private int texW;
   private int texH;
   private int rw;
   private int rh;
   private float sx = 1.0F;
   private float sy = 1.0F;
   private float[] qa = new float[0];
   private float[] qb0 = new float[0];
   private float[] qb1 = new float[0];
   private int[] qd = new int[0];
   private int[] qc = new int[0];
   int nq;
   private int tint = -1;
   private boolean foil;
   // Kopf
   private volatile Identifier skin;
   private static final Map<Identifier, Integer> SKIN_H = new HashMap<>();
   private boolean head;
   private String skinUrl;
   private volatile boolean loading;
   private boolean web;
   // Animation: Körper je Schritt und dessen Ende in ms
   private Item3D[] frames;
   private int[] frameEnd;
   // Quader-Modell
   private ItemModel3D.Face[] box;
   private final Map<String, BoxTex> boxTex = new HashMap<>();
   private static final Map<String, String> SKULLS = Map.of(
      "skeleton_skull", "skeleton/skeleton", "wither_skeleton_skull", "skeleton/wither_skeleton", "zombie_head", "zombie/zombie", "creeper_head", "creeper/creeper"
   );
   /** Skins ohne Hut-Ebene (Vanilla blendet sie bei alten, komplett deckenden Skins aus). */
   private static final Set<Identifier> NO_HAT = new HashSet<>();

   record BoxTex(Identifier id, int frames) {
   }
   // Puffer
   private float[] sortZ = new float[0];
   private Integer[] order = new Integer[0];
   private final float[] R = new float[9];

   Item3D(String id, String name) {
      this.id = id;
      this.name = name;
   }

   static Item3D of(String id, String name) {
      String key = (id == null ? "" : id) + "|" + (name == null ? "" : name);
      Item3D m = CACHE.get(key);
      if (m == null) {
         m = new Item3D(id, name);
         CACHE.put(key, m);
      }

      m.tryLoad();
      return m;
   }

   boolean ready() {
      return this.ready;
   }

   // ------------------------------------------------------------------ Laden

   private void tryLoad() {
      if (this.ready && this.interim == 0L || this.dead) {
         return;
      }

      long now = System.currentTimeMillis();
      if (now < this.nextTry) {
         return;
      }

      this.nextTry = now + 400L;
      if (this.interim != 0L) {
         int w = this.fromWeb(false);
         if (w > 0) {
            this.box = null;
            this.frames = null;
            this.foil = false;
         }
         if (w != 0 || now - this.interim > 60000L) {
            this.interim = 0L;
         }
         return;
      }

      if (++this.tries > 40) {
         this.dead = true;
         return;
      }

      try {
         if (this.head) {
            if (this.skin != null) {
               this.ready = true;
            } else if (!this.loading) {
               this.loadSkin(this.skinUrl); // letzter Versuch fehlgeschlagen (Netz): nochmal
            }

            return;
         }

         // Gleiche Reihenfolge wie das flache Icon (common.ItemTex.draw): Original-Modell im Jar, eigenes Bild, Item-Daten, Web
         ItemStack pk = SbItems.pack(this.name, this.id);
         if (pk != null && this.fromStack(pk)) {
            return;
         }

         LocalIcons.Tex lt = this.name == null ? null : LocalIcons.SLAYER.get(this.name);
         if (lt != null && this.fromDynamic(lt.id())) {
            return;
         }

         ItemStack st = ItemTex.stack(this.id, this.name);
         if (st == null && !ItemData.loaded() && now - this.born < 5000L) {
            return; // Item-Daten laden noch: kein flaches Web-Bild festschreiben
         }

         if (st != null && st.is(Items.PLAYER_HEAD)) {
            String url = skinUrl(st);
            if (url != null) {
               this.head = true;
               this.skinUrl = url;
               this.loadSkin(url);
               return;
            }
         }

         // Wie beim flachen Icon: ist das echte Aussehen nicht bekannt, zählt das Bild aus dem Web statt des Vanilla-Grunditems
         boolean late = false;
         if (ItemTex.I.webFirst(this.id, this.name, st, 64) || ItemTex.I.modelMissing(this.id, this.name)) {
            int w = this.fromWeb(now - this.born < 5000L);
            if (w > 0 || w == 0 && now - this.born < 5000L) {
               return; // fertig, oder Bild lädt noch (danach vorerst Vanilla)
            }
            late = w == 0;
         }

         if (st != null && !st.is(Items.PAPER) && !st.is(Items.PLAYER_HEAD) && this.fromStack(st)) {
            this.interim = late ? now : 0L;
            return;
         }

         if (this.fromWeb(false) < 0) {
            this.dead = true;
         }
      } catch (Throwable e) {
         System.err.println("[SkyNet] 3D item " + this.name + ": " + e);
         this.dead = true;
      }
   }

   /** Bild aus dem Web extrudieren. 1 = gebaut, 0 = lädt noch, -1 = gibt es nicht. inOrder: auf das bessere (frühere) Bild warten. */
   private int fromWeb(boolean inOrder) {
      boolean pending = false;
      for (String img : ItemTex.I.images(this.id, this.name)) {
         WebIcons.Tex wt = WebIcons.get(img);
         if (wt != null) {
            if (this.fromDynamic(wt.id())) {
               return 1;
            }
         } else if (!WebIcons.failed(img)) {
            pending = true;
            if (inOrder) {
               return 0;
            }
         }
      }

      return pending ? 0 : -1;
   }

   /** Für Tests: woraus das 3D-Item gebaut ist. */
   String mode() {
      return !this.ready ? (this.dead ? "dead" : "loading") : this.head ? "head" : this.box != null ? "model" : this.web ? "image" : "item";
   }

   private static String readText(String ns, String path) {
      Optional<Resource> r = Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath(ns, path));
      if (r.isEmpty()) {
         return null;
      }

      try (InputStream in = r.get().open()) {
         return new String(in.readAllBytes(), StandardCharsets.UTF_8);
      } catch (Exception e) {
         return null;
      }
   }

   private static Identifier texId(String tex) {
      Identifier t = Identifier.parse(tex);
      return Identifier.fromNamespaceAndPath(t.getNamespace(), "textures/" + t.getPath() + ".png");
   }

   private static NativeImage readImage(Identifier tid) {
      Optional<Resource> r = Minecraft.getInstance().getResourceManager().getResource(tid);
      if (r.isEmpty()) {
         return null;
      }

      try (InputStream in = r.get().open()) {
         return NativeImage.read(in);
      } catch (Exception e) {
         return null;
      }
   }

   private static boolean animated(Identifier tid) {
      return Minecraft.getInstance().getResourceManager().getResource(tid.withSuffix(".mcmeta")).isPresent();
   }

   /** Baut das Item aus seinem echten Modell: Kopf-Würfel, Quader-Modell oder extrudierte Ebenen. */
   private boolean fromStack(ItemStack st) {
      Identifier mdl = st.get(DataComponents.ITEM_MODEL);
      if (mdl == null) {
         mdl = BuiltInRegistries.ITEM.getKey(st.getItem());
      }

      String ns = mdl.getNamespace();
      String path = mdl.getPath();
      // Köpfe: mitgelieferte Original-Skins (skynet:head_x) und Vanilla-Schädel
      Identifier sk = ns.equals("skynet") && path.startsWith("head_")
         ? Identifier.fromNamespaceAndPath("skynet", "textures/item/head/" + path.substring(5) + ".png")
         : ns.equals("minecraft") && SKULLS.containsKey(path)
            ? Identifier.fromNamespaceAndPath("minecraft", "textures/entity/" + SKULLS.get(path) + ".png")
            : null;
      if (sk != null) {
         NativeImage img = readImage(sk);
         if (img != null) {
            this.skin = registerSkin(img, sk.getPath().replaceAll("[^a-z0-9_]", "_"));
            this.head = true;
            this.ready = true;
            return true;
         }
      }

      DyedItemColor dc = st.get(DataComponents.DYED_COLOR);
      ItemModel3D m = ItemModel3D.load(Item3D::readText, ns, path, dc != null ? 0xFF000000 | dc.rgb() : -1);
      if (m == null || m.special) {
         return false;
      }

      this.foil = st.hasFoil();
      if (!m.faces.isEmpty()) {
         for (ItemModel3D.Face f : m.faces) {
            if (!this.boxTex.containsKey(f.tex)) {
               Identifier tid = texId(f.tex);
               try (NativeImage img = readImage(tid)) {
                  if (img == null) {
                     return false;
                  }
                  this.boxTex.put(f.tex, new BoxTex(tid, animated(tid) ? Math.max(1, img.getHeight() / img.getWidth()) : 1));
               }
            }
         }
         this.setBox(m.faces);
         return true;
      }

      // Animierte Textur: je Einzelbild ein eigener Körper, weil sich auch der Umriss ändert
      int[][] anim = null;
      for (ItemModel3D.Layer l : m.layers) {
         if (anim == null && l.tex() != null) {
            anim = animation(texId(l.tex()));
         }
      }
      if (anim == null) {
         return this.fromLayers(m.layers, ns + "_" + path, 0);
      }

      Map<Integer, Item3D> byIndex = new HashMap<>();
      Item3D[] fr = new Item3D[anim.length];
      int[] end = new int[anim.length];
      int sum = 0;
      for (int i = 0; i < fr.length; i++) {
         int ix = anim[i][0];
         Item3D f = byIndex.get(ix);
         if (f == null) {
            f = new Item3D(this.id, this.name);
            f.foil = this.foil;
            if (!f.fromLayers(m.layers, ns + "_" + path, ix)) {
               return false;
            }
            byIndex.put(ix, f);
         }
         fr[i] = f;
         sum += anim[i][1] * 50;
         end[i] = sum;
      }
      this.frames = fr;
      this.frameEnd = end;
      this.ready = true;
      return true;
   }

   /** Bildfolge aus der .mcmeta: {Index, Dauer in Ticks} je Schritt, null wenn nicht animiert. */
   private static int[][] animation(Identifier tid) {
      String meta = readText(tid.getNamespace(), tid.getPath() + ".mcmeta");
      if (meta == null) {
         return null;
      }

      JsonObject o = JsonParser.parseString(meta).getAsJsonObject().getAsJsonObject("animation");
      if (o == null) {
         return null;
      }

      int time = o.has("frametime") ? Math.max(1, o.get("frametime").getAsInt()) : 1;
      int n;
      try (NativeImage img = readImage(tid)) {
         if (img == null) {
            return null;
         }
         n = Math.max(1, img.getHeight() / img.getWidth());
      }

      List<int[]> l = new ArrayList<>();
      if (o.has("frames")) {
         for (JsonElement e : o.getAsJsonArray("frames")) {
            JsonObject f = e.isJsonObject() ? e.getAsJsonObject() : null;
            int ix = f == null ? e.getAsInt() : f.get("index").getAsInt();
            if (ix >= 0 && ix < n) {
               l.add(new int[]{ix, f != null && f.has("time") ? Math.max(1, f.get("time").getAsInt()) : time});
            }
         }
      } else {
         for (int i = 0; i < n; i++) {
            l.add(new int[]{i, time});
         }
      }
      return l.size() < 2 ? null : l.toArray(new int[0][]);
   }

   private void setBox(List<ItemModel3D.Face> faces) {
      this.box = faces.toArray(new ItemModel3D.Face[0]);
      this.sortZ = new float[this.box.length];
      this.order = new Integer[this.box.length];
      this.ready = true;
   }

   /** Ebenen (mit Farben) zu einem Bild zusammenlegen und extrudieren; frame = Einzelbild animierter Texturen. */
   private boolean fromLayers(List<ItemModel3D.Layer> layers, String key, int frame) {
      List<NativeImage> imgs = new ArrayList<>();
      try {
         int[] hs = new int[layers.size()];
         int[] off = new int[hs.length];
         int w = 1;
         int h = 1;
         for (int i = 0; i < hs.length; i++) {
            Identifier tid = layers.get(i).tex() == null ? null : texId(layers.get(i).tex());
            NativeImage img = tid == null ? null : readImage(tid);
            if (img == null) {
               return false;
            }
            imgs.add(img);
            hs[i] = animated(tid) ? Math.min(img.getWidth(), img.getHeight()) : img.getHeight();
            off[i] = frame % Math.max(1, img.getHeight() / hs[i]) * hs[i];
            w = Math.max(w, img.getWidth());
            h = Math.max(h, hs[i]);
         }

         NativeImage out = new NativeImage(w, h, true);
         for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
               int c = 0;
               for (int i = 0; i < hs.length; i++) {
                  NativeImage img = imgs.get(i);
                  int p = img.getPixel(x * img.getWidth() / w, off[i] + y * hs[i] / h);
                  c = over(c, layers.get(i).tint() == -1 ? p : mulc(p, layers.get(i).tint()));
               }
               out.setPixel(x, y, c);
            }
         }

         Identifier id = Identifier.fromNamespaceAndPath("skynet", "item3d/" + key.replaceAll("[^a-z0-9_]", "_") + "_" + Integer.toHexString(layers.hashCode()) + "_" + frame);
         Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "skynet item3d", out));
         return this.build(id, out::getPixel, w, h);
      } finally {
         imgs.forEach(NativeImage::close);
      }
   }

   private static int over(int dst, int src) {
      int sa = src >>> 24;
      int da = dst >>> 24;
      if (sa == 255 || da == 0) {
         return src;
      }
      if (sa == 0) {
         return dst;
      }
      float a = sa / 255.0F;
      int oa = Math.min(255, Math.round(sa + da * (1.0F - a)));
      return mixc(dst, src, (float)sa / oa) & 0x00FFFFFF | oa << 24;
   }

   private boolean fromDynamic(Identifier tid) {
      AbstractTexture at = Minecraft.getInstance().getTextureManager().getTexture(tid);
      if (at instanceof DynamicTexture dt && dt.getPixels() != null) {
         NativeImage img = dt.getPixels();
         this.web = true;
         return this.build(tid, img::getPixel, img.getWidth(), img.getHeight());
      }

      return false;
   }

   /** Baut die Seitenwände aus dem Alphakanal (max. 64×64-Raster, gleichfarbige Kanten zusammengefasst). */
   boolean build(Identifier tid, java.util.function.IntBinaryOperator img, int w, int h) {
      int fh = Math.min(w, h);
      int fw = w;
      if (fw <= 0 || fh <= 0) {
         return false;
      }

      int nx = Math.min(64, fw);
      int ny = Math.min(64, fh);
      boolean[] solid = new boolean[nx * ny];
      int[] col = new int[nx * ny];
      int count = 0;

      for (int y = 0; y < ny; y++) {
         for (int x = 0; x < nx; x++) {
            int px = img.applyAsInt(Math.min(fw - 1, (int)((x + 0.5F) * fw / nx)), Math.min(fh - 1, (int)((y + 0.5F) * fh / ny)));
            boolean s = px >>> 24 >= 110;
            solid[y * nx + x] = s;
            col[y * nx + x] = px | 0xFF000000;
            if (s) {
               count++;
            }
         }
      }

      if (count < 4) {
         return false;
      }

      int cap = 64;
      float[] a = new float[cap];
      float[] b0 = new float[cap];
      float[] b1 = new float[cap];
      int[] d = new int[cap];
      int[] c = new int[cap];
      int n = 0;

      // dir 0: Normale -x, 1: +x, 2: -y (oben), 3: +y (unten)
      for (int dir = 0; dir < 4; dir++) {
         boolean vert = dir < 2;
         int outer = vert ? nx + 1 : ny + 1;
         int inner = vert ? ny : nx;

         for (int o = 0; o < outer; o++) {
            int runStart = -1;
            int runCol = 0;

            for (int i = 0; i <= inner; i++) {
               boolean face = false;
               int fc = 0;
               if (i < inner) {
                  int x0 = vert ? o - 1 : i;
                  int y0 = vert ? i : o - 1;
                  int x1 = vert ? o : i;
                  int y1 = vert ? i : o;
                  boolean s0 = x0 >= 0 && y0 >= 0 && solid[y0 * nx + x0];
                  boolean s1 = x1 < nx && y1 < ny && solid[y1 * nx + x1];
                  if ((dir == 0 || dir == 2) && s1 && !s0) {
                     face = true;
                     fc = col[y1 * nx + x1];
                  } else if ((dir == 1 || dir == 3) && s0 && !s1) {
                     face = true;
                     fc = col[y0 * nx + x0];
                  }
               }

               if (runStart >= 0 && (!face || fc != runCol)) {
                  if (n == cap) {
                     cap *= 2;
                     a = Arrays.copyOf(a, cap);
                     b0 = Arrays.copyOf(b0, cap);
                     b1 = Arrays.copyOf(b1, cap);
                     d = Arrays.copyOf(d, cap);
                     c = Arrays.copyOf(c, cap);
                  }

                  a[n] = (float)o / (vert ? nx : ny);
                  b0[n] = (float)runStart / inner;
                  b1[n] = (float)i / inner;
                  d[n] = dir;
                  c[n] = runCol;
                  n++;
                  runStart = -1;
               }

               if (face && runStart < 0) {
                  runStart = i;
                  runCol = fc;
               }
            }
         }
      }

      this.qa = a;
      this.qb0 = b0;
      this.qb1 = b1;
      this.qd = d;
      this.qc = c;
      this.nq = n;
      this.tex = tid;
      this.texW = w;
      this.texH = h;
      this.rw = fw;
      this.rh = fh;
      float mx = Math.max(fw, fh);
      this.sx = fw / mx;
      this.sy = fh / mx;
      this.sortZ = new float[n];
      this.order = new Integer[n];
      this.ready = true;
      return true;
   }

   private static String skinUrl(ItemStack st) {
      ResolvableProfile p = st.get(DataComponents.PROFILE);
      if (p == null) {
         return null;
      }

      Iterator<com.mojang.authlib.properties.Property> it = p.partialProfile().properties().get("textures").iterator();
      if (!it.hasNext()) {
         return null;
      }

      String json = new String(Base64.getDecoder().decode(it.next().value()), StandardCharsets.UTF_8);
      Matcher m = URL.matcher(json);
      return m.find() ? m.group(1).replace("http://", "https://") : null;
   }

   /** Skin wie Vanilla aufbereiten: Kopf-Ebene immer deckend, komplett deckende Hut-Ebene alter 64×32-Skins zählt nicht. */
   private static Identifier registerSkin(NativeImage img, String key) {
      Identifier sid = Identifier.fromNamespaceAndPath("skynet", "skin3d/" + key);
      if (SKIN_H.containsKey(sid)) {
         img.close();
         return sid;
      }

      int k = Math.max(1, img.getWidth() / 64);
      boolean tall = img.getHeight() >= img.getWidth();
      boolean hole = tall;
      for (int y = 0; y < 16 * k; y++) {
         for (int x = 0; x < 32 * k; x++) {
            img.setPixel(x, y, img.getPixel(x, y) | 0xFF000000);
            hole |= img.getPixel(x + 32 * k, y) >>> 24 < 128;
         }
      }

      Minecraft.getInstance().getTextureManager().register(sid, new DynamicTexture(() -> "skynet skin3d", img));
      SKIN_H.put(sid, tall ? 64 : 32);
      if (!hole) {
         NO_HAT.add(sid);
      }

      return sid;
   }

   private void loadSkin(String url) {
      Identifier known = SKINS.get(url);
      if (known != null) {
         this.skin = known;
         this.ready = true;
         return;
      }

      this.loading = true;
      HTTP.sendAsync(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10L)).GET().build(), HttpResponse.BodyHandlers.ofByteArray())
         .thenAccept(res -> {
            if (res.statusCode() != 200) {
               this.loading = false;
               return;
            }

            byte[] body = res.body();
            Minecraft.getInstance().execute(() -> {
               try {
                  Identifier sid = registerSkin(NativeImage.read(body), url.substring(url.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_"));
                  SKINS.put(url, sid);
                  this.skin = sid;
                  this.ready = true;
               } catch (Exception e) {
                  this.dead = true;
               }
            });
         })
         .exceptionally(e -> {
            this.loading = false;
            return null;
         });
   }

   // ------------------------------------------------------------------ Zeichnen

   /** Ziel der Primitive (GUI oder Test-Rasterizer). Parallelogramm = Einheitsquadrat über Ursprung + e1/e2. */
   interface Sink {
      void fill(float ox, float oy, float e1x, float e1y, float e2x, float e2y, int c);

      /** Textur: u läuft entlang e1 von u0 bis u0+uw (uw darf negativ sein = gespiegelt), v entlang e2. */
      void tex(Identifier id, float ox, float oy, float e1x, float e1y, float e2x, float e2y, int u0, int v0, int uw, int vh, int texW, int texH, int c);
   }

   private static final class GuiSink implements Sink {
      GuiGraphicsExtractor g;

      @Override
      public void fill(float ox, float oy, float e1x, float e1y, float e2x, float e2y, int c) {
         this.g.pose().pushMatrix();
         AFF.set(e1x, e1y, e2x, e2y, ox, oy);
         this.g.pose().mul(AFF);
         this.g.fill(0, 0, 1, 1, c);
         this.g.pose().popMatrix();
      }

      @Override
      public void tex(Identifier id, float ox, float oy, float e1x, float e1y, float e2x, float e2y, int u0, int v0, int uw, int vh, int texW, int texH, int c) {
         int aw = Math.abs(uw);
         this.g.pose().pushMatrix();
         AFF.set(e1x / aw, e1y / aw, e2x / vh, e2y / vh, ox, oy);
         this.g.pose().mul(AFF);
         this.g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, u0, v0, aw, vh, uw, vh, texW, texH, c);
         this.g.pose().popMatrix();
      }
   }

   private static final GuiSink GUI = new GuiSink();
   private Sink sink = GUI;
   /** Nachtransformation (Spiegelung am Sockel): y' = y0 + (y - y0) · k. */
   private float postY0;
   private float postK = 1.0F;

   /**
    * Die GPU verwirft Dreiecke mit gespiegelter Windung (das machte Rückseite und halbe Seitenwände durchsichtig).
    * Deshalb immer positive Determinante: Flächen ohne Textur -> Kanten tauschen.
    */
   private void fillN(float ox, float oy, float e1x, float e1y, float e2x, float e2y, int c) {
      oy = this.postY0 + (oy - this.postY0) * this.postK;
      e1y *= this.postK;
      e2y *= this.postK;
      if (e1x * e2y - e1y * e2x < 0.0F) {
         this.sink.fill(ox, oy, e2x, e2y, e1x, e1y, c);
      } else {
         this.sink.fill(ox, oy, e1x, e1y, e2x, e2y, c);
      }
   }

   /** Texturierte Fläche: bei negativer Determinante vom anderen Rand aus zeichnen und u spiegeln (Pixel bleiben am physischen Ort). */
   private void texN(Identifier id, float ox, float oy, float e1x, float e1y, float e2x, float e2y, int u0, int v0, int uw, int vh, int texW, int texH, int c) {
      oy = this.postY0 + (oy - this.postY0) * this.postK;
      e1y *= this.postK;
      e2y *= this.postK;
      if (e1x * e2y - e1y * e2x < 0.0F) {
         this.sink.tex(id, ox + e1x, oy + e1y, -e1x, -e1y, e2x, e2y, u0 + uw, v0, -uw, vh, texW, texH, c);
      } else {
         this.sink.tex(id, ox, oy, e1x, e1y, e2x, e2y, u0, v0, uw, vh, texW, texH, c);
      }
   }

   /** p' = Rx(pitch) · Ry(yaw) · Rz(roll) · p; Bildschirm: x rechts, y unten, z zum Betrachter. */
   private void rot(float yaw, float pitch, float roll) {
      float cy = (float)Math.cos(yaw);
      float sy = (float)Math.sin(yaw);
      float cp = (float)Math.cos(pitch);
      float sp = (float)Math.sin(pitch);
      float cr = (float)Math.cos(roll);
      float sr = (float)Math.sin(roll);
      float a00 = cy * cr;
      float a01 = -cy * sr;
      float a02 = sy;
      float a10 = sr;
      float a11 = cr;
      float a20 = -sy * cr;
      float a21 = sy * sr;
      float a22 = cy;
      this.R[0] = a00;
      this.R[1] = a01;
      this.R[2] = a02;
      this.R[3] = cp * a10 - sp * a20;
      this.R[4] = cp * a11 - sp * a21;
      this.R[5] = -sp * a22;
      this.R[6] = sp * a10 + cp * a20;
      this.R[7] = sp * a11 + cp * a21;
      this.R[8] = cp * a22;
   }

   float tx(float x, float y, float z) {
      return this.R[0] * x + this.R[1] * y + this.R[2] * z;
   }

   float ty(float x, float y, float z) {
      return this.R[3] * x + this.R[4] * y + this.R[5] * z;
   }

   float tz(float x, float y, float z) {
      return this.R[6] * x + this.R[7] * y + this.R[8] * z;
   }

   private static float light(float nx, float ny, float nz) {
      float d = nx * LX + ny * LY + nz * LZ;
      return Math.min(1.08F, 0.46F + 0.62F * Math.max(0.0F, d));
   }

   private static int shade(int c, float k, int alpha) {
      int r = Math.min(255, (int)((c >> 16 & 0xFF) * k));
      int g = Math.min(255, (int)((c >> 8 & 0xFF) * k));
      int b = Math.min(255, (int)((c & 0xFF) * k));
      return alpha << 24 | r << 16 | g << 8 | b;
   }

   private static int mixc(int c1, int c2, float k) {
      k = Math.max(0.0F, Math.min(1.0F, k));
      int r = (int)((c1 >> 16 & 0xFF) * (1.0F - k) + (c2 >> 16 & 0xFF) * k);
      int g = (int)((c1 >> 8 & 0xFF) * (1.0F - k) + (c2 >> 8 & 0xFF) * k);
      int b = (int)((c1 & 0xFF) * (1.0F - k) + (c2 & 0xFF) * k);
      return c1 & 0xFF000000 | r << 16 | g << 8 | b;
   }

   private static int mulc(int c, int t) {
      int r = (c >> 16 & 0xFF) * (t >> 16 & 0xFF) / 255;
      int g = (c >> 8 & 0xFF) * (t >> 8 & 0xFF) / 255;
      int b = (c & 0xFF) * (t & 0xFF) / 255;
      return c & 0xFF000000 | r << 16 | g << 8 | b;
   }

   boolean draw(GuiGraphicsExtractor g, float cx, float cy, float S, float yaw, float pitch, float roll, float alpha, int rim, float rimK, long t) {
      return this.draw(g, cx, cy, S, yaw, pitch, roll, alpha, rim, rimK, t, 0.0F, 1.0F);
   }

   /**
    * @param mirrorY0/mirrorK Spiegelung (k &lt; 0) an der Linie y0, z. B. Reflexion am Sockel.
    * @return false, wenn (noch) kein 3D-Modell da ist -> Aufrufer zeichnet flach.
    */
   boolean draw(GuiGraphicsExtractor g, float cx, float cy, float S, float yaw, float pitch, float roll, float alpha, int rim, float rimK, long t, float mirrorY0, float mirrorK) {
      this.tryLoad();
      if (!this.ready) {
         return false;
      }

      GUI.g = g;
      this.render(GUI, cx, cy, S, yaw, pitch, roll, alpha, rim, rimK, t, mirrorY0, mirrorK);
      return true;
   }

   void render(Sink to, float cx, float cy, float S, float yaw, float pitch, float roll, float alpha, int rim, float rimK, long t, float y0, float k) {
if (this.frames != null) {
   long at = System.currentTimeMillis() % this.frameEnd[this.frameEnd.length - 1];
   int i = 0;
   while (this.frameEnd[i] <= at) {
      i++;
   }
   this.frames[i].render(to, cx, cy, S, yaw, pitch, roll, alpha, rim, rimK, t, y0, k);
   return;
}

this.sink = to;
this.postY0 = y0;
      this.postK = k;
      this.rot(yaw, pitch, roll);
      int al = Math.max(0, Math.min(255, (int)(alpha * 255.0F)));
      if (al >= 4) {
         if (this.head) {
            this.drawHead(cx, cy, S * 0.72F, al, rim, rimK);
         } else if (this.box != null) {
            this.drawBox(cx, cy, S, al, rim, rimK);
         } else {
            this.drawSlab(cx, cy, S, al, rim, rimK, t);
         }
      }

      this.sink = GUI;
      this.postK = 1.0F;
   }

   private void drawSlab(float cx, float cy, float S, int al, int rim, float rimK, long t) {
      float hd = DEPTH / 2.0F;
      float W = this.sx;
      float H = this.sy;
      int vis = 0;

      for (int i = 0; i < this.nq; i++) {
         int dir = this.qd[i];
         float nx = dir == 0 ? -1.0F : (dir == 1 ? 1.0F : 0.0F);
         float ny = dir == 2 ? -1.0F : (dir == 3 ? 1.0F : 0.0F);
         if (this.tz(nx, ny, 0.0F) <= 0.001F) {
            continue;
         }

         float mid = (this.qb0[i] + this.qb1[i]) * 0.5F;
         float x = dir < 2 ? (this.qa[i] - 0.5F) * W : (mid - 0.5F) * W;
         float y = dir < 2 ? (mid - 0.5F) * H : (this.qa[i] - 0.5F) * H;
         this.sortZ[i] = this.tz(x, y, 0.0F);
         this.order[vis++] = i;
      }

      Arrays.sort(this.order, 0, vis, (p, q) -> Float.compare(this.sortZ[p], this.sortZ[q]));

      for (int k = 0; k < vis; k++) {
         int i = this.order[k];
         int dir = this.qd[i];
         float nx = dir == 0 ? -1.0F : (dir == 1 ? 1.0F : 0.0F);
         float ny = dir == 2 ? -1.0F : (dir == 3 ? 1.0F : 0.0F);
         float ox;
         float oy;
         float lx;
         float ly;
         if (dir < 2) {
            ox = (this.qa[i] - 0.5F) * W;
            oy = (this.qb0[i] - 0.5F) * H;
            lx = 0.0F;
            ly = (this.qb1[i] - this.qb0[i]) * H;
         } else {
            ox = (this.qb0[i] - 0.5F) * W;
            oy = (this.qa[i] - 0.5F) * H;
            lx = (this.qb1[i] - this.qb0[i]) * W;
            ly = 0.0F;
         }

         float nz = this.tz(nx, ny, 0.0F);
         float k1 = light(this.tx(nx, ny, 0.0F), this.ty(nx, ny, 0.0F), nz) * 0.86F;
         int c = this.qc[i];
         if (this.tint != -1) {
            c = mulc(c, this.tint);
         }

         c = shade(c, k1, al);
         if (rimK > 0.0F) {
            c = mixc(c, rim | 0xFF000000, rimK * (1.0F - nz) * 0.85F) & 0x00FFFFFF | al << 24;
         }

         this.fillN(
            cx + S * this.tx(ox, oy, -hd),
            cy + S * this.ty(ox, oy, -hd),
            S * this.tx(0.0F, 0.0F, 2.0F * hd),
            S * this.ty(0.0F, 0.0F, 2.0F * hd),
            S * this.tx(lx, ly, 0.0F),
            S * this.ty(lx, ly, 0.0F),
            c
         );
      }

      float fz = this.tz(0.0F, 0.0F, 1.0F);
      if (Math.abs(fz) < 0.02F) {
         return;
      }

      // Vorder- und Rückseite mit derselben physischen Abbildung (u = +x); texN spiegelt die Rückseite korrekt.
      float zc = fz > 0.0F ? hd : -hd;
      float nzs = fz > 0.0F ? 1.0F : -1.0F;
      float k = light(this.tx(0.0F, 0.0F, nzs), this.ty(0.0F, 0.0F, nzs), Math.abs(fz));
      int capCol = shade(this.tint != -1 ? this.tint : -1, k, al);
      float ox = cx + S * this.tx(-W / 2.0F, -H / 2.0F, zc);
      float oy = cy + S * this.ty(-W / 2.0F, -H / 2.0F, zc);
      float e1x = S * this.tx(W, 0.0F, 0.0F);
      float e1y = S * this.ty(W, 0.0F, 0.0F);
      float e2x = S * this.tx(0.0F, H, 0.0F);
      float e2y = S * this.ty(0.0F, H, 0.0F);
      this.texN(this.tex, ox, oy, e1x, e1y, e2x, e2y, 0, 0, this.rw, this.rh, this.texW, this.texH, capCol);
      if (this.foil) {
         float gl = 0.25F + 0.2F * (float)Math.sin(t / 260.0);
         this.texN(this.tex, ox, oy, e1x, e1y, e2x, e2y, 0, 0, this.rw, this.rh, this.texW, this.texH, (int)(al * gl) << 24 | 0xB070FF);
      }
   }

   /** Virtuelle Texturbreite: UV 0..16 in 1/64 Schritten, unabhängig von der echten Auflösung. */
   private static final int VT = 1024;

   private void drawBox(float cx, float cy, float S, int al, int rim, float rimK) {
      int vis = 0;
      for (int i = 0; i < this.box.length; i++) {
         ItemModel3D.Face f = this.box[i];
         float ax = this.tx(f.e1[0], f.e1[1], f.e1[2]), ay = this.ty(f.e1[0], f.e1[1], f.e1[2]);
         float bx = this.tx(f.e2[0], f.e2[1], f.e2[2]), by = this.ty(f.e2[0], f.e2[1], f.e2[2]);
         if (ax * by - ay * bx <= 1.0E-5F) {
            continue; // abgewandte Seite
         }
         this.sortZ[i] = this.tz(f.o[0] + (f.e1[0] + f.e2[0]) / 2.0F, f.o[1] + (f.e1[1] + f.e2[1]) / 2.0F, f.o[2] + (f.e1[2] + f.e2[2]) / 2.0F);
         this.order[vis++] = i;
      }

      Arrays.sort(this.order, 0, vis, (p, q) -> Float.compare(this.sortZ[p], this.sortZ[q]));
      for (int n = 0; n < vis; n++) {
         ItemModel3D.Face f = this.box[this.order[n]];
         BoxTex bt = this.boxTex.get(f.tex);
         float nx = f.e1[1] * f.e2[2] - f.e1[2] * f.e2[1];
         float ny = f.e1[2] * f.e2[0] - f.e1[0] * f.e2[2];
         float nz = f.e1[0] * f.e2[1] - f.e1[1] * f.e2[0];
         float l = (float)Math.sqrt(nx * nx + ny * ny + nz * nz);
         nx /= l;
         ny /= l;
         nz /= l;
         float tz = this.tz(nx, ny, nz);
         int c = shade(f.tint, light(this.tx(nx, ny, nz), this.ty(nx, ny, nz), tz), al);
         if (rimK > 0.0F) {
            c = mixc(c, rim | 0xFF000000, rimK * (1.0F - tz) * 0.6F) & 0x00FFFFFF | al << 24;
         }

         float ox = cx + S * this.tx(f.o[0], f.o[1], f.o[2]);
         float oy = cy + S * this.ty(f.o[0], f.o[1], f.o[2]);
         float e2x = S * this.tx(f.e2[0], f.e2[1], f.e2[2]);
         float e2y = S * this.ty(f.e2[0], f.e2[1], f.e2[2]);
         float v0 = f.v0;
         float vh = f.vh;
         if (vh < 0.0F) { // senkrecht gespiegelte UV: vom anderen Rand aus zeichnen
            ox += e2x;
            oy += e2y;
            e2x = -e2x;
            e2y = -e2y;
            v0 += vh;
            vh = -vh;
         }

         this.texN(
            bt.id(),
            ox,
            oy,
            S * this.tx(f.e1[0], f.e1[1], f.e1[2]),
            S * this.ty(f.e1[0], f.e1[1], f.e1[2]),
            e2x,
            e2y,
            Math.round(f.u0 * 64.0F),
            Math.round(v0 * 64.0F),
            Math.round(f.uw * 64.0F),
            Math.max(1, Math.round(vh * 64.0F)),
            VT,
            VT * bt.frames(),
            c
         );
      }
   }

   /** Für Tests: Quader-Modell ohne Minecraft-Ressourcen. */
   void testBox(ItemModel3D m, Map<String, BoxTex> tex) {
      this.boxTex.putAll(tex);
      this.setBox(m.faces);
   }

   // Kopf: {u, v, Normale x, y, z, Ursprung x, y, z, e1 x, y, z, e2 x, y, z}; e1 × e2 = Normale (Unterseite wie in Vanilla gespiegelt)
   private static final float[][] FACES = {
      {8, 8, 0, 0, 1, -0.5F, -0.5F, 0.5F, 1, 0, 0, 0, 1, 0},
      {24, 8, 0, 0, -1, 0.5F, -0.5F, -0.5F, -1, 0, 0, 0, 1, 0},
      {16, 8, 1, 0, 0, 0.5F, -0.5F, 0.5F, 0, 0, -1, 0, 1, 0},
      {0, 8, -1, 0, 0, -0.5F, -0.5F, -0.5F, 0, 0, 1, 0, 1, 0},
      {8, 0, 0, -1, 0, -0.5F, -0.5F, -0.5F, 1, 0, 0, 0, 0, 1},
      {16, 0, 0, 1, 0, -0.5F, 0.5F, -0.5F, 1, 0, 0, 0, 0, 1}
   };

   private void drawHead(float cx, float cy, float S, int al, int rim, float rimK) {
      Identifier s = this.skin;
      if (s == null) {
         return;
      }

      int th = SKIN_H.getOrDefault(s, 64);
      int layers = NO_HAT.contains(s) ? 1 : 2;

      // Hut-Schicht (u 32–63) gibt es auch bei alten 64×32-Skins – viele SkyBlock-Köpfe (z. B. Shredded Sinew) bestehen fast nur daraus
      // Innenseiten der Hut-Schicht zuerst: man sieht sie durch die Löcher, wie beim echten Kopf
      if (layers == 2) {
         this.headLayer(s, th, 1, true, cx, cy, S, al, rim, rimK);
      }
      for (int layer = 0; layer < layers; layer++) {
         this.headLayer(s, th, layer, false, cx, cy, S, al, rim, rimK);
      }
   }

   private void headLayer(Identifier s, int th, int layer, boolean inside, float cx, float cy, float S, int al, int rim, float rimK) {
         float sc = layer == 0 ? 1.0F : 1.125F;
         int du = layer == 0 ? 0 : 32;

         for (float[] f : FACES) {
            float nz = this.tz(f[2], f[3], f[4]);
            if (inside ? nz >= -0.001F : nz <= 0.001F) {
               continue;
            }

            float k = inside ? 0.5F : light(this.tx(f[2], f[3], f[4]), this.ty(f[2], f[3], f[4]), nz);
            int c = shade(-1, k, al);
            if (rimK > 0.0F && !inside) {
               c = mixc(c, rim | 0xFF000000, rimK * (1.0F - nz) * 0.6F) & 0x00FFFFFF | al << 24;
            }

            this.texN(
               s,
               cx + S * sc * this.tx(f[5], f[6], f[7]),
               cy + S * sc * this.ty(f[5], f[6], f[7]),
               S * sc * this.tx(f[8], f[9], f[10]),
               S * sc * this.ty(f[8], f[9], f[10]),
               S * sc * this.tx(f[11], f[12], f[13]),
               S * sc * this.ty(f[11], f[12], f[13]),
               (int)f[0] + du,
               (int)f[1],
               8,
               8,
               64,
               th,
               c
            );
         }
   }

   /** Für Tests: Kopf-Modus mit beliebiger Skin-ID. */
   void testHead(Identifier s) {
      this.head = true;
      this.skin = s;
      this.ready = true;
   }
}
