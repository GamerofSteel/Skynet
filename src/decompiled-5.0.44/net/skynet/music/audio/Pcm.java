package net.skynet.music.audio;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.FloatControl.Type;
import javax.sound.sampled.Line.Info;

final class Pcm {
   private SourceDataLine line;
   private FloatControl master;
   private int rate;
   private int ch;
   private long frames;
   private long baseMs;
   static volatile int bassDb = 0;
   static volatile int trebleDb = 0;
   static volatile String device = "";
   static volatile String usedDevice = "";
   static volatile float level = 0.0F;
   static volatile float speed = 1.0F;
   private Pcm.Bq[] lo = new Pcm.Bq[0];
   private Pcm.Bq[] hi = new Pcm.Bq[0];
   private int eqBass = Integer.MIN_VALUE;
   private int eqTreb = Integer.MIN_VALUE;
   private int fadeLeft;
   private int fadeLen = 1;
   private double envFast;
   private double envSlow;
   private double punch;
   private double rpos = 1.0;
   private float[] prev = new float[0];
   private long srcFrames;
   private float[] fin = new float[0];
   private float[] fout = new float[0];
   private byte[] bout = new byte[0];
   private float[] lowBuf = new float[0];

   static List<String> devices() {
      List<String> out = new ArrayList<>();
      AudioFormat f = new AudioFormat(44100.0F, 16, 2, true, false);
      Info li = new javax.sound.sampled.DataLine.Info(SourceDataLine.class, f);

      for (javax.sound.sampled.Mixer.Info mi : AudioSystem.getMixerInfo()) {
         try {
            if (AudioSystem.getMixer(mi).isLineSupported(li)) {
               out.add(mi.getName());
            }
         } catch (Exception var8) {
         }
      }

      return out;
   }

   void write(byte[] le16, int len, int rate, int ch, float gain, BooleanSupplier alive) throws Exception {
      if (this.line == null || rate != this.rate || ch != this.ch) {
         this.open(rate, ch);
      }

      int bass = bassDb;
      int treb = trebleDb;
      if (bass != this.eqBass || treb != this.eqTreb) {
         for (int c = 0; c < ch; c++) {
            this.lo[c].lowpass(100.0, 0.5, rate);
            this.hi[c].shelf(false, 4500.0, treb, rate);
         }

         this.eqBass = bass;
         this.eqTreb = treb;
      }

      float sp = speed;
      boolean eq = bass != 0 || treb != 0;
      if (this.master != null) {
         float db = gain <= 1.0E-4F ? this.master.getMinimum() : (float)(20.0 * Math.log10(gain));
         db = Math.max(this.master.getMinimum(), Math.min(this.master.getMaximum(), db));
         if (Math.abs(db - this.master.getValue()) > 0.05F) {
            this.master.setValue(db);
         }

         gain = 1.0F;
      }

      int inFr = len / (2 * ch);
      this.srcFrames += inFr;
      byte[] out = le16;
      int outLen = len;
      if (gain < 0.999F || eq || this.fadeLeft > 0 || Math.abs(sp - 1.0F) > 0.001F) {
         if (this.fin.length < inFr * ch) {
            this.fin = new float[inFr * ch];
         }

         int i = 0;

         for (int k = 0; k < inFr * ch; k++) {
            this.fin[k] = (short)(le16[i] & 0xFF | le16[i + 1] << 8) / 32768.0F;
            i += 2;
         }

         float[] src = this.fin;
         int fr = inFr;
         if (Math.abs(sp - 1.0F) > 0.001F) {
            int max = (int)(inFr / sp) + 4;
            if (this.fout.length < max * ch) {
               this.fout = new float[max * ch];
            }

            if (this.prev.length != ch) {
               this.prev = new float[ch];
            }

            int o = 0;

            double p;
            for (p = this.rpos; p + 1.0 <= inFr && o < max; p += sp) {
               int ix = (int)p;
               double t = p - ix;

               for (int c = 0; c < ch; c++) {
                  float a = ix == 0 ? this.prev[c] : this.fin[(ix - 1) * ch + c];
                  float b = this.fin[ix * ch + c];
                  this.fout[o * ch + c] = (float)(a + (b - a) * t);
               }

               o++;
            }

            this.rpos = p - inFr;
            System.arraycopy(this.fin, (inFr - 1) * ch, this.prev, 0, ch);
            src = this.fout;
            fr = o;
         }

         double kMax = Math.pow(10.0, bass / 20.0) - 1.0;
         double aF = 1.0 - Math.exp(-1.0 / (0.002 * rate));
         double rF = 1.0 - Math.exp(-1.0 / (0.06 * rate));
         double aS = 1.0 - Math.exp(-1.0 / (0.18 * rate));
         double gUp = 1.0 - Math.exp(-1.0 / (0.001 * rate));
         double gDn = 1.0 - Math.exp(-1.0 / (0.05 * rate));
         outLen = fr * ch * 2;
         if (this.bout.length < outLen) {
            this.bout = new byte[outLen];
         }

         for (int f = 0; f < fr; f++) {
            double lowMax = 0.0;
            float[] lows = null;
            if (bass != 0) {
               if (this.lowBuf.length != ch) {
                  this.lowBuf = new float[ch];
               }

               lows = this.lowBuf;

               for (int c = 0; c < ch; c++) {
                  lows[c] = this.lo[c].f(src[f * ch + c]);
                  lowMax = Math.max(lowMax, Math.abs(lows[c]));
               }

               this.envFast = this.envFast + (lowMax - this.envFast) * (lowMax > this.envFast ? aF : rF);
               this.envSlow = this.envSlow + (lowMax - this.envSlow) * aS;
               double tr = Math.max(0.0, Math.min(1.0, (this.envFast - this.envSlow) / (this.envFast + 1.0E-4) * 2.5));
               this.punch = this.punch + (tr - this.punch) * (tr > this.punch ? gUp : gDn);
            }

            for (int c = 0; c < ch; c++) {
               float s = src[f * ch + c];
               if (lows != null) {
                  s += (float)(lows[c] * kMax * (0.25 + 0.75 * this.punch));
               }

               if (treb != 0) {
                  s = this.hi[c].f(s);
               }

               s *= gain;
               if (this.fadeLeft > 0) {
                  s *= 1.0F - (float)this.fadeLeft / this.fadeLen;
               }

               if (eq) {
                  s = soft(s);
               }

               int v = Math.round(Math.max(-1.0F, Math.min(1.0F, s)) * 32767.0F);
               int k = (f * ch + c) * 2;
               this.bout[k] = (byte)v;
               this.bout[k + 1] = (byte)(v >> 8);
            }

            if (this.fadeLeft > 0) {
               this.fadeLeft--;
            }
         }

         out = this.bout;
      }

      int peak = 0;

      for (int i = 0; i + 1 < outLen; i += 8) {
         peak = Math.max(peak, Math.abs((short)(out[i] & 0xFF | out[i + 1] << 8)));
      }

      level = peak / 32768.0F;
      int off = 0;

      while (off < outLen && alive.getAsBoolean()) {
         int n = Math.min(outLen - off, Math.max(ch * 2, this.line.available() - this.line.available() % (ch * 2)));
         if (this.line.available() < ch * 2) {
            Thread.sleep(5L);
         } else {
            off += this.line.write(out, off, n);
         }
      }

      this.frames += outLen / (2L * ch);
   }

   private void open(int rate, int ch) throws Exception {
      if (this.line != null) {
         this.baseMs = this.positionMs();
         this.line.flush();
         this.line.close();
      }

      AudioFormat f = new AudioFormat(rate, 16, ch, true, false);
      this.line = null;
      String want = device;
      if (!want.isEmpty()) {
         for (javax.sound.sampled.Mixer.Info mi : AudioSystem.getMixerInfo()) {
            if (mi.getName().equals(want)) {
               try {
                  this.line = AudioSystem.getSourceDataLine(f, mi);
                  usedDevice = mi.getName();
               } catch (Exception var10) {
               }
               break;
            }
         }
      }

      if (this.line == null) {
         this.line = AudioSystem.getSourceDataLine(f);
         usedDevice = "Standard";
      }

      this.line.open(f, rate * ch * 2 * 3 / 4);
      this.master = this.line.isControlSupported(Type.MASTER_GAIN) ? (FloatControl)this.line.getControl(Type.MASTER_GAIN) : null;
      this.line.start();
      AudioPlayer.LOG.info("SkyNet Music: Ausgabe {} Hz, {} Kanäle, Gerät {}", rate, ch, this.line.getLineInfo());
      this.rate = rate;
      this.ch = ch;
      this.frames = 0L;
      this.srcFrames = 0L;
      this.rpos = 1.0;
      this.prev = new float[ch];
      this.envFast = this.envSlow = this.punch = 0.0;
      this.lo = new Pcm.Bq[ch];
      this.hi = new Pcm.Bq[ch];

      for (int c = 0; c < ch; c++) {
         this.lo[c] = new Pcm.Bq();
         this.hi[c] = new Pcm.Bq();
      }

      this.eqBass = this.eqTreb = Integer.MIN_VALUE;
      this.fadeLen = this.fadeLeft = Math.max(1, rate / 25);
   }

   void setBase(long ms) {
      this.baseMs = ms;
      this.frames = 0L;
      this.srcFrames = 0L;
      this.rpos = 1.0;
      Arrays.fill(this.prev, 0.0F);
      if (this.line != null) {
         this.line.flush();
         this.fadeLeft = this.fadeLen;
      }
   }

   private static float soft(float s) {
      float a = Math.abs(s);
      if (a <= 0.8F) {
         return s;
      }

      float o = 0.8F + 0.2F * (float)Math.tanh((a - 0.8F) / 0.2F);
      return s < 0.0F ? -o : o;
   }

   long positionMs() {
      if (this.line != null && this.rate != 0) {
         long buffered = (this.line.getBufferSize() - this.line.available()) / (2L * this.ch);
         return this.baseMs + (long)(Math.max(0.0, this.srcFrames - (double)buffered * speed) * 1000.0 / this.rate);
      } else {
         return this.baseMs;
      }
   }

   void pause() {
      if (this.line != null) {
         this.line.stop();
      }
   }

   void resume() {
      if (this.line != null) {
         this.line.start();
      }
   }

   void finish(boolean drain) {
      if (this.line != null) {
         try {
            if (drain) {
               long end = System.currentTimeMillis() + 3000L;

               while (this.line.getBufferSize() - this.line.available() > 0 && System.currentTimeMillis() < end) {
                  Thread.sleep(20L);
               }
            }

            this.line.flush();
         } catch (Exception var4) {
         }

         this.line.close();
         this.line = null;
      }
   }

   static final class Bq {
      private double b0 = 1.0;
      private double b1;
      private double b2;
      private double a1;
      private double a2;
      private double x1;
      private double x2;
      private double y1;
      private double y2;

      void shelf(boolean low, double f0, double db, double fs) {
         double A = Math.pow(10.0, db / 40.0);
         double w = (Math.PI * 2) * f0 / fs;
         double cs = Math.cos(w);
         double al = Math.sin(w) / 2.0 * Math.sqrt(2.0);
         double sq = 2.0 * Math.sqrt(A) * al;
         double n0;
         double n1;
         double n2;
         double d0;
         double d1;
         double d2;
         if (low) {
            n0 = A * (A + 1.0 - (A - 1.0) * cs + sq);
            n1 = 2.0 * A * (A - 1.0 - (A + 1.0) * cs);
            n2 = A * (A + 1.0 - (A - 1.0) * cs - sq);
            d0 = A + 1.0 + (A - 1.0) * cs + sq;
            d1 = -2.0 * (A - 1.0 + (A + 1.0) * cs);
            d2 = A + 1.0 + (A - 1.0) * cs - sq;
         } else {
            n0 = A * (A + 1.0 + (A - 1.0) * cs + sq);
            n1 = -2.0 * A * (A - 1.0 + (A + 1.0) * cs);
            n2 = A * (A + 1.0 + (A - 1.0) * cs - sq);
            d0 = A + 1.0 - (A - 1.0) * cs + sq;
            d1 = 2.0 * (A - 1.0 - (A + 1.0) * cs);
            d2 = A + 1.0 - (A - 1.0) * cs - sq;
         }

         this.b0 = n0 / d0;
         this.b1 = n1 / d0;
         this.b2 = n2 / d0;
         this.a1 = d1 / d0;
         this.a2 = d2 / d0;
      }

      void lowpass(double f0, double q, double fs) {
         double w = (Math.PI * 2) * f0 / fs;
         double cs = Math.cos(w);
         double al = Math.sin(w) / (2.0 * q);
         double d0 = 1.0 + al;
         this.b0 = (1.0 - cs) / 2.0 / d0;
         this.b1 = (1.0 - cs) / d0;
         this.b2 = this.b0;
         this.a1 = -2.0 * cs / d0;
         this.a2 = (1.0 - al) / d0;
      }

      float f(float x) {
         double y = this.b0 * x + this.b1 * this.x1 + this.b2 * this.x2 - this.a1 * this.y1 - this.a2 * this.y2;
         this.x2 = this.x1;
         this.x1 = x;
         this.y2 = this.y1;
         this.y1 = y;
         return (float)y;
      }
   }
}
