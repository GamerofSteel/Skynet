package net.skynet.common;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Arrays;

/**
 * Schreibt animierte GIFs: eigene Palette je Bild (Wu), nur geänderte Bildpunkte, LZW mit erlaubter kleiner Farbabweichung.
 * Ohne Minecraft-Klassen, damit es sich außerhalb des Spiels testen lässt.
 */
public final class Gif {
   private static final int CLEAR = 256;
   private static final int EOI = 257;
   /** Palettenplatz „unverändert“ (durchsichtig) */
   private static final int KEEP = 255;

   private final OutputStream out;
   private final int w;
   private final int h;
   /** was der Betrachter gerade sieht */
   private final int[] shown;
   private final boolean[] keep;
   private boolean first = true;

   public Gif(OutputStream out, int w, int h) throws IOException {
      this.out = out;
      this.w = w;
      this.h = h;
      this.shown = new int[w * h];
      this.keep = new boolean[w * h];
      this.ascii("GIF89a");
      this.u16(w);
      this.u16(h);
      out.write(0x70); // keine gemeinsame Palette
      out.write(0);
      out.write(0);
      out.write(0x21); // endlos wiederholen
      out.write(0xFF);
      out.write(11);
      this.ascii("NETSCAPE2.0");
      out.write(3);
      out.write(1);
      this.u16(0);
      out.write(0);
   }

   /**
    * Ein Bild anhängen.
    *
    * @param px 0xRRGGBB je Bildpunkt, oberste Zeile zuerst
    * @param cs Anzeigedauer in 1/100 s
    * @param q  erlaubte Farbabweichung (0 = genau; größer = kleinere Datei)
    */
   public void frame(int[] px, int cs, int q) throws IOException {
      int lim = q * q * 9;
      int x0 = this.w;
      int y0 = this.h;
      int x1 = -1;
      int y1 = -1;
      for (int y = 0, i = 0; y < this.h; y++) {
         for (int x = 0; x < this.w; x++, i++) {
            boolean k = !this.first && dist(px[i], this.shown[i]) <= lim;
            this.keep[i] = k;
            if (!k) {
               x0 = Math.min(x0, x);
               x1 = Math.max(x1, x);
               y0 = Math.min(y0, y);
               y1 = y;
            }
         }
      }
      if (x1 < 0) { // nichts Neues: ein durchsichtiger Punkt hält das Bild
         x0 = y0 = x1 = y1 = 0;
      }
      int n = this.palette(px, x0, y0, x1, y1);
      this.out.write(0x21);
      this.out.write(0xF9);
      this.out.write(4);
      this.out.write(1 << 2 | 1); // stehen lassen, mit Durchsichtigkeit
      this.u16(Math.max(2, cs));
      this.out.write(KEEP);
      this.out.write(0);
      this.out.write(0x2C);
      this.u16(x0);
      this.u16(y0);
      this.u16(x1 - x0 + 1);
      this.u16(y1 - y0 + 1);
      this.out.write(0x87); // eigene Palette, 256 Farben
      byte[] t = new byte[768];
      for (int i = 0; i < n; i++) {
         t[i * 3] = (byte)(this.pal[i] >> 16);
         t[i * 3 + 1] = (byte)(this.pal[i] >> 8);
         t[i * 3 + 2] = (byte)this.pal[i];
      }
      this.out.write(t);
      this.lzw(px, n, x0, y0, x1, y1, lim);
      this.first = false;
   }

   public void end() throws IOException {
      this.out.write(0x3B);
   }

   /** Farbabstand zum Quadrat, Grün zählt am meisten (×9 skaliert) */
   private static int dist(int a, int b) {
      int r = (a >> 16 & 255) - (b >> 16 & 255);
      int g = (a >> 8 & 255) - (b >> 8 & 255);
      int l = (a & 255) - (b & 255);
      return 2 * r * r + 4 * g * g + 3 * l * l;
   }

   private void u16(int v) throws IOException {
      this.out.write(v & 255);
      this.out.write(v >> 8 & 255);
   }

   private void ascii(String s) throws IOException {
      for (int i = 0; i < s.length(); i++) {
         this.out.write(s.charAt(i));
      }
   }

   // ------------------------------------------------------------------ Palette (Xiaolin Wu)

   private static final int S = 33;
   private final int[] pal = new int[256];
   private final int[] wt = new int[S * S * S];
   private final int[] mr = new int[S * S * S];
   private final int[] mg = new int[S * S * S];
   private final int[] mb = new int[S * S * S];
   private final long[] m2 = new long[S * S * S];
   /** Farbzelle (5 Bit je Kanal) → Palettenplatz, -1 = noch nicht gesucht */
   private final short[] cell = new short[32768];

   private static final class Box {
      int r0;
      int r1;
      int g0;
      int g1;
      int b0;
      int b1;

      int size() {
         return (this.r1 - this.r0) * (this.g1 - this.g0) * (this.b1 - this.b0);
      }
   }

   private int palette(int[] px, int x0, int y0, int x1, int y1) {
      Arrays.fill(this.wt, 0);
      Arrays.fill(this.mr, 0);
      Arrays.fill(this.mg, 0);
      Arrays.fill(this.mb, 0);
      Arrays.fill(this.m2, 0L);
      Arrays.fill(this.cell, (short)-1);
      int count = 0;
      for (int y = y0; y <= y1; y++) {
         for (int i = y * this.w + x0, e = y * this.w + x1; i <= e; i++) {
            if (!this.keep[i]) {
               int c = px[i];
               int r = c >> 16 & 255;
               int g = c >> 8 & 255;
               int b = c & 255;
               int k = ((r >> 3) + 1) * S * S + ((g >> 3) + 1) * S + (b >> 3) + 1;
               this.wt[k]++;
               this.mr[k] += r;
               this.mg[k] += g;
               this.mb[k] += b;
               this.m2[k] += (long)(r * r + g * g + b * b);
               count++;
            }
         }
      }
      if (count == 0) {
         this.pal[0] = 0;
         return 1;
      }
      this.moments();
      Box[] box = new Box[KEEP];
      double[] var = new double[KEEP];
      box[0] = new Box();
      box[0].r1 = box[0].g1 = box[0].b1 = 32;
      int n = 1;
      int next = 0;
      while (n < KEEP) {
         Box b = new Box();
         if (this.cut(box[next], b)) {
            box[n] = b;
            var[next] = box[next].size() > 1 ? this.variance(box[next]) : 0.0;
            var[n] = b.size() > 1 ? this.variance(b) : 0.0;
            n++;
         } else {
            var[next] = 0.0;
         }
         next = 0;
         for (int i = 1; i < n; i++) {
            if (var[i] > var[next]) {
               next = i;
            }
         }
         if (var[next] <= 0.0) {
            break;
         }
      }
      int m = 0;
      for (int i = 0; i < n; i++) {
         long c = vol(box[i], this.wt);
         if (c > 0L) {
            this.pal[m++] = (int)(vol(box[i], this.mr) / c) << 16 | (int)(vol(box[i], this.mg) / c) << 8 | (int)(vol(box[i], this.mb) / c);
         }
      }
      return Math.max(1, m);
   }

   private void moments() {
      int[] ar = new int[S];
      int[] ag = new int[S];
      int[] ab = new int[S];
      int[] aw = new int[S];
      long[] a2 = new long[S];
      for (int r = 1; r < S; r++) {
         Arrays.fill(ar, 0);
         Arrays.fill(ag, 0);
         Arrays.fill(ab, 0);
         Arrays.fill(aw, 0);
         Arrays.fill(a2, 0L);
         for (int g = 1; g < S; g++) {
            int lr = 0;
            int lg = 0;
            int lb = 0;
            int lw = 0;
            long l2 = 0L;
            for (int b = 1; b < S; b++) {
               int i = r * S * S + g * S + b;
               int p = i - S * S;
               ar[b] += lr += this.mr[i];
               ag[b] += lg += this.mg[i];
               ab[b] += lb += this.mb[i];
               aw[b] += lw += this.wt[i];
               a2[b] += l2 += this.m2[i];
               this.mr[i] = this.mr[p] + ar[b];
               this.mg[i] = this.mg[p] + ag[b];
               this.mb[i] = this.mb[p] + ab[b];
               this.wt[i] = this.wt[p] + aw[b];
               this.m2[i] = this.m2[p] + a2[b];
            }
         }
      }
   }

   private static long vol(Box c, int[] m) {
      return (long)m[at(c.r1, c.g1, c.b1)] - m[at(c.r1, c.g1, c.b0)] - m[at(c.r1, c.g0, c.b1)] + m[at(c.r1, c.g0, c.b0)]
         - m[at(c.r0, c.g1, c.b1)] + m[at(c.r0, c.g1, c.b0)] + m[at(c.r0, c.g0, c.b1)] - m[at(c.r0, c.g0, c.b0)];
   }

   private static int at(int r, int g, int b) {
      return r * S * S + g * S + b;
   }

   private double variance(Box c) {
      double r = vol(c, this.mr);
      double g = vol(c, this.mg);
      double b = vol(c, this.mb);
      long[] m = this.m2;
      double q = (double)(m[at(c.r1, c.g1, c.b1)] - m[at(c.r1, c.g1, c.b0)] - m[at(c.r1, c.g0, c.b1)] + m[at(c.r1, c.g0, c.b0)]
         - m[at(c.r0, c.g1, c.b1)] + m[at(c.r0, c.g1, c.b0)] + m[at(c.r0, c.g0, c.b1)] - m[at(c.r0, c.g0, c.b0)]);
      return q - (r * r + g * g + b * b) / vol(c, this.wt);
   }

   /** Teilt a an der besten Stelle, b bekommt die obere Hälfte. false = nicht teilbar. */
   private boolean cut(Box a, Box b) {
      long wr = vol(a, this.mr);
      long wg = vol(a, this.mg);
      long wb = vol(a, this.mb);
      long ww = vol(a, this.wt);
      double best = 0.0;
      int axis = -1;
      int pos = 0;
      Box t = new Box();
      for (int d = 0; d < 3; d++) {
         int lo = d == 0 ? a.r0 : (d == 1 ? a.g0 : a.b0);
         int hi = d == 0 ? a.r1 : (d == 1 ? a.g1 : a.b1);
         t.r0 = a.r0;
         t.r1 = a.r1;
         t.g0 = a.g0;
         t.g1 = a.g1;
         t.b0 = a.b0;
         t.b1 = a.b1;
         for (int i = lo + 1; i < hi; i++) {
            if (d == 0) {
               t.r1 = i;
            } else if (d == 1) {
               t.g1 = i;
            } else {
               t.b1 = i;
            }
            long hw = vol(t, this.wt);
            if (hw == 0L) {
               continue;
            }
            if (hw == ww) {
               break;
            }
            double r = vol(t, this.mr);
            double g = vol(t, this.mg);
            double l = vol(t, this.mb);
            double v = (r * r + g * g + l * l) / hw;
            r = wr - r;
            g = wg - g;
            l = wb - l;
            v += (r * r + g * g + l * l) / (ww - hw);
            if (v > best) {
               best = v;
               axis = d;
               pos = i;
            }
         }
      }
      if (axis < 0) {
         return false;
      }
      b.r0 = a.r0;
      b.r1 = a.r1;
      b.g0 = a.g0;
      b.g1 = a.g1;
      b.b0 = a.b0;
      b.b1 = a.b1;
      if (axis == 0) {
         b.r0 = a.r1 = pos;
      } else if (axis == 1) {
         b.g0 = a.g1 = pos;
      } else {
         b.b0 = a.b1 = pos;
      }
      return true;
   }

   private int nearest(int c, int n) {
      int k = (c >> 19 & 31) << 10 | (c >> 11 & 31) << 5 | c >> 3 & 31;
      int v = this.cell[k];
      if (v < 0) {
         int best = Integer.MAX_VALUE;
         for (int i = 0; i < n; i++) {
            int d = dist(c, this.pal[i]);
            if (d < best) {
               best = d;
               v = i;
            }
         }
         this.cell[k] = (short)v;
      }
      return v;
   }

   // ------------------------------------------------------------------ LZW

   private final short[] child = new short[4096];
   private final short[] sibling = new short[4096];
   private final short[] sym = new short[4096];
   private final byte[] block = new byte[256];
   private int blockLen;
   private int acc;
   private int accBits;

   private void emit(int code, int bits) throws IOException {
      this.acc |= code << this.accBits;
      this.accBits += bits;
      while (this.accBits >= 8) {
         this.put(this.acc & 255);
         this.acc >>>= 8;
         this.accBits -= 8;
      }
   }

   private void put(int b) throws IOException {
      this.block[++this.blockLen] = (byte)b;
      if (this.blockLen == 255) {
         this.flush();
      }
   }

   private void flush() throws IOException {
      if (this.blockLen > 0) {
         this.block[0] = (byte)this.blockLen;
         this.out.write(this.block, 0, this.blockLen + 1);
         this.blockLen = 0;
      }
   }

   private void lzw(int[] px, int n, int x0, int y0, int x1, int y1, int lim) throws IOException {
      this.out.write(8);
      this.acc = 0;
      this.accBits = 0;
      this.blockLen = 0;
      int bits = 9;
      int code = EOI + 1;
      Arrays.fill(this.child, (short)0);
      this.emit(CLEAR, bits);
      int cur = -1;
      for (int y = y0; y <= y1; y++) {
         for (int i = y * this.w + x0, e = y * this.w + x1; i <= e; i++) {
            int src = px[i];
            boolean k = this.keep[i];
            int c = k ? KEEP : this.nearest(src, n);
            if (cur >= 0) {
               // längste bekannte Folge: genau passend, sonst die ähnlichste erlaubte Farbe
               int hit = 0;
               int hs = c;
               int best = lim + 1;
               for (int t = this.child[cur]; t != 0; t = this.sibling[t]) {
                  int s = this.sym[t];
                  if (s == c) {
                     hit = t;
                     hs = s;
                     break;
                  }
                  if (s != KEEP) {
                     int d = dist(src, this.pal[s]);
                     if (d < best) {
                        best = d;
                        hit = t;
                        hs = s;
                     }
                  }
               }
               if (hit != 0) {
                  cur = hit;
                  if (hs != KEEP) {
                     this.shown[i] = this.pal[hs];
                  }
                  continue;
               }
               this.emit(cur, bits);
               if (code < 4096) {
                  this.sym[code] = (short)c;
                  this.child[code] = 0;
                  this.sibling[code] = this.child[cur];
                  this.child[cur] = (short)code;
                  if (code == 1 << bits && bits < 12) {
                     bits++;
                  }
                  code++;
               } else {
                  this.emit(CLEAR, bits);
                  Arrays.fill(this.child, (short)0);
                  bits = 9;
                  code = EOI + 1;
               }
            }
            cur = c;
            if (c != KEEP) {
               this.shown[i] = this.pal[c];
            }
         }
      }
      this.emit(cur, bits);
      if (code == 1 << bits && bits < 12) {
         bits++;
      }
      this.emit(EOI, bits);
      if (this.accBits > 0) {
         this.put(this.acc & 255);
      }
      this.flush();
      this.out.write(0);
   }
}
