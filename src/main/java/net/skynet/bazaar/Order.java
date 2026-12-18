package net.skynet.bazaar;

/** Eine eigene Bazaar-Order, gelesen aus dem Order-Menü oder aus dem Chat. */
public final class Order {
   public boolean sell;
   public String name = "";
   /** Preis je Stück; 0 = unbekannt */
   public double price;
   /** Unsicherheit des Preises (aus gerundeten Chat-Summen), 0 = exakt */
   public double err;
   public long amount;
   /** gefüllte Menge (bei „1.2k“ gerundet) */
   public long filled;
   public long claimed;
   /** abholbare Menge laut Menü */
   public long toClaim;
   public boolean done;
   public boolean expired;
   /** Besitzer im Co-op-Menü, "" = eigene */
   public String owner = "";
   /** ab wann die Order sicher existiert */
   public long since;
   public long seen;
   /** schon gemeldet, dass jemand besser bietet */
   public boolean alerted;

   transient Verdict verdict;

   public boolean own() {
      return this.owner == null || this.owner.isEmpty();
   }

   public double eps() {
      return 0.04 + this.err;
   }

   boolean samePrice(double p, double e) {
      return this.price <= 0.0 || p <= 0.0 || Math.abs(this.price - p) <= this.eps() + e;
   }

   /** gefüllte Menge inkl. Live-Schätzung aus dem Orderbuch */
   public long shownFilled() {
      if (this.done) {
         return this.amount;
      }
      long f = Math.max(this.filled, this.claimed);
      return this.verdict != null && this.verdict.liveFilled() > f ? Math.min(this.amount, this.verdict.liveFilled()) : f;
   }

   public boolean estimated() {
      return !this.done && this.verdict != null && this.verdict.liveFilled() > Math.max(this.filled, this.claimed);
   }

   public double progress() {
      return this.amount <= 0 ? 0.0 : Math.min(1.0, this.shownFilled() / (double)this.amount);
   }

   public Status status() {
      return this.done ? Status.FILLED : (this.expired ? Status.EXPIRED : (this.verdict == null ? Status.UNKNOWN : this.verdict.status()));
   }

   public enum Status {
      FILLED, EXPIRED, BEHIND, MATCHED, TOP, GONE, WAIT, UNKNOWN
   }

   /** best = bester fremder Preis, ahead = Menge vor der eigenen Order, liveFilled = -1 wenn nicht ablesbar */
   public record Verdict(Status status, double best, long ahead, long liveFilled) {
   }
}
