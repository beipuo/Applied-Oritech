package com.java.beipuo.applied_oritech.machine;

import java.util.List;
import java.util.function.BooleanSupplier;

import appeng.api.config.Actionable;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;

import rearth.oritech.api.fluid.FluidApi;

import dev.architectury.fluid.FluidStack;

public final class OritechOutputTransfer {
    private OritechOutputTransfer() {}

    @FunctionalInterface
    public interface Insert {
        long insert(AEKey key, long amount, Actionable mode);
    }

    /**
     * Moves the machine's item and fluid outputs into {@code target}, paying energy per transfer.
     *
     * @return true when anything was moved
     */
    public static boolean sweep(
            OritechMachineLink link,
            Insert target,
            BooleanSupplier hasEnergy,
            Runnable spendEnergy) {
        var moved = new boolean[1];
        var inventory = link.inventory();
        for (var slot : link.outputSlots()) {
            var stack = inventory.getStackInSlot(slot).copy();
            if (stack.isEmpty()) continue;
            var key = AEItemKey.of(stack);
            var accepted = target.insert(key, stack.getCount(), Actionable.SIMULATE);
            if (accepted <= 0) continue;
            if (!hasEnergy.getAsBoolean()) return moved[0];
            var taken = inventory.extractFromSlot(key.toStack((int) accepted), slot, false);
            if (taken <= 0) continue;
            var stored = target.insert(key, taken, Actionable.MODULATE);
            if (stored < taken) {
                inventory.setStackInSlot(
                        slot, stack.copyWithCount(stack.getCount() - (int) stored));
            }
            inventory.update();
            if (stored > 0) {
                spendEnergy.run();
                moved[0] = true;
            }
        }
        for (var fluids : link.fluidOutputs()) {
            if (!sweepFluids(fluids, target, hasEnergy, spendEnergy, moved)) break;
        }
        return moved[0];
    }

    /** @return false when energy ran out and the whole sweep should stop */
    private static boolean sweepFluids(
            FluidApi.FluidStorage fluids,
            Insert target,
            BooleanSupplier hasEnergy,
            Runnable spendEnergy,
            boolean[] moved) {
        if (!fluids.supportsExtraction()) return true;
        for (var stack : List.copyOf(fluids.getContent())) {
            if (stack.isEmpty()) continue;
            var key = AEFluidKey.of(stack.getFluid());
            var accepted = target.insert(key, stack.getAmount(), Actionable.SIMULATE);
            if (accepted <= 0) continue;
            if (!hasEnergy.getAsBoolean()) return false;
            var request = FluidStack.create(stack.getFluid(), accepted);
            var extractable = fluids.extract(request, true);
            if (extractable <= 0) continue;
            var stored = target.insert(key, extractable, Actionable.MODULATE);
            if (stored <= 0) continue;
            fluids.extract(FluidStack.create(stack.getFluid(), stored), false);
            fluids.update();
            spendEnergy.run();
            moved[0] = true;
        }
        return true;
    }
}
