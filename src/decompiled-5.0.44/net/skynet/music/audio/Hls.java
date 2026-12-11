package net.skynet.music.audio;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Hls {
   final List<Hls.Seg> segs = new ArrayList<>();
   double total;

   static Hls load(String url, Hls.Fetch fetch) throws Exception {
      String text = new String(fetch.get(url), StandardCharsets.UTF_8);
      URI base = URI.create(url);
      if (text.contains("#EXT-X-STREAM-INF")) {
         String best = null;
         long bw = -1L;
         String[] lines = text.split("\\R");

         for (int i = 0; i < lines.length; i++) {
            if (lines[i].startsWith("#EXT-X-STREAM-INF")) {
               long b = 0L;
               Matcher m = Pattern.compile("BANDWIDTH=(\\d+)").matcher(lines[i]);
               if (m.find()) {
                  b = Long.parseLong(m.group(1));
               }

               for (int k = i + 1; k < lines.length; k++) {
                  String l = lines[k].trim();
                  if (!l.isEmpty() && !l.startsWith("#")) {
                     if (b > bw) {
                        bw = b;
                        best = base.resolve(l).toString();
                     }
                     break;
                  }
               }
            }
         }

         if (best == null) {
            throw new IllegalStateException("empty master playlist");
         } else {
            return load(best, fetch);
         }
      } else {
         Hls h = new Hls();
         long seq = 0L;
         Hls.Key key = null;
         Hls.Ref map = null;
         double dur = 0.0;
         double t = 0.0;
         long brLen = -1L;
         long brOff = -1L;
         long nextOff = 0L;
         String lastUrl = null;

         for (String raw : text.split("\\R")) {
            String l = raw.trim();
            if (!l.isEmpty()) {
               if (l.startsWith("#EXT-X-MEDIA-SEQUENCE:")) {
                  seq = Long.parseLong(l.substring(22).trim());
               } else if (l.startsWith("#EXT-X-BYTERANGE:")) {
                  String v = l.substring(17).trim();
                  int at = v.indexOf(64);
                  brLen = Long.parseLong(at >= 0 ? v.substring(0, at) : v);
                  brOff = at >= 0 ? Long.parseLong(v.substring(at + 1)) : -1L;
               } else if (l.startsWith("#EXTINF:")) {
                  String v = l.substring(8);
                  int c = v.indexOf(44);
                  dur = Double.parseDouble((c >= 0 ? v.substring(0, c) : v).trim());
               } else if (l.startsWith("#EXT-X-KEY:")) {
                  String method = attr(l, "METHOD");
                  if (method != null && !method.equals("NONE")) {
                     if (!method.equals("AES-128")) {
                        throw new IllegalStateException("unsupported encryption " + method);
                     }

                     String iv = attr(l, "IV");
                     key = new Hls.Key(method, base.resolve(attr(l, "URI")).toString(), iv == null ? null : hex(iv));
                  } else {
                     key = null;
                  }
               } else if (l.startsWith("#EXT-X-MAP:")) {
                  String br = attr(l, "BYTERANGE");
                  long mo = 0L;
                  long ml = -1L;
                  if (br != null) {
                     int at = br.indexOf(64);
                     ml = Long.parseLong(at >= 0 ? br.substring(0, at) : br);
                     mo = at >= 0 ? Long.parseLong(br.substring(at + 1)) : 0L;
                  }

                  map = new Hls.Ref(base.resolve(attr(l, "URI")).toString(), mo, ml);
               } else if (!l.startsWith("#")) {
                  String u = base.resolve(l).toString();
                  Hls.Ref ref;
                  if (brLen >= 0L) {
                     long off = brOff >= 0L ? brOff : (u.equals(lastUrl) ? nextOff : 0L);
                     ref = new Hls.Ref(u, off, brLen);
                     nextOff = off + brLen;
                  } else {
                     ref = new Hls.Ref(u, 0L, -1L);
                  }

                  lastUrl = u;
                  brOff = -1L;
                  brLen = -1L;
                  h.segs.add(new Hls.Seg(ref, dur, t, seq++, key, map));
                  t += dur;
                  dur = 0.0;
               }
            }
         }

         h.total = t;
         return h;
      }
   }

   private static String attr(String line, String name) {
      Matcher m = Pattern.compile("[:,]" + name + "=(\"([^\"]*)\"|([^,]*))").matcher(line);
      if (!m.find()) {
         return null;
      } else {
         return m.group(2) != null ? m.group(2) : m.group(3);
      }
   }

   private static byte[] hex(String s) {
      if (s.startsWith("0x") || s.startsWith("0X")) {
         s = s.substring(2);
      }

      byte[] b = new byte[16];

      for (int i = 0; i < 16 && i * 2 + 1 < s.length(); i++) {
         b[i] = (byte)Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
      }

      return b;
   }

   interface Fetch {
      byte[] get(String var1) throws Exception;
   }

   record Key(String method, String uri, byte[] iv) {
   }

   record Ref(String url, long off, long len) {
   }

   record Seg(Hls.Ref ref, double dur, double start, long seq, Hls.Key key, Hls.Ref map) {
   }
}
