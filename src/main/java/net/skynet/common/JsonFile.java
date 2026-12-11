package net.skynet.common;

import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.slf4j.LoggerFactory;

/**
 * Sicheres Speichern der Config-Dateien.
 * write(): erst in .tmp schreiben, dann atomar ersetzen – ein Absturz beim Speichern kann die Datei nicht mehr zerstören.
 * broken(): unlesbare Datei als .broken-<Zeit> sichern, bevor sie mit Standardwerten überschrieben würde (sonst wäre z. B. der Drop-Verlauf weg).
 */
public final class JsonFile {
   private JsonFile() {
   }

   public static synchronized void write(Path file, String json) throws Exception {
      Files.createDirectories(file.getParent());
      Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
      Files.writeString(tmp, json, StandardCharsets.UTF_8);

      try {
         Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      } catch (AtomicMoveNotSupportedException e) {
         Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
      }
   }

   public static void broken(Path file, Throwable t) {
      try {
         if (Files.exists(file) && Files.size(file) > 0L) {
            Path b = file.resolveSibling(file.getFileName() + ".broken-" + System.currentTimeMillis());
            Files.copy(file, b, StandardCopyOption.REPLACE_EXISTING);
            LoggerFactory.getLogger("SkyNet").warn("{} unreadable, backup saved as {}", file.getFileName(), b.getFileName(), t);
         }
      } catch (Exception e) {
      }
   }
}
