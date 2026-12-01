package com.java.beipuo.applied_oritech.blockentity.grid;

import java.util.Set;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.networking.GridFlags;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IManagedGridNode;
import appeng.me.helpers.BlockEntityNodeListener;
import appeng.me.helpers.IGridConnectedBlockEntity;

/**
 * Owns the AE2 grid node lifecycle for a block entity that cannot extend AE2's own base class:
 * creation, first-tick {@code create}, {@code destroy} on removal/unload, NBT and grid-changed
 * callbacks. The host forwards its lifecycle methods here.
 */
public final class AOGridNodeHelper<H extends BlockEntity & IGridConnectedBlockEntity> {

    /** NBT tag name of the node; kept stable for save compatibility. */
    public static final String TAG_NAME = "ao_node";

    private final H host;
    private final IManagedGridNode node;

    /**
     * @param onGridChanged invoked when the grid this node belongs to changes
     */
    public AOGridNodeHelper(H host, Runnable onGridChanged) {
        this.host = host;
        BlockEntityNodeListener<H> listener =
                new BlockEntityNodeListener<>() {
                    @Override
                    public void onGridChanged(H owner, IGridNode gridNode) {
                        onGridChanged.run();
                    }
                };
        this.node =
                GridHelper.createManagedNode(host, listener)
                        .setVisualRepresentation(host.getBlockState().getBlock())
                        .setTagName(TAG_NAME);
    }

    public AOGridNodeHelper(H host, ItemStack icon, Set<GridFlags> flags, Runnable onGridChanged) {
        this(host, onGridChanged);
        node.setVisualRepresentation(icon);
        node.setFlags(flags.toArray(GridFlags[]::new));
    }

    public IManagedGridNode node() {
        return node;
    }

    /** Makes the node an in-world node so adjacent cables can connect. Opt-in; default is off. */
    public AOGridNodeHelper<H> inWorld(boolean inWorld) {
        node.setInWorldNode(inWorld);
        return this;
    }

    public void setExposedSides(Set<Direction> sides) {
        node.setExposedOnSides(sides);
    }

    /** Call from {@code clearRemoved}. AE2 requires create() in a ticking chunk, never during load. */
    public void onClearRemoved() {
        onClearRemoved(() -> {});
    }

    /** As {@link #onClearRemoved()}, then runs {@code onReady} once the node exists. */
    public void onClearRemoved(Runnable onReady) {
        GridHelper.onFirstTick(
                host,
                be -> {
                    node.create(be.getLevel(), be.getBlockPos());
                    onReady.run();
                });
    }

    /** Call from {@code setRemoved} and {@code onChunkUnloaded}. */
    public void onRemoved() {
        node.destroy();
    }

    public void save(CompoundTag nbt) {
        node.saveToNBT(nbt);
    }

    public void load(CompoundTag nbt) {
        node.loadFromNBT(nbt);
    }
}
