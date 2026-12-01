package com.java.beipuo.applied_oritech.blockentity.grid;

import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.ticking.IGridTickable;

/** Helpers around {@link AOGridTicker}. */
public final class AOGridTicking {
    private AOGridTicking() {}

    /** Asks the grid to tick this node's {@link IGridTickable} as soon as possible. */
    public static void alert(IManagedGridNode node) {
        node.ifPresent((grid, gridNode) -> grid.getTickManager().alertDevice(gridNode));
    }

    /**
     * Runs {@code task} on the server thread at the next task poll, if the block entity is still
     * in place. Used for block-state writes triggered from places where a nested
     * {@code setBlock} is unsafe (inside {@code setBlockState}) or from grid callbacks.
     */
    public static void defer(BlockEntity be, Runnable task) {
        if (!(be.getLevel() instanceof ServerLevel level)) return;
        var server = level.getServer();
        var pos = be.getBlockPos();
        server.tell(
                new TickTask(
                        server.getTickCount(),
                        () -> {
                            if (!be.isRemoved()
                                    && level.isLoaded(pos)
                                    && level.getBlockEntity(pos) == be) task.run();
                        }));
    }

    /**
     * Called for every {@code addService} on a managed node. Merges an AE2 logic ticker and an
     * {@link AOGridTicker} into one {@link CompositeGridTickable}; anything else is left as AE2
     * would store it (last write wins).
     */
    public static Object mergeService(Class<?> type, Object existing, Object added) {
        if (type != IGridTickable.class || existing == null || existing == added) return added;
        if (added instanceof AOGridTicker ours && existing instanceof IGridTickable logic) {
            if (logic instanceof CompositeGridTickable composite)
                return new CompositeGridTickable(ours, unwrapLogic(composite));
            return new CompositeGridTickable(ours, logic);
        }
        if (added instanceof IGridTickable logic) {
            if (existing instanceof AOGridTicker ours)
                return new CompositeGridTickable(ours, logic);
            if (existing instanceof CompositeGridTickable composite)
                return new CompositeGridTickable(composite.ours(), logic);
        }
        return added;
    }

    private static IGridTickable unwrapLogic(CompositeGridTickable composite) {
        return composite.logic();
    }
}
