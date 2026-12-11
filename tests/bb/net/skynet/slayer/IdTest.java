package net.skynet.slayer;
import java.nio.file.*; import java.util.*;
public class IdTest { public static void main(String[] a) throws Exception {
 Set<String> bz = new HashSet<>(); for (String l : Files.readAllLines(Path.of(a[0]))) bz.add(l.split("\t")[0]);
 for (SlayerType t : SlayerType.values()) for (SlayerType.DropInfo d : t.allDrops()) {
  String id = SkyItems.idOf(d); System.out.println(t + "\t" + d.name() + "\t" + id + "\t" + (bz.contains(id) ? "BZ" : "-") + "\t" + d.coflIds());
 }
}}
