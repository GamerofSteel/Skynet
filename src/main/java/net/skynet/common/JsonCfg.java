package net.skynet.common;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Supplier;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

/** Kleine Config-Datei: laden mit Fallback, gebündelt (max. alle 3 s) und atomar speichern. */
public final class JsonCfg<T> {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private final String file;
   private final Class<T> type;
   private final Supplier<T> fresh;
   private T data;
   private boolean dirty = false;
   private long lastSave = 0L;

   public JsonCfg(String file, Class<T> type, Supplier<T> fresh) {
      this.file = file;
      this.type = type;
      this.fresh = fresh;
      this.data = fresh.get();
   }

   private Path path() {
      return FabricLoader.getInstance().getConfigDir().resolve(this.file);
   }

   public T load() {
      Path f = this.path();
      try {
         if (Files.exists(f)) {
            T d = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), this.type);
            if (d != null) {
               this.data = d;
            }
         }
      } catch (Throwable t) {
         JsonFile.broken(f, t);
         this.data = this.fresh.get();
      }
      return this.data;
   }

   public T get() {
      return this.data;
   }

   public void save() {
      this.dirty = true;
      if (System.currentTimeMillis() - this.lastSave > 3000L) {
         this.flush();
      }
   }

   /** Ausstehendes Speichern nachholen (Tick alle paar Sekunden und beim Beenden). */
   public void flush() {
      if (!this.dirty) {
         return;
      }
      this.dirty = false;
      this.lastSave = System.currentTimeMillis();
      try {
         JsonFile.later(this.path(), GSON.toJson(this.data));
      } catch (java.util.ConcurrentModificationException e) {
         this.dirty = true; // Daten wurden gerade geändert: beim nächsten Mal
      } catch (Throwable t) {
         LoggerFactory.getLogger("SkyNet").warn("Could not save " + this.file, t);
      }
   }
}
