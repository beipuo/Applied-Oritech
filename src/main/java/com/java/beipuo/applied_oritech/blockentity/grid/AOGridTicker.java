package com.java.beipuo.applied_oritech.blockentity.grid;

import java.util.function.Supplier;

import appeng.api.networking.IGridNode;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;

/**
 * This mod's own {@link IGridTickable} service. Every ME block registers one on its main node.
 *
 * <p>AE2's {@code InterfaceLogic} and {@code PatternProviderLogic} register their own ticker on the
 * same node, and {@code ManagedGridNode#addService} silently overwrites a service of the same
 * class. {@code ManagedGridNodeMixin} therefore merges the two into a {@link CompositeGridTickable}
 * whenever one side is an {@code AOGridTicker}, regardless of registration order.
 *
 * <p>The ticker never asks to sleep: hosts poll Oritech machines, which have no way to notify us,
 * so idle hosts slow down to {@link #MAX_RATE} instead.
 */
public final class AOGridTicker implements IGridTickable {
    public static final int MIN_RATE = 5;
    public static final int MAX_RATE = 40;

    private final Supplier<TickRateModulation> work;

    public AOGridTicker(Supplier<TickRateModulation> work) {
        this.work = work;
    }

    @Override
    public TickingRequest getTickingRequest(IGridNode node) {
        return new TickingRequest(MIN_RATE, MAX_RATE, false);
    }

    @Override
    public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
        return work.get();
    }
}
