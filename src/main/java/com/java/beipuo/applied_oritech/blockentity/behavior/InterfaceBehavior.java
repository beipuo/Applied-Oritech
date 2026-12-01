package com.java.beipuo.applied_oritech.blockentity.behavior;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import appeng.api.config.Actionable;
import appeng.api.config.Settings;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import appeng.core.definitions.AEItems;
import appeng.helpers.InterfaceLogic;

import com.java.beipuo.applied_oritech.AOConfig;
import com.java.beipuo.applied_oritech.blockentity.grid.AOGridTicker;
import com.java.beipuo.applied_oritech.machine.OritechFluidStorage;
import com.java.beipuo.applied_oritech.machine.OritechMachineLink;
import com.java.beipuo.applied_oritech.machine.OritechMachineMEStorage;
import com.java.beipuo.applied_oritech.machine.OritechMachineStorage;

/**
 * Host-agnostic part of the ME interface upgrade: actively pushes the stocked buffer into the
 * machine, returns machine outputs to the network, persists the auto-return toggle, and handles
 * drops. NBT keys match the original addon.
 */
public final class InterfaceBehavior {
    private final InterfaceBehaviorHost host;
    private final IManagedGridNode node;
    private final IActionSource actionSource;

    private boolean autoReturn = AOConfig.autoReturnOutputsByDefault();

    public InterfaceBehavior(
            InterfaceBehaviorHost host, IManagedGridNode node, IActionSource actionSource) {
        this.host = host;
        this.node = node;
        this.actionSource = actionSource;
    }

    private InterfaceLogic logic() {
        return host.getInterfaceLogic();
    }

    public boolean isAutoReturn() {
        return autoReturn;
    }

    public boolean toggleAutoReturn() {
        autoReturn = !autoReturn;
        host.getBlockEntity().setChanged();
        AOGridTicker.alert(node);
        return autoReturn;
    }

    private Component machineName() {
        return host.getBlockEntity().getBlockState().getBlock().getName();
    }

    /**
     * One round of stocking and auto return, called from the host's grid tick.
     *
     * @return URGENT when anything moved, SLOWER when attached but idle, IDLE when there is
     *         nothing to work with (offline or no machine)
     */
    public TickRateModulation tick() {
        if (!host.isNetworkOnline()) return TickRateModulation.IDLE;

        var link = host.getMachineLink();
        if (link == null) return TickRateModulation.IDLE;
        var moved = autoReturn && returnOutputs(link);
        if (!link.hasInputs() && !link.hasFluids()) {
            return moved
                    ? TickRateModulation.URGENT
                    : autoReturn ? TickRateModulation.SLOWER : TickRateModulation.IDLE;
        }

        var logic = logic();
        var stocked = logic.getStorage();
        MEStorage machine = new OritechMachineStorage(link, machineName());
        if (link.hasFluids()) {
            machine =
                    new OritechMachineMEStorage(
                            machine, new OritechFluidStorage(link.fluidStorage(), machineName()));
        }
        for (int slot = 0; slot < stocked.size(); slot++) {
            var entry = stocked.getStack(slot);
            var configured = logic.getConfig().getStack(slot);
            if (entry == null || configured == null || configured.amount() <= 0) continue;
            var key = entry.what();
            var matches =
                    key.equals(configured.what())
                            || logic.getUpgrades().isInstalled(AEItems.FUZZY_CARD)
                                    && configured
                                            .what()
                                            .fuzzyEquals(
                                                    key,
                                                    logic.getConfigManager()
                                                            .getSetting(Settings.FUZZY_MODE));
            if (!matches) continue;
            var amount = entry.amount();

            // Ask the machine what it would take before removing anything from the buffer.
            var acceptable = machine.insert(key, amount, Actionable.SIMULATE, actionSource);
            if (acceptable <= 0) continue;

            var cost = AOConfig.rfPerTransfer();
            if (!host.hasMachineEnergy(cost)) break;

            var taken = stocked.extract(slot, key, acceptable, Actionable.MODULATE);
            if (taken <= 0) continue;

            var inserted = machine.insert(key, taken, Actionable.MODULATE, actionSource);
            if (inserted < taken) {
                // Return the remainder to the buffer rather than dropping it on the floor.
                stocked.setStack(slot, new GenericStack(key, entry.amount() - inserted));
            }
            if (inserted > 0) {
                host.spendMachineEnergy(cost);
                moved = true;
            }
        }
        return moved ? TickRateModulation.URGENT : TickRateModulation.SLOWER;
    }

    /** @return whether anything was moved into the network */
    private boolean returnOutputs(OritechMachineLink link) {
        var grid = node.getGrid();
        if (grid == null) return false;
        var moved = false;
        var storage = grid.getStorageService().getInventory();
        var energy = grid.getEnergyService();
        var inventory = link.inventory();
        for (var slot : link.outputSlots()) {
            var stack = link.stackInSlot(slot);
            if (stack.isEmpty()) continue;
            var key = AEItemKey.of(stack);
            var accepted =
                    StorageHelper.poweredInsert(
                            energy,
                            storage,
                            key,
                            stack.getCount(),
                            actionSource,
                            Actionable.SIMULATE);
            if (accepted <= 0) continue;
            if (!host.hasMachineEnergy(AOConfig.rfPerTransfer())) break;
            int taken;
            try (var transaction = Transaction.openRoot()) {
                taken =
                        inventory.extract(
                                slot, ItemResource.of(stack), (int) accepted, transaction);
                transaction.commit();
            }
            if (taken <= 0) continue;
            var stored =
                    StorageHelper.poweredInsert(
                            energy, storage, key, taken, actionSource, Actionable.MODULATE);
            if (stored < taken) {
                inventory.set(slot, ItemResource.of(stack), stack.getCount() - (int) stored);
            }
            if (stored > 0) {
                host.spendMachineEnergy(AOConfig.rfPerTransfer());
                moved = true;
            }
        }

        fluidTanks:
        for (var fluids : link.fluidOutputs()) {
            // Oritech's external fluid view only allows extract from output tanks and insert into
            // input
            // tanks, so input tanks are never drained here and a remainder cannot be put back into
            // an
            // output tank. Hence: probe the extractable amount without committing, insert into the
            // network, then extract exactly what the network stored.
            for (var slot = 0; slot < fluids.size(); slot++) {
                FluidResource resource = fluids.getResource(slot);
                if (resource.isEmpty()) continue;
                var key = AEFluidKey.of(resource.toStack(1));
                if (key == null) continue;

                var available = Math.min(fluids.getAmountAsLong(slot), Integer.MAX_VALUE);
                var accepted =
                        StorageHelper.poweredInsert(
                                energy, storage, key, available, actionSource, Actionable.SIMULATE);
                if (accepted <= 0) continue;
                if (!host.hasMachineEnergy(AOConfig.rfPerTransfer())) break fluidTanks;

                int extractable;
                try (var transaction = Transaction.openRoot()) {
                    extractable = fluids.extract(slot, resource, (int) accepted, transaction);
                }
                if (extractable <= 0) continue;

                var stored =
                        StorageHelper.poweredInsert(
                                energy,
                                storage,
                                key,
                                extractable,
                                actionSource,
                                Actionable.MODULATE);
                if (stored <= 0) continue;
                try (var transaction = Transaction.openRoot()) {
                    fluids.extract(slot, resource, (int) stored, transaction);
                    transaction.commit();
                }
                host.spendMachineEnergy(AOConfig.rfPerTransfer());
                moved = true;
            }
        }
        return moved;
    }

    public void save(ValueOutput output) {
        logic().writeToNBT(output);
        output.putBoolean("auto_return", autoReturn);
    }

    public void load(ValueInput input) {
        logic().readFromNBT(input);
        autoReturn = input.getBooleanOr("auto_return", AOConfig.autoReturnOutputsByDefault());
    }

    public void addDrops(List<ItemStack> drops) {
        logic().addDrops(drops);
    }

    public void clearContent() {
        logic().clearContent();
    }
}
