package com.java.beipuo.applied_oritech.compat.appflux;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.neoforged.fml.ModList;

import appeng.api.upgrades.Upgrades;

import com.java.beipuo.applied_oritech.AOContent;
import com.java.beipuo.applied_oritech.Applied_oritech;
import com.java.beipuo.applied_oritech.compat.extendedae.ExtendedAEContent;

/**
 * Optional Applied Flux integration: lets its Induction Card go into our pattern provider and
 * interface upgrades, so they power the machine from FE stored in the ME network.
 *
 * <p>Applied Flux already adds the upgrade slot and the energy distribution to every AE2
 * {@code PatternProviderLogic} and {@code InterfaceLogic}, which our upgrades are built on. The slot
 * only accepts cards registered for the host's item, though, and Applied Flux registers the card
 * for AE2's own blocks only. That registration is all that is missing here. The card is looked up
 * by id, so no compile-time dependency on Applied Flux is needed.
 */
public final class AppFluxCompat {

    public static final String MODID = "appflux";
    private static final Identifier INDUCTION_CARD =
            Identifier.fromNamespaceAndPath(MODID, "induction_card");

    private AppFluxCompat() {}

    /** Call from common setup (enqueueWork), only when Applied Flux is loaded. */
    public static void registerUpgrades() {
        var card = BuiltInRegistries.ITEM.getOptional(INDUCTION_CARD);
        if (card.isEmpty()) {
            Applied_oritech.LOGGER.warn(
                    "Applied Flux is loaded but {} is not registered; Induction Card support skipped",
                    INDUCTION_CARD);
            return;
        }

        add(card.get(), AOContent.ME_PATTERN_PROVIDER_UPGRADE.get());
        add(card.get(), AOContent.ME_INTERFACE_UPGRADE.get());
        // Guarded so ExtendedAE classes are only loaded when the mod is present.
        if (ModList.get().isLoaded("extendedae")) {
            add(card.get(), ExtendedAEContent.PATTERN_PROVIDER.get());
            add(card.get(), ExtendedAEContent.INTERFACE.get());
        }
    }

    /** One card per upgrade, matching Applied Flux's own pattern providers and interfaces. */
    private static void add(Item card, ItemLike upgrade) {
        Upgrades.add(card, upgrade, 1, upgrade.asItem().getDescriptionId());
    }
}
