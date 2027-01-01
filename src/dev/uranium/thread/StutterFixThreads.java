package dev.uranium.thread;

/**
 * Keeps chunk generation from occupying nearly every processor thread.
 * This is deliberately a small worker-count policy; Uranium's existing
 * chunk queue and distant-land scheduler continue to decide what runs first.
 */
public final class StutterFixThreads {
   private static final String OVERRIDE = "uranium.stutterfix.chunk_threads";

   private StutterFixThreads() {
   }

   public static int limit(int vanillaThreads) {
      int processors = Math.max(1, Runtime.getRuntime().availableProcessors());
      int requested = defaultThreads(processors);
      String override = System.getProperty(OVERRIDE);

      if (override != null) {
         try {
            int value = Integer.parseInt(override);
            if (value >= 1 && value <= 255) {
               requested = value;
            }
         } catch (NumberFormatException ignored) {
         }
      }

      return Math.max(1, Math.min(vanillaThreads, Math.min(processors, requested)));
   }

   static int defaultThreads(int processors) {
      return processors >= 6 ? processors - 5 : 1;
   }
}
