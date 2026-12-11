package net.skynet.music.audio;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

final class Demux {
   byte[] asc;
   private int tsAudioPid = -1;

   private Demux() {
   }

   static Demux create() {
      return new Demux();
   }

   void init(byte[] b) {
      this.mp4(b, 0, b.length, null);
   }

   List<byte[]> frames(byte[] b) {
      List<byte[]> out = new ArrayList<>();
      int off = skipId3(b);
      if (b.length - off < 188 || (b[off] & 255) != 71 || b.length - off >= 189 && (b[off + 188] & 255) != 71) {
         if (b.length - off >= 2 && (b[off] & 255) == 255 && (b[off + 1] & 246) == 240) {
            this.adts(b, off, out);
         } else {
            this.mp4(b, 0, b.length, out);
         }
      } else {
         byte[] es = this.ts(b, off);
         this.adts(es, 0, out);
      }

      return out;
   }

   private void adts(byte[] b, int off, List<byte[]> out) {
      int i = off;

      while (i + 7 <= b.length) {
         if ((b[i] & 255) == 255 && (b[i + 1] & 246) == 240) {
            boolean noCrc = (b[i + 1] & 1) == 1;
            int hdr = noCrc ? 7 : 9;
            int len = (b[i + 3] & 3) << 11 | (b[i + 4] & 255) << 3 | (b[i + 5] & 255) >> 5;
            if (len < hdr || i + len > b.length) {
               break;
            }

            if (this.asc == null) {
               int profile = (b[i + 2] & 255) >> 6;
               int sf = (b[i + 2] & 255) >> 2 & 15;
               int chan = (b[i + 2] & 1) << 2 | (b[i + 3] & 255) >> 6;
               int ot = profile + 1;
               this.asc = new byte[]{(byte)(ot << 3 | sf >> 1), (byte)((sf & 1) << 7 | chan << 3)};
            }

            byte[] f = new byte[len - hdr];
            System.arraycopy(b, i + hdr, f, 0, f.length);
            out.add(f);
            i += len;
         } else {
            i++;
         }
      }
   }

   private static int skipId3(byte[] b) {
      int off = 0;

      while (b.length - off >= 10 && b[off] == 73 && b[off + 1] == 68 && b[off + 2] == 51) {
         int size = (b[off + 6] & 127) << 21 | (b[off + 7] & 127) << 14 | (b[off + 8] & 127) << 7 | b[off + 9] & 127;
         off += 10 + size + ((b[off + 5] & 16) != 0 ? 10 : 0);
      }

      return Math.min(off, b.length);
   }

   private byte[] ts(byte[] b, int off) {
      ByteArrayOutputStream es = new ByteArrayOutputStream();

      for (int p = off; p + 188 <= b.length; p += 188) {
         if ((b[p] & 255) == 71) {
            boolean start = (b[p + 1] & 64) != 0;
            int pid = (b[p + 1] & 31) << 8 | b[p + 2] & 255;
            int afc = (b[p + 3] & 255) >> 4 & 3;
            int q = p + 4;
            if (afc != 2 && afc != 0) {
               if (afc == 3) {
                  q += 1 + (b[q] & 255);
               }

               if (q < p + 188) {
                  if (start && q + 9 <= p + 188 && b[q] == 0 && b[q + 1] == 0 && b[q + 2] == 1) {
                     int sid = b[q + 3] & 255;
                     if (this.tsAudioPid < 0 && sid >= 192 && sid <= 223) {
                        this.tsAudioPid = pid;
                     }

                     if (pid == this.tsAudioPid) {
                        q += 9 + (b[q + 8] & 255);
                     }
                  }

                  if (pid == this.tsAudioPid && q < p + 188) {
                     es.write(b, q, p + 188 - q);
                  }
               }
            }
         }
      }

      return es.toByteArray();
   }

   private static int u32(byte[] b, int i) {
      return (b[i] & 0xFF) << 24 | (b[i + 1] & 0xFF) << 16 | (b[i + 2] & 0xFF) << 8 | b[i + 3] & 0xFF;
   }

   private void mp4(byte[] b, int from, int to, List<byte[]> out) {
      int i = from;
      int moofStart = -1;
      List<int[]> pending = null;

      while (i + 8 <= to) {
         long size = u32(b, i) & 4294967295L;
         String type = new String(b, i + 4, 4, StandardCharsets.ISO_8859_1);
         int hdr = 8;
         if (size == 1L && i + 16 <= to) {
            size = (long)u32(b, i + 8) << 32 | u32(b, i + 12) & 4294967295L;
            hdr = 16;
         } else if (size == 0L) {
            size = to - i;
         }

         if (size < hdr || i + size > to) {
            break;
         }

         int body = i + hdr;
         int end = (int)(i + size);
         switch (type) {
            case "moov":
            case "trak":
            case "mdia":
            case "minf":
            case "stbl":
               this.mp4(b, body, end, null);
               break;
            case "stsd":
               this.mp4(b, body + 8, end, null);
               break;
            case "mp4a":
               this.mp4(b, body + 28, end, null);
               break;
            case "esds":
               this.esds(b, body + 4, end);
               break;
            case "moof":
               moofStart = i;
               pending = this.traf(b, body, end);
               break;
            case "mdat":
               if (out != null && pending != null) {
                  for (int[] run : pending) {
                     int p = run[0] >= 0 && moofStart >= 0 ? moofStart + run[0] : body;

                     for (int k = 1; k < run.length; k++) {
                        int s = run[k];
                        if (p + s > end || s <= 0) {
                           break;
                        }

                        byte[] f = new byte[s];
                        System.arraycopy(b, p, f, 0, s);
                        out.add(f);
                        p += s;
                     }

                     body = p;
                  }

                  pending = null;
               }
         }

         i = end;
      }
   }

   private List<int[]> traf(byte[] b, int from, int to) {
      List<int[]> runs = new ArrayList<>();
      int i = from;

      while (i + 8 <= to) {
         int size = u32(b, i);
         String type = new String(b, i + 4, 4, StandardCharsets.ISO_8859_1);
         if (size < 8 || i + size > to) {
            break;
         }

         if (type.equals("traf")) {
            int j = i + 8;
            int defSize = 0;

            while (j + 8 <= i + size) {
               int s2 = u32(b, j);
               String t2 = new String(b, j + 4, 4, StandardCharsets.ISO_8859_1);
               if (s2 < 8) {
                  break;
               }

               int q = j + 8;
               int flags = u32(b, q) & 16777215;
               q += 4;
               if (t2.equals("tfhd")) {
                  q += 4;
                  if ((flags & 1) != 0) {
                     q += 8;
                  }

                  if ((flags & 2) != 0) {
                     q += 4;
                  }

                  if ((flags & 8) != 0) {
                     q += 4;
                  }

                  if ((flags & 16) != 0) {
                     defSize = u32(b, q);
                  }
               } else if (t2.equals("trun")) {
                  int n = u32(b, q);
                  q += 4;
                  int dataOff = -1;
                  if ((flags & 1) != 0) {
                     dataOff = u32(b, q);
                     q += 4;
                  }

                  if ((flags & 4) != 0) {
                     q += 4;
                  }

                  int[] run = new int[n + 1];
                  run[0] = dataOff;

                  for (int k = 0; k < n; k++) {
                     if ((flags & 256) != 0) {
                        q += 4;
                     }

                     int sz = defSize;
                     if ((flags & 512) != 0) {
                        sz = u32(b, q);
                        q += 4;
                     }

                     if ((flags & 1024) != 0) {
                        q += 4;
                     }

                     if ((flags & 2048) != 0) {
                        q += 4;
                     }

                     run[k + 1] = sz;
                  }

                  runs.add(run);
               }

               j += s2;
            }
         }

         i += size;
      }

      return runs;
   }

   private static int[] descLen(byte[] b, int i) {
      int len = 0;
      int n = 0;

      while (n < 4) {
         int c = b[i + n] & 255;
         len = len << 7 | c & 127;
         n++;
         if ((c & 128) == 0) {
            break;
         }
      }

      return new int[]{len, n};
   }

   private void esds(byte[] b, int i, int end) {
      try {
         while (i < end) {
            int tag = b[i] & 255;
            int[] l = descLen(b, i + 1);
            int body = i + 1 + l[1];
            if (tag == 3) {
               int q = body + 2;
               int fl = b[q++] & 255;
               if ((fl & 128) != 0) {
                  q += 2;
               }

               if ((fl & 64) != 0) {
                  q += 1 + (b[q] & 255);
               }

               if ((fl & 32) != 0) {
                  q += 2;
               }

               i = q;
            } else if (tag == 4) {
               i = body + 13;
            } else {
               if (tag == 5) {
                  this.asc = new byte[l[0]];
                  System.arraycopy(b, body, this.asc, 0, l[0]);
                  return;
               }

               i = body + l[0];
            }
         }
      } catch (ArrayIndexOutOfBoundsException var9) {
      }
   }
}
