package net.skynet.compat;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/** 26.4: Ersatz für SharedSuggestionProvider.suggest(Iterable, builder). */
public final class Sugg {
   private Sugg() {
   }
   public static CompletableFuture<Suggestions> suggest(java.util.stream.Stream<String> names, SuggestionsBuilder b) {
      return suggest(names::iterator, b);
   }


   public static CompletableFuture<Suggestions> suggest(Iterable<String> names, SuggestionsBuilder b) {
      String rem = b.getRemaining().toLowerCase(Locale.ROOT);
      for (String n : names) {
         if (n.toLowerCase(Locale.ROOT).startsWith(rem)) {
            b.suggest(n);
         }
      }
      return b.buildFuture();
   }
}
