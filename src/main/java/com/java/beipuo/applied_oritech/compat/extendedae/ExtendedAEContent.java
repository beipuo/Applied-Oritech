package com.java.beipuo.applied_oritech.compat.extendedae;

import java.util.List;
import java.util.function.Supplier;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEItems;
import appeng.menu.AEBaseMenu;

import com.glodblock.github.extendedae.container.ContainerExInterface;
import com.java.beipuo.applied_oritech.AOContent;
import com.java.beipuo.applied_oritech.block.core.MECoreBlock;
import com.java.beipuo.applied_oritech.block.core.MECoreTypes;
import com.java.beipuo.applied_oritech.blockentity.core.MECoreBlockEntity;
import com.java.beipuo.applied_oritech.item.MECoreBlockItem;

/** Loaded only after the caller has confirmed that ExtendedAE is installed. */
public final class ExtendedAEContent {
    public static final DeferredBlock<MEExtendedPatternProviderAddonBlock> PATTERN_PROVIDER_BLOCK =
            AOContent.BLOCKS.register(
                    "me_extended_pattern_provider_addon",
                    () ->
                            new MEExtendedPatternProviderAddonBlock(
                                    AOContent.machineAddonProperties()));
    public static final DeferredBlock<MEExtendedInterfaceAddonBlock> INTERFACE_BLOCK =
            AOContent.BLOCKS.register(
                    "me_extended_interface_addon",
                    () -> new MEExtendedInterfaceAddonBlock(AOContent.machineAddonProperties()));

    public static final DeferredItem<BlockItem> PATTERN_PROVIDER =
            AOContent.ITEMS.registerSimpleBlockItem(
                    "me_extended_pattern_provider_addon", PATTERN_PROVIDER_BLOCK);
    public static final DeferredItem<BlockItem> INTERFACE =
            AOContent.ITEMS.registerSimpleBlockItem("me_extended_interface_addon", INTERFACE_BLOCK);

    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<MEExtendedPatternProviderAddonBlockEntity>>
            PATTERN_PROVIDER_ENTITY =
                    AOContent.blockEntity(
                            "me_extended_pattern_provider_addon",
                            MEExtendedPatternProviderAddonBlockEntity::new,
                            PATTERN_PROVIDER_BLOCK);
    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<MEExtendedInterfaceAddonBlockEntity>>
            INTERFACE_ENTITY =
                    AOContent.blockEntity(
                            "me_extended_interface_addon",
                            MEExtendedInterfaceAddonBlockEntity::new,
                            INTERFACE_BLOCK);

    public static final DeferredBlock<MECoreBlock> PATTERN_CORE_BLOCK =
            AOContent.BLOCKS.register(
                    "me_extended_pattern_core",
                    () ->
                            new MECoreBlock(
                                    AOContent.machineCoreProperties(),
                                    () -> ExtendedAEContent.PATTERN_CORE_ENTITY.get()));
    public static final DeferredBlock<MECoreBlock> INTERFACE_CORE_BLOCK =
            AOContent.BLOCKS.register(
                    "me_extended_interface_core",
                    () ->
                            new MECoreBlock(
                                    AOContent.machineCoreProperties(),
                                    () -> ExtendedAEContent.INTERFACE_CORE_ENTITY.get()));

    static {
        MECoreTypes.CORE_BLOCKS.add(PATTERN_CORE_BLOCK);
        MECoreTypes.CORE_BLOCKS.add(INTERFACE_CORE_BLOCK);
    }

    public static final DeferredItem<BlockItem> PATTERN_CORE =
            AOContent.ITEMS.register(
                    "me_extended_pattern_core",
                    () -> new MECoreBlockItem(PATTERN_CORE_BLOCK.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> INTERFACE_CORE =
            AOContent.ITEMS.register(
                    "me_extended_interface_core",
                    () -> new MECoreBlockItem(INTERFACE_CORE_BLOCK.get(), new Item.Properties()));
    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<MEExtendedPatternCoreBlockEntity>>
            PATTERN_CORE_ENTITY =
                    AOContent.blockEntity(
                            "me_extended_pattern_core",
                            MEExtendedPatternCoreBlockEntity::new,
                            PATTERN_CORE_BLOCK);
    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<MEExtendedInterfaceCoreBlockEntity>>
            INTERFACE_CORE_ENTITY =
                    AOContent.blockEntity(
                            "me_extended_interface_core",
                            MEExtendedInterfaceCoreBlockEntity::new,
                            INTERFACE_CORE_BLOCK);

    private ExtendedAEContent() {}

    /** ExtendedAE core block entity types, for capability registration. */
    public static List<BlockEntityType<? extends MECoreBlockEntity>> coreEntityTypes() {
        return List.of(PATTERN_CORE_ENTITY.get(), INTERFACE_CORE_ENTITY.get());
    }

    public static List<Supplier<BlockEntityType<?>>> coreEntityTypeSuppliers() {
        return List.of(() -> PATTERN_CORE_ENTITY.get(), () -> INTERFACE_CORE_ENTITY.get());
    }

    public static void register(IEventBus bus) {
        bus.addListener(ExtendedAEContent::commonSetup);
        NeoForge.EVENT_BUS.addListener(ExtendedAERenaming::onRightClickBlock);
    }

    private static void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(
                () -> {
                    Upgrades.add(AEItems.CRAFTING_CARD, INTERFACE.get(), 1);
                    Upgrades.add(AEItems.FUZZY_CARD, INTERFACE.get(), 1);
                    Upgrades.add(AEItems.CRAFTING_CARD, INTERFACE_CORE.get(), 1);
                    Upgrades.add(AEItems.FUZZY_CARD, INTERFACE_CORE.get(), 1);
                });
    }

    public static boolean isInterfaceMenu(AEBaseMenu menu) {
        return menu instanceof ContainerExInterface;
    }

    public static void addCreativeItems(CreativeModeTab.Output output) {
        output.accept(PATTERN_PROVIDER.get());
        output.accept(INTERFACE.get());
        output.accept(PATTERN_CORE.get());
        output.accept(INTERFACE_CORE.get());
    }
}
