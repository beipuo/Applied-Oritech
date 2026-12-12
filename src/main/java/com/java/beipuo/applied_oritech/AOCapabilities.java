package com.java.beipuo.applied_oritech;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

import appeng.api.AECapabilities;
import appeng.api.storage.MEStorage;

import rearth.oritech.block.blocks.addons.MachineAddonBlock;
import rearth.oritech.block.entity.MachineCoreEntity;
import rearth.oritech.block.entity.addons.AddonBlockEntity;
import rearth.oritech.init.BlockEntitiesContent;
import rearth.oritech.util.MachineAddonController;

import com.java.beipuo.applied_oritech.blockentity.AOGridAddonBlockEntity;
import com.java.beipuo.applied_oritech.blockentity.MEPatternProviderAddonBlockEntity;
import com.java.beipuo.applied_oritech.blockentity.core.MECoreBlockEntity;
import com.java.beipuo.applied_oritech.compat.extendedae.ExtendedAEContent;
import com.java.beipuo.applied_oritech.machine.OritechFluidStorage;
import com.java.beipuo.applied_oritech.machine.OritechMachineMEStorage;
import com.java.beipuo.applied_oritech.machine.OritechPatternInputStorage;

/**
 * Capability wiring. This is where the bridge is actually made.
 *
 * <p>Two main registrations (the dock also passes its machine's energy through):
 *
 * <ol>
 * <li>The dock advertises {@code IN_WORLD_GRID_NODE_HOST}, which is what lets ME cables see and
 * connect to it. Nothing else in this mod exposes a node in-world.
 *
 * <li>Oritech blocks advertise {@code ME_STORAGE} — but only on the side an upgrade of ours occupies,
 * and only when that upgrade belongs to the same machine. AE2 checks this capability before falling
 * back to the platform item handler, so it is the hook that redirects pushes onto recipe input slots
 * instead of the machine's flat inventory. Gating it on our own blocks matters: registering it
 * unconditionally would silently change what every vanilla AE2 storage bus, import bus and pattern
 * provider sees when pointed at an Oritech machine, which is not ours to decide.
 * </ol>
 */
public final class AOCapabilities {

    private static final String ORITECH_NAMESPACE = "oritech";

    private AOCapabilities() {}

    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                AOContent.ME_DOCK_ENTITY.get(),
                (dock, context) -> dock);
        // Upgrades sit on the dock, so it passes energy through to its machine (see
        // MEDockBlockEntity#getMachineEnergy).
        event.registerBlockEntity(
                Capabilities.Energy.BLOCK,
                AOContent.ME_DOCK_ENTITY.get(),
                (dock, side) -> dock.getMachineEnergy());

        // ME machine cores replace Oritech's MACHINE_CORE type with our own, so Oritech's own
        // item/fluid/energy delegation no longer covers them and has to be re-registered here.
        for (var coreType : meCoreTypes()) {
            registerMeCore(event, coreType);
        }

        // Fallback: our core blocks are also added to Oritech's MACHINE_CORE type (MECoreTypes), so
        // a
        // lookup may resolve against that type. Only answer for our cores; plain Oritech cores get
        // null, and NeoForge simply moves on to the next provider.
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                BlockEntitiesContent.MACHINE_CORE.get(),
                (BlockEntity be, Void context) ->
                        be instanceof MECoreBlockEntity core ? core : null);

        // Every Oritech block entity is a candidate. Which of them can actually answer is decided
        // per-lookup by resolveControllerPos, so registering broadly costs nothing but saves us
        // hard-coding a list of machine types that changes with every Oritech release.
        for (var entry : BuiltInRegistries.BLOCK_ENTITY_TYPE.entrySet()) {
            var namespace = entry.getKey().identifier().getNamespace();
            if (!namespace.equals(ORITECH_NAMESPACE) && !namespace.equals(Applied_oritech.MODID))
                continue;
            registerMachineStorage(event, entry.getValue());
        }
    }

    /** All ME core block entity types. Add new core types here. */
    private static List<BlockEntityType<? extends MECoreBlockEntity>> meCoreTypes() {
        var types =
                new ArrayList<BlockEntityType<? extends MECoreBlockEntity>>(
                        List.of(
                                AOContent.ME_PATTERN_CORE_ENTITY.get(),
                                AOContent.ME_INTERFACE_CORE_ENTITY.get()));
        // Guarded so ExtendedAE classes are only loaded when the mod is present.
        if (ModList.get().isLoaded("extendedae")) {
            types.addAll(ExtendedAEContent.coreEntityTypes());
        }
        return types;
    }

    private static <BE extends MECoreBlockEntity> void registerMeCore(
            RegisterCapabilitiesEvent event, BlockEntityType<BE> type) {
        // Once the multiblock is formed, the core exposes a grid node on all six sides.
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST, type, (core, context) -> core);
        event.registerBlockEntity(
                Capabilities.Item.BLOCK, type, (core, side) -> core.getItemLookup(side));
        event.registerBlockEntity(
                Capabilities.Fluid.BLOCK, type, (core, side) -> core.getFluidLookup(side));
        event.registerBlockEntity(
                Capabilities.Energy.BLOCK, type, (core, side) -> core.getEnergyLookup(side));
    }

    public static List<BlockEntityType<?>> oritechBlockEntityTypes() {
        return BuiltInRegistries.BLOCK_ENTITY_TYPE.entrySet().stream()
                .filter(
                        entry ->
                                entry.getKey()
                                        .identifier()
                                        .getNamespace()
                                        .equals(ORITECH_NAMESPACE))
                .map(Map.Entry::getValue)
                .toList();
    }

    /**
     * The type parameter matters: passing a {@code BlockEntityType<?>} straight into
     * {@code registerBlockEntity} would force raw types onto the provider lambda too, and the
     * compiler then cannot infer its parameters. Naming the wildcard here lets capture conversion
     * line the two up.
     */
    private static <BE extends BlockEntity> void registerMachineStorage(
            RegisterCapabilitiesEvent event, BlockEntityType<BE> type) {
        event.registerBlockEntity(
                AECapabilities.ME_STORAGE,
                type,
                (BE blockEntity, Direction side) -> machineStorageFor(blockEntity, side));
    }

    @Nullable
    private static MEStorage machineStorageFor(BlockEntity blockEntity, @Nullable Direction side) {
        if (side == null) return null;
        var level = blockEntity.getLevel();
        var neighbourPos = blockEntity.getBlockPos().relative(side);
        if (level == null
                || !level.hasChunkAt(neighbourPos)
                || !(level.getBlockEntity(neighbourPos)
                        instanceof MEPatternProviderAddonBlockEntity)) return null;
        Supplier<MEPatternProviderAddonBlockEntity> provider =
                () -> {
                    if (blockEntity.isRemoved() || !level.hasChunkAt(neighbourPos)) return null;
                    if (!(level.getBlockEntity(neighbourPos)
                            instanceof MEPatternProviderAddonBlockEntity upgrade)) return null;
                    var controllerPos = resolveControllerPos(blockEntity);
                    var machine = upgrade.getMachine();
                    return controllerPos != null
                                    && machine != null
                                    && controllerPos.equals(machine.getPosForAddon())
                            ? upgrade
                            : null;
                };
        var upgrade = provider.get();
        if (upgrade == null) return null;
        var description = blockEntity.getBlockState().getBlock().getName();
        var inputStorage = new OritechPatternInputStorage(provider, description);
        var link = upgrade.getMachineLink();
        if (link != null && link.hasFluids()) {
            return new OritechMachineMEStorage(
                    inputStorage, new OritechFluidStorage(link.fluidStorage(), description));
        }
        return inputStorage;
    }

    /**
     * Maps whichever Oritech block an upgrade happens to touch back to the machine controller that
     * owns it. Accepting cores and addons, not just the controller itself, is what makes upgrades
     * work on multiblock machines and at the end of an extender chain — AE2 only ever looks one
     * block away from the upgrade.
     */
    @Nullable
    private static BlockPos resolveControllerPos(BlockEntity blockEntity) {
        if (blockEntity instanceof AOGridAddonBlockEntity addon) {
            var machine = addon.getMachine();
            return machine == null ? null : machine.getPosForAddon();
        }
        if (blockEntity instanceof MachineAddonController) {
            return blockEntity.getBlockPos();
        }
        if (blockEntity instanceof MachineCoreEntity core) {
            var controller = core.getCachedController();
            return controller instanceof BlockEntity controllerEntity
                    ? controllerEntity.getBlockPos()
                    : null;
        }
        if (blockEntity instanceof AddonBlockEntity addon) {
            return addon.getBlockState().getValue(MachineAddonBlock.ADDON_USED)
                    ? addon.getControllerPos()
                    : null;
        }
        return null;
    }
}
