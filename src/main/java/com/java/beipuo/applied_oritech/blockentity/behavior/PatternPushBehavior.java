package com.java.beipuo.applied_oritech.blockentity.behavior;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.helpers.patternprovider.PatternProviderLogic;

import com.java.beipuo.applied_oritech.AOConfig;
import com.java.beipuo.applied_oritech.machine.OritechMachineLink;

/**
 * Host-agnostic part of the ME pattern provider upgrade: lazy pattern init, the auto-return output
 * sweep, persistence of the toggle and custom name, and drops. NBT keys match the original addon.
 */
public final class PatternPushBehavior {
    private final PatternBehaviorHost host;
    private final IActionSource actionSource;

    private boolean autoReturn = AOConfig.autoReturnOutputsByDefault();
    private boolean patternsInitialised;
    @Nullable private Component customName;

    public PatternPushBehavior(PatternBehaviorHost host, IActionSource actionSource) {
        this.host = host;
        this.actionSource = actionSource;
    }

    private PatternProviderLogic logic() {
        return host.getLogic();
    }

    public boolean isAutoReturn() {
        return autoReturn;
    }

    public boolean toggleAutoReturn() {
        autoReturn = !autoReturn;
        host.getBlockEntity().setChanged();
        return autoReturn;
    }

    @Nullable
    public Component getCustomName() {
        return customName;
    }

    public void setCustomName(@Nullable Component name) {
        customName = name;
        var be = host.getBlockEntity();
        be.setChanged();
        var level = be.getLevel();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(
                    be.getBlockPos(), be.getBlockState(), be.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Decode the patterns loaded from disk when the host's grid node is ready. */
    public void ensurePatternsInitialised() {
        if (!patternsInitialised) {
            patternsInitialised = true;
            logic().updatePatterns();
        }
    }

    public TickRateModulation tick() {
        if (!autoReturn || !host.isNetworkOnline()) return TickRateModulation.IDLE;
        var link = host.getMachineLink();
        if (link == null) return TickRateModulation.IDLE;
        return returnOutputs(link) ? TickRateModulation.URGENT : TickRateModulation.SLOWER;
    }

    private boolean returnOutputs(OritechMachineLink link) {
        var returns = logic().getReturnInv();
        var inventory = link.inventory();
        var moved = false;

        for (var slot : link.outputSlots()) {
            var stack = link.stackInSlot(slot);
            if (stack.isEmpty()) continue;

            var key = AEItemKey.of(stack);
            if (key == null) continue;

            var accepted = returns.insert(key, stack.getCount(), Actionable.SIMULATE, actionSource);
            if (accepted <= 0) continue;

            if (!host.spendMachineEnergy(AOConfig.rfPerTransfer())) break;

            int taken;
            try (var transaction = Transaction.openRoot()) {
                taken =
                        inventory.extract(
                                slot, ItemResource.of(stack), (int) accepted, transaction);
                transaction.commit();
            }
            if (taken <= 0) continue;
            // The local AE2 buffer persists overflow and notifies crafting-lock tracking on return.
            var stored = returns.insert(key, taken, Actionable.MODULATE, actionSource);
            if (stored < taken) {
                inventory.set(slot, ItemResource.of(stack), stack.getCount() - (int) stored);
            }
            moved |= stored > 0;
        }

        fluidTanks:
        for (var fluids : link.fluidOutputs()) {
            for (var slot = 0; slot < fluids.size(); slot++) {
                FluidResource resource = fluids.getResource(slot);
                if (resource.isEmpty()) continue;
                var key = AEFluidKey.of(resource.toStack(1));
                if (key == null) continue;

                var available = Math.min(fluids.getAmountAsLong(slot), Integer.MAX_VALUE);
                var accepted = returns.insert(key, available, Actionable.SIMULATE, actionSource);
                if (accepted <= 0) continue;
                var cost = AOConfig.rfPerTransfer();
                if (!host.hasMachineEnergy(cost)) break fluidTanks;

                int extractable;
                try (var transaction = Transaction.openRoot()) {
                    extractable = fluids.extract(slot, resource, (int) accepted, transaction);
                }
                if (extractable <= 0) continue;

                try (var transaction = Transaction.openRoot()) {
                    returns.updateSnapshots(transaction);
                    returns.beginBatch();
                    try {
                        var stored =
                                returns.insert(key, extractable, Actionable.MODULATE, actionSource);
                        if (stored <= 0) continue;
                        var taken = fluids.extract(slot, resource, (int) stored, transaction);
                        if (taken != stored) continue;
                        if (!host.spendMachineEnergy(cost)) break fluidTanks;
                    } finally {
                        returns.endBatchSuppressed();
                    }
                    transaction.commit();
                    moved = true;
                }
            }
        }
        return moved;
    }

    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        if (customName != null)
            output.store("CustomName", ComponentSerialization.CODEC, customName);
        return output.buildResult();
    }

    public void save(ValueOutput output) {
        logic().writeToNBT(output);
        output.putBoolean("auto_return", autoReturn);
        if (customName != null)
            output.store("CustomName", ComponentSerialization.CODEC, customName);
    }

    public void load(ValueInput input) {
        logic().readFromNBT(input);
        autoReturn = input.getBooleanOr("auto_return", AOConfig.autoReturnOutputsByDefault());
        customName = input.read("CustomName", ComponentSerialization.CODEC).orElse(null);
    }

    public void addDrops(List<ItemStack> drops) {
        logic().addDrops(drops);
    }

    public void clearContent() {
        logic().clearContent();
    }
}
