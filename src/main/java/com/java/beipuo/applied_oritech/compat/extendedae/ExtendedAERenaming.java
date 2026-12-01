package com.java.beipuo.applied_oritech.compat.extendedae;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import appeng.items.tools.quartz.QuartzCuttingKnifeItem;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.util.InteractionUtil;

import com.glodblock.github.extendedae.container.ContainerRenamer;
import com.java.beipuo.applied_oritech.blockentity.MEPatternProviderAddonBlockEntity;
import com.java.beipuo.applied_oritech.blockentity.core.MECoreBlockEntity;
import com.java.beipuo.applied_oritech.blockentity.core.MEInterfaceCoreBlockEntity;
import com.java.beipuo.applied_oritech.blockentity.core.MEPatternCoreBlockEntity;

public final class ExtendedAERenaming {
    private ExtendedAERenaming() {}

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        if (event.isCanceled()
                || player.isSpectator()
                || event.getHand() != InteractionHand.MAIN_HAND
                || InteractionUtil.isInAlternateUseMode(player)
                || !(event.getItemStack().getItem() instanceof QuartzCuttingKnifeItem)) return;
        var host = event.getLevel().getBlockEntity(event.getPos());
        // Cores are only renamable once formed: the ME side does not exist before that.
        boolean renamable =
                host instanceof MEPatternProviderAddonBlockEntity
                        || (host instanceof MECoreBlockEntity core
                                && core.isFormed()
                                && (host instanceof MEPatternCoreBlockEntity
                                        || host instanceof MEInterfaceCoreBlockEntity));
        if (!renamable) return;
        if (!event.getLevel().isClientSide()) {
            MenuOpener.open(ContainerRenamer.TYPE, player, MenuLocators.forBlockEntity(host));
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
}
