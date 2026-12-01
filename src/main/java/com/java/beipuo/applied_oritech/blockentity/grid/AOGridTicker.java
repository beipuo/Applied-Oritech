package com.java.beipuo.applied_oritech.blockentity.grid;

import org.jetbrains.annotations.Nullable;

import appeng.api.networking.IGridNode;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;

/**
 * The single {@link IGridTickable} service on every node of this mod.
 *
 * <p>AE2 keeps one service per class on a node, and {@code ManagedGridNode#addService} silently
 * overwrites a duplicate ({@code ClassToInstanceMap#putInstance}). {@code InterfaceLogic} and
 * {@code PatternProviderLogic} register their own ticker from their constructors, so registering ours
 * next to theirs would drop one of the two. Instead this composite is installed before the logic is
 * created, and {@code ManagedGridNodeMixin} diverts the logic's later {@code addService} call into
 * {@link #setDelegate}. Each grid tick then runs the logic's ticker and our own work.
 *
 * <p>Our own part never sleeps (it falls back to {@link TickRateModulation#IDLE}), because it has to
 * poll the Oritech machine, which sends no events. {@code TickManagerServiceMixin} therefore ignores
 * the direct {@code sleepDevice} calls {@code InterfaceLogic} makes when its plan becomes empty.
 */
public final class AOGridTicker implements IGridTickable {
    /** Bounds of our own work, in ticks. */
    public static final int MIN_RATE = 5;

    public static final int MAX_RATE = 40;

    /** Our own periodic work. */
    @FunctionalInterface
    public interface Work {
        TickRateModulation tick(IGridNode node, int ticksSinceLastCall);
    }

    private final Work work;
    @Nullable private IGridTickable delegate;

    public AOGridTicker(Work work) {
        this.work = work;
    }

    /** Receives the AE2 logic's own ticker (see {@code ManagedGridNodeMixin}). */
    public void setDelegate(IGridTickable delegate) {
        this.delegate = delegate;
    }

    /** Our part keeps polling the machine, so explicit sleep requests are refused. */
    public boolean canSleep() {
        return false;
    }

    @Override
    public TickingRequest getTickingRequest(IGridNode node) {
        if (delegate == null) return new TickingRequest(MIN_RATE, MAX_RATE, canSleep());
        var other = delegate.getTickingRequest(node);
        return new TickingRequest(
                Math.min(MIN_RATE, other.minTickRate()),
                Math.max(MAX_RATE, other.maxTickRate()),
                canSleep() && other.isSleeping());
    }

    @Override
    public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
        var other = delegate == null ? null : delegate.tickingRequest(node, ticksSinceLastCall);
        var own = work.tick(node, ticksSinceLastCall);
        return other == null ? own : moreUrgent(own, other);
    }

    /** Enum order is SLEEP, IDLE, SLOWER, SAME, FASTER, URGENT: a higher ordinal is more urgent. */
    static TickRateModulation moreUrgent(TickRateModulation a, TickRateModulation b) {
        return a.ordinal() >= b.ordinal() ? a : b;
    }

    /** Asks AE2 to tick this node on the next game tick. No-op while the node is not on a grid. */
    public static void alert(IManagedGridNode node) {
        node.ifPresent((grid, gridNode) -> grid.getTickManager().alertDevice(gridNode));
    }
}
