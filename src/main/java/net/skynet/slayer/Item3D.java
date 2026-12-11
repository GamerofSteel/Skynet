package net.skynet.slayer;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
import net.skynet.common.LocalIcons;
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
      if (this.ready || this.dead) {
         return;
      }

      long now = System.currentTimeMillis();
      if (now < this.nextTry) {
         return;
      }

      this.nextTry = now + 400L;
      if (++this.tries > 40) {
         this.dead = true;
         return;
      }

      try {
         if (this.head) {
            Identifier s = this.skin;
            if (s != null) {
               this.ready = true;
            }

            return;
         }

         LocalIcons.Tex lt = this.name == null ? null : LocalIcons.SLAYER.get(this.name);
         if (lt != null && this.fromDynamic(lt.id())) {
            return;
         }

         ItemStack st = ItemTex.stack(this.id, this.name);
         if (st != null && st.is(Items.PLAYER_HEAD)) {
            String url = skinUrl(st);
            if (url != null) {
               this.head = true;
               this.loadSkin(url);
               return;
            }
         }

         // Hypixel-Modell fehlt (kein Ressourcenpaket): echtes Bild aus dem Web statt Vanilla-Grunditem
         if (ItemTex.I.modelMissing(this.id, this.name)) {
            boolean waiting = false;
            for (String img : ItemTex.I.images(this.id, this.name)) {
               WebIcons.Tex wt = WebIcons.get(img);
               if (wt == null) {
                  waiting = true;
               } else if (this.fromDynamic(wt.id())) {
                  return;
               }
            }
            if (waiting && System.currentTimeMillis() - this.born < 5000L) {
               return; // Bild lädt noch, danach notfalls Vanilla
            }
         }

         if (st != null && !st.is(Items.PAPER) && !st.is(Items.PLAYER_HEAD)) {
            Identifier mdl = st.get(DataComponents.ITEM_MODEL);
            if (mdl == null) {
               mdl = BuiltInRegistries.ITEM.getKey(st.getItem());
            }

            DyedItemColor dc = st.get(DataComponents.DYED_COLOR);
            this.tint = dc != null ? 0xFF000000 | dc.rgb() : -1;
            this.foil = st.hasFoil();
            if (this.fromResource(mdl.getNamespace(), "item/" + mdl.getPath()) || this.fromResource(mdl.getNamespace(), "block/" + mdl.getPath())) {
               return;
            }

            this.tint = -1;
         }

         boolean pending = false;
         List<String> imgs = ItemTex.I.images(this.id, this.name);

         for (String img : imgs) {
            WebIcons.Tex wt = WebIcons.get(img);
            if (wt == null) {
               pending = true;
            } else if (this.fromDynamic(wt.id())) {
               return;
            }
         }

         if (!pending) {
            this.dead = true;
         }
      } catch (Throwable e) {
         this.dead = true;
      }
   }

   private boolean fromDynamic(Identifier tid) {
      AbstractTexture at = Minecraft.getInstance().getTextureManager().getTexture(tid);
      if (at instanceof DynamicTexture dt && dt.getPixels() != null) {
         NativeImage img = dt.getPixels();
         return this.build(tid, img::getPixel, img.getWidth(), img.getHeight());
      }

      return false;
   }

   private boolean fromResource(String ns, String path) {
      Identifier tid = Identifier.fromNamespaceAndPath(ns, "textures/" + path + ".png");
      Optional<Resource> r = Minecraft.getInstance().getResourceManager().getResource(tid);
      if (r.isEmpty()) {
         return false;
      }

      try (InputStream in = r.get().open(); NativeImage img = NativeImage.read(in)) {
         return this.build(tid, img::getPixel, img.getWidth(), img.getHeight());
      } catch (Exception e) {
         return false;
      }
   }

   /** Baut die Seitenwände aus dem Alphakanal (max. 32×32-Raster, gleichfarbige Kanten zusammengefasst). */
   boolean build(Identifier tid, java.util.function.IntBinaryOperator img, int w, int h) {
      int fh = Math.min(w, h);
      int fw = w;
      if (fw <= 0 || fh <= 0) {
         return false;
      }

      int nx = Math.min(32, fw);
      int ny = Math.min(32, fh);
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

   private void loadSkin(String url) {
      Identifier known = SKINS.get(url);
      if (known != null) {
         this.skin = known;
         this.ready = true;
         return;
      }

      HTTP.sendAsync(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10L)).GET().build(), HttpResponse.BodyHandlers.ofByteArray())
         .thenAccept(res -> {
            if (res.statusCode() != 200) {
               this.dead = true;
               return;
            }

            byte[] body = res.body();
            Minecraft.getInstance().execute(() -> {
               try {
                  NativeImage img = NativeImage.read(body);
                  Identifier sid = Identifier.fromNamespaceAndPath("skynet", "skin3d/" + Integer.toHexString(url.hashCode()));
                  Minecraft.getInstance().getTextureManager().register(sid, new DynamicTexture(() -> "skynet skin3d", img));
                  SKINS.put(url, sid);
                  SKIN_H.put(sid, img.getHeight() >= 64 ? 64 : 32);
                  this.skin = sid;
                  this.ready = true;
               } catch (Exception e) {
                  this.dead = true;
               }
            });
         })
         .exceptionally(e -> {
            this.dead = true;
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
      this.sink = to;
      this.postY0 = y0;
      this.postK = k;
      this.rot(yaw, pitch, roll);
      int al = Math.max(0, Math.min(255, (int)(alpha * 255.0F)));
      if (al >= 4) {
         if (this.head) {
            this.drawHead(cx, cy, S * 0.72F, al, rim, rimK);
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

   // Kopf: {u, v, Normale x, y, z, Ursprung x, y, z, e1 x, y, z, e2 x, y, z}; e1 × e2 = Normale
   private static final float[][] FACES = {
      {8, 8, 0, 0, 1, -0.5F, -0.5F, 0.5F, 1, 0, 0, 0, 1, 0},
      {24, 8, 0, 0, -1, 0.5F, -0.5F, -0.5F, -1, 0, 0, 0, 1, 0},
      {16, 8, 1, 0, 0, 0.5F, -0.5F, 0.5F, 0, 0, -1, 0, 1, 0},
      {0, 8, -1, 0, 0, -0.5F, -0.5F, -0.5F, 0, 0, 1, 0, 1, 0},
      {8, 0, 0, -1, 0, -0.5F, -0.5F, -0.5F, 1, 0, 0, 0, 0, 1},
      {16, 0, 0, 1, 0, -0.5F, 0.5F, 0.5F, 1, 0, 0, 0, 0, -1}
   };

   private void drawHead(float cx, float cy, float S, int al, int rim, float rimK) {
      Identifier s = this.skin;
      if (s == null) {
         return;
      }

      int th = SKIN_H.getOrDefault(s, 64);

      // Hut-Schicht (u 32–63) gibt es auch bei alten 64×32-Skins – viele SkyBlock-Köpfe (z. B. Shredded Sinew) bestehen fast nur daraus
      for (int layer = 0; layer < 2; layer++) {
         float sc = layer == 0 ? 1.0F : 1.125F;
         int du = layer == 0 ? 0 : 32;

         for (float[] f : FACES) {
            float nz = this.tz(f[2], f[3], f[4]);
            if (nz <= 0.001F) {
               continue;
            }

            float k = light(this.tx(f[2], f[3], f[4]), this.ty(f[2], f[3], f[4]), nz);
            int c = shade(-1, k, al);
            if (rimK > 0.0F) {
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
   }

   /** Für Tests: Kopf-Modus mit beliebiger Skin-ID. */
   void testHead(Identifier s) {
      this.head = true;
      this.skin = s;
      this.ready = true;
   }
}
