package dev.uranium.mixin.threads.stutter_fix;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.thread.StutterFixThreads;
import java.lang.Thread.UncaughtExceptionHandler;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinPool.ForkJoinWorkerThreadFactory;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Applies the StutterFix worker budget to Minecraft's main chunk worker pool. */
@Mixin(Util.class)
abstract class UtilMixin {
   @WrapOperation(method = "makeExecutor", at = @At(value = "NEW", target = "java/util/concurrent/ForkJoinPool"))
   private static ForkJoinPool uranium$limitChunkWorkers(
      int count, ForkJoinWorkerThreadFactory factory, UncaughtExceptionHandler handler, boolean async,
      Operation<ForkJoinPool> original
   ) {
      return original.call(StutterFixThreads.limit(count), factory, handler, async);
   }
}
