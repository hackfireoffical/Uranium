package dev.uranium.client.distant;

import dev.uranium.Uranium;
import dev.uranium.mixin.UraniumMixinPlugin;
import dev.uranium.module.Choices;
import dev.uranium.thread.StutterFixThreads;
import java.io.IOException;

public final class Workload {
   public static final int USUAL = 100;
   private static final int[] STEPS = new int[]{25, 50, 75, 100};
   private static final String NAME = "distant.processor";
   private static final Choices CHOICES = UraniumMixinPlugin.states().choices();
   private static int percent = Math.clamp(CHOICES.number("distant.processor", 100), 1, 100);

   private Workload() {
   }

   static int limit(int threads) {
      int wanted = LandWorkers.share(threads, percent);
      return UraniumMixinPlugin.states().isOn("threads.stutter_fix") ? StutterFixThreads.limitDistantLand(wanted) : wanted;
   }

   public static int percent() {
      return percent;
   }

   public static int steps() {
      return STEPS.length;
   }

   public static int step() {
      int best = 0;

      for (int i = 1; i < STEPS.length; i++) {
         if (Math.abs(STEPS[i] - percent) < Math.abs(STEPS[best] - percent)) {
            best = i;
         }
      }

      return best;
   }

   public static void choose(int step) {
      if (percent != STEPS[step]) {
         percent = STEPS[step];

         try {
            CHOICES.setNumber("distant.processor", percent);
         } catch (IOException e) {
            Uranium.LOGGER.error("Could not save how much of the processor distant land may use", e);
         }
      }
   }
}
