package net.skynet.common;

import java.util.List;

public interface DropLike {
   String name();

   int rank();

   String fixedId();

   String fallback();

   String coflId();

   List<String> coflIds();

   int reelWeight();
}
