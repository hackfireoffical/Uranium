package dev.uranium.client.distant;

import dev.uranium.Uranium;
import dev.uranium.distant.KnownLand;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

/**
 * Makes the chunks around the player for distant land while it is on, nearest first, so nobody has to fly there. Only in the game's own worlds: a server's chunks can't be made here.
 * The render thread only counts and hands over, the server's thread does the rest.
 */
final class LandMaker {
   /** In chunks. Below 0: only where the seed alone shows no far land, as in a flat world. 0 switches it off. */
   private static final int RADIUS = Integer.getInteger("uranium.distant.make_radius", -1);
   private static final int AT_ONCE = Math.max(1, Integer.getInteger("uranium.distant.make_at_once", Math.max(2, Runtime.getRuntime().availableProcessors() / 2)));
   /** A tick longer than this means that the server is late. */
   private static final long LATE = 45_000_000L;
   private static final int LOOKS = 32;
   private final ClientLevel level;
   private final KnownLand known;
   private final AtomicInteger busy = new AtomicInteger();
   private volatile boolean closed;
   private int centerX;
   private int centerZ;
   /** The place in the spiral: ring, and the step on it. */
   private int ring;
   private int step;

   LandMaker(ClientLevel level, KnownLand known) {
      this.level = level;
      this.known = known;
   }

   /** On the render thread, every frame. */
   void update(int x, int z) {
      IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
      int wanted = RADIUS >= 0 || server == null ? RADIUS : isSeedless(server) ? 64 : 0;
      int radius = Math.min(wanted, Range.blocks() / 16);
      if (server == null || radius <= 0 || this.closed || Minecraft.getInstance().isPaused()) {
         return;
      }

      // Starts over near the player, what is known by now is passed quickly.
      if (Math.max(Math.abs(x - this.centerX), Math.abs(z - this.centerZ)) > 4) {
         this.centerX = x;
         this.centerZ = z;
         this.ring = 0;
         this.step = 0;
      }

      if (server.getAverageTickTimeNanos() > LATE || isMemoryShort()) {
         return;
      }

      for (int i = 0; i < LOOKS && this.busy.get() < AT_ONCE && this.ring <= radius; i++) {
         int side = 2 * this.ring;
         int along = side == 0 ? 0 : this.step % side;
         int edge = side == 0 ? 0 : this.step / side;
         int chunkX = this.centerX + switch (edge) {
            case 0 -> -this.ring + along;
            case 1 -> this.ring;
            case 2 -> this.ring - along;
            default -> -this.ring;
         };
         int chunkZ = this.centerZ + switch (edge) {
            case 0 -> -this.ring;
            case 1 -> -this.ring + along;
            case 2 -> this.ring;
            default -> this.ring - along;
         };

         if (++this.step >= Math.max(1, 4 * side)) {
            this.step = 0;
            this.ring++;
         }

         if (!this.known.isSeen(0, chunkX * 16, chunkZ * 16)) {
            this.make(server, chunkX, chunkZ);
         }
      }
   }

   private boolean isSeedless(IntegratedServer server) {
      ServerLevel real = server.getLevel(this.level.dimension());
      return real != null && !(real.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator);
   }

   void close() {
      this.closed = true;
   }

   private void make(IntegratedServer server, int x, int z) {
      this.busy.incrementAndGet();
      server.execute(() -> {
         boolean isAsked = false;

         try {
            ServerLevel real = this.closed ? null : server.getLevel(this.level.dimension());
            if (real == null) {
               return;
            }

            ServerChunkCache chunks = real.getChunkSource();
            ChunkPos pos = new ChunkPos(x, z);
            chunks.addTicketAndLoadWithRadius(TicketType.FORCED, pos, 0).whenCompleteAsync((done, error) -> {
               try {
                  LevelChunk chunk = error == null ? chunks.getChunkNow(x, z) : null;
                  if (chunk != null && !this.closed) {
                     this.known.remember(chunk, real.getSeaLevel());
                  }
               } finally {
                  chunks.removeTicketWithRadius(TicketType.FORCED, pos, 0);
                  this.busy.decrementAndGet();
               }
            }, server);
            isAsked = true;
         } catch (RuntimeException e) {
            this.closed = true;
            Uranium.LOGGER.error("Distant land stops making chunks", e);
         } finally {
            if (!isAsked) {
               this.busy.decrementAndGet();
            }
         }
      });
   }

   private static boolean isMemoryShort() {
      Runtime runtime = Runtime.getRuntime();
      return runtime.maxMemory() - runtime.totalMemory() + runtime.freeMemory() < runtime.maxMemory() / 6L;
   }
}
