package dev.uranium.thread;

import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;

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
      if (FabricLoader.getInstance().getEnvironmentType() != EnvType.CLIENT) {
         return vanillaThreads;
      }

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

   /** Keeps distant-land workers from competing with chunk workers on small processors. */
   public static int limitDistantLand(int wantedThreads) {
      int processors = Math.max(1, Runtime.getRuntime().availableProcessors());
      return processors <= 8 ? Math.min(wantedThreads, Math.max(1, processors / 4)) : wantedThreads;
   }

   static int defaultThreads(int processors) {
      return processors >= 6 ? processors - 5 : 1;
   }
}
