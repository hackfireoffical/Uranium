package dev.uranium;

/**
 * On Android the game's threads and distant land's share a few weak cores, and the picture stutters when all of them work at once. So fewer of them work there, and land arrives a little later.
 * Runs before the game reads these. What is given as a Java argument stays. -Duranium.phone=false switches it off.
 */
public final class PhoneTuning {
   private PhoneTuning() {
   }

   public static void apply() {
      if (!System.getProperty("os.version", "").startsWith("Android") || "false".equals(System.getProperty("uranium.phone"))) {
         return;
      }

      int processors = Runtime.getRuntime().availableProcessors();
      // The game's own background threads, which also build the chunks that come into view.
      usually("max.bg.threads", Math.clamp(processors / 2, 2, 4));
      int land = Math.clamp(processors / 2 - 1, 2, 3);
      usually("uranium.distant.threads", land);
      usually("uranium.distant.first", 2);
      usually("uranium.distant.early", 2);
      usually("uranium.distant.calm", land);
      usually("uranium.distant.trees_threads", 1);
      usually("uranium.distant.make_at_once", 2);
      Uranium.LOGGER.info("Phone tuning: {} background threads, {} for distant land", System.getProperty("max.bg.threads"), System.getProperty("uranium.distant.threads"));
   }

   private static void usually(String name, int value) {
      if (System.getProperty(name) == null) {
         System.setProperty(name, Integer.toString(value));
      }
   }
}
