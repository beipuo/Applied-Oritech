package com.java.beipuo.applied_oritech.blockentity.behavior;

import java.util.List;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import appeng.api.config.Actionable;
import appeng.api.config.Settings;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import appeng.core.definitions.AEItems;
import appeng.helpers.InterfaceLogic;

import com.java.beipuo.applied_oritech.AOConfig;
import com.java.beipuo.applied_oritech.machine.OritechFluidStorage;
import com.java.beipuo.applied_oritech.machine.OritechMachineLink;
import com.java.beipuo.applied_oritech.machine.OritechMachineMEStorage;
import com.java.beipuo.applied_oritech.machine.OritechMachineStorage;
import com.java.beipuo.applied_oritech.machine.OritechOutputTransfer;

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
        return autoReturn;
    }

    private Component machineName() {
        return host.getBlockEntity().getBlockState().getBlock().getName();
    }

    /**
     * One unit of transfer work, run from the host's AE2 grid ticker.
     *
     * @return {@code IDLE} when offline, unattached or there is nothing that could be moved;
     *         {@code FASTER} when something moved; {@code SLOWER} otherwise
     */
    public TickRateModulation tick() {
        if (!host.isNetworkOnline()) return TickRateModulation.IDLE;

        var link = host.getMachineLink();
        if (link == null) return TickRateModulation.IDLE;
        var canStock = link.hasInputs() || link.hasFluids();
        if (!autoReturn && !canStock) return TickRateModulation.IDLE;

        var moved = autoReturn && returnOutputs(link);
        if (canStock) moved |= stockMachine(link);
        return moved ? TickRateModulation.FASTER : TickRateModulation.SLOWER;
    }

    /** Pushes the stocked buffer into the machine. @return true when anything was inserted */
    private boolean stockMachine(OritechMachineLink link) {
        var moved = false;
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

            if (!host.hasMachineEnergy(AOConfig.rfPerTransfer())) break;

            var taken = stocked.extract(slot, key, acceptable, Actionable.MODULATE);
            if (taken <= 0) continue;

            var inserted = machine.insert(key, taken, Actionable.MODULATE, actionSource);
            if (inserted > 0) {
                host.spendMachineEnergy(AOConfig.rfPerTransfer());
                moved = true;
            }
            if (inserted < taken) {
                // Return the remainder to the buffer rather than dropping it on the floor.
                stocked.setStack(slot, new GenericStack(key, entry.amount() - inserted));
            }
        }
        return moved;
    }

    private boolean returnOutputs(OritechMachineLink link) {
        var grid = node.getGrid();
        if (grid == null) return false;
        return OritechOutputTransfer.sweep(
                link,
                (key, amount, mode) ->
                        StorageHelper.poweredInsert(
                                grid.getEnergyService(),
                                grid.getStorageService().getInventory(),
                                key,
                                amount,
                                actionSource,
                                mode),
                () -> host.hasMachineEnergy(AOConfig.rfPerTransfer()),
                () -> host.spendMachineEnergy(AOConfig.rfPerTransfer()));
    }

    public void save(CompoundTag nbt, HolderLookup.Provider registries) {
        logic().writeToNBT(nbt, registries);
        nbt.putBoolean("auto_return", autoReturn);
    }

    public void load(CompoundTag nbt, HolderLookup.Provider registries) {
        logic().readFromNBT(nbt, registries);
        autoReturn =
                nbt.contains("auto_return")
                        ? nbt.getBoolean("auto_return")
                        : AOConfig.autoReturnOutputsByDefault();
    }

    public void addDrops(List<ItemStack> drops) {
        logic().addDrops(drops);
    }

    public void clearContent() {
        logic().clearContent();
    }
}
