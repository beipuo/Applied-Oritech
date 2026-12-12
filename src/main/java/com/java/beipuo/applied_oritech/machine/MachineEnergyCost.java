package com.java.beipuo.applied_oritech.machine;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.level.block.entity.BlockEntity;

import rearth.oritech.api.transfer.energy.DynamicEnergyStorage;
import rearth.oritech.util.MachineAddonController;

/**
 * The Oritech RF charged from a machine's own buffer for each transfer ({@code rfPerTransfer}).
 *
 * <p>Some machines do not keep a general-purpose buffer. The Atomic Forge sizes its buffer to the
 * exact energy of the recipe it is running and shrinks it to a capacity of 1 RF while idle, so
 * charging it per transfer can never succeed: pattern inputs are never pushed and results are never
 * returned. A machine whose buffer cannot hold the cost at all is therefore not charged.
 */
public final class MachineEnergyCost {
    private MachineEnergyCost() {}

    /** Whether {@code cost} can be paid now (or is waived for this machine). */
    public static boolean canPay(@Nullable MachineAddonController machine, long cost) {
        if (machine == null) return false;
        if (cost <= 0) return true;
        var storage = machine.getStorageForAddon();
        if (storage == null) return false;
        return isWaived(storage, cost) || storage.energy >= cost;
    }

    /** Takes {@code cost} from the machine's buffer; false (and nothing taken) if it can't pay. */
    public static boolean pay(@Nullable MachineAddonController machine, long cost) {
        if (!canPay(machine, cost)) return false;
        if (cost <= 0) return true;
        var storage = machine.getStorageForAddon();
        if (isWaived(storage, cost)) return true;
        storage.set(storage.energy - cost);
        if (machine instanceof BlockEntity entity) entity.setChanged();
        return true;
    }

    private static boolean isWaived(DynamicEnergyStorage storage, long cost) {
        return storage.capacity < cost;
    }
}
