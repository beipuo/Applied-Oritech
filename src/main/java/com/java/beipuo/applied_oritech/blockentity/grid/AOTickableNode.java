package com.java.beipuo.applied_oritech.blockentity.grid;

/** Added to AE2's {@code ManagedGridNode} by {@code ManagedGridNodeMixin}. */
public interface AOTickableNode {
    /**
     * Registers {@code ticker} as the node's {@code IGridTickable} and routes every later
     * {@code IGridTickable} registration into {@link AOGridTicker#setDelegate}. Must be called before
     * any AE2 logic object is constructed on the node.
     */
    void appliedOritech$installTicker(AOGridTicker ticker);
}
