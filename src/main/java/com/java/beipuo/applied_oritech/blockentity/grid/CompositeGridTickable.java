package com.java.beipuo.applied_oritech.blockentity.grid;

import appeng.api.networking.IGridNode;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;

/**
 * Runs an AE2 logic ticker and our {@link AOGridTicker} on one node.
 *
 * <p>Request: min of the minimum rates, max of the maximum rates, sleeping only if both want to.
 * Result: the more urgent modulation ({@code URGENT > FASTER > SAME > SLOWER > IDLE > SLEEP},
 * which is the enum's ordinal order).
 *
 * <p>The logic ticker is called at the combined rate, so it may run while it would otherwise sleep.
 * Both AE2 tickers handle that: with nothing to do they return {@code SLEEP} after a cheap check.
 */
public final class CompositeGridTickable implements IGridTickable {
    private final AOGridTicker ours;
    private final IGridTickable logic;

    public CompositeGridTickable(AOGridTicker ours, IGridTickable logic) {
        this.ours = ours;
        this.logic = logic;
    }

    public AOGridTicker ours() {
        return ours;
    }

    public IGridTickable logic() {
        return logic;
    }

    @Override
    public TickingRequest getTickingRequest(IGridNode node) {
        var a = logic.getTickingRequest(node);
        var b = ours.getTickingRequest(node);
        var min = Math.min(a.minTickRate(), b.minTickRate());
        var max = Math.max(a.maxTickRate(), b.maxTickRate());
        var initial =
                Math.max(min, Math.min(max, Math.min(a.initialTickRate(), b.initialTickRate())));
        return new TickingRequest(min, max, a.isSleeping() && b.isSleeping(), initial);
    }

    @Override
    public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
        var a = logic.tickingRequest(node, ticksSinceLastCall);
        var b = ours.tickingRequest(node, ticksSinceLastCall);
        return a.ordinal() >= b.ordinal() ? a : b;
    }
}
