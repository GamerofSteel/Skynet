package net.skynet.common;

import java.util.function.Consumer;

public final class SpinHooks {
   public static volatile Consumer<String> onStart = k -> {};
   public static volatile Runnable onEnd = () -> {};

   private SpinHooks() {
   }

   public static void start(String kind) {
      try {
         onStart.accept(kind);
      } catch (Throwable var2) {
      }
   }

   public static void end() {
      try {
         onEnd.run();
      } catch (Throwable var1) {
      }
   }
}
