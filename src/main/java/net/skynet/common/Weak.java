package net.skynet.common;

import java.lang.ref.WeakReference;

/**
 * Merkt sich ein Menü oder eine Welt, ohne sie im Speicher zu halten. Ein altes Menü hält den Spieler und damit die ganze
 * alte Insel mit allen Chunks fest; fest gemerkt blieben so nach und nach mehrere Inseln im Arbeitsspeicher.
 */
public final class Weak {
   private volatile WeakReference<Object> ref;

   /** Dasselbe Objekt wie zuletzt gemerkt? */
   public boolean is(Object o) {
      WeakReference<Object> r = this.ref;
      return (r == null ? null : r.get()) == o;
   }

   public void set(Object o) {
      this.ref = o == null ? null : new WeakReference<>(o);
   }

   /** Noch nie etwas gemerkt (oder zuletzt null)? */
   public boolean unset() {
      return this.ref == null;
   }
}
