package com.java.beipuo.applied_oritech.compat.extendedae;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

import appeng.helpers.externalstorage.GenericStackInv;
import appeng.menu.ISubMenu;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuHostLocator;

import com.glodblock.github.extendedae.api.caps.IGenericInvHost;
import com.glodblock.github.extendedae.container.ContainerExPatternProvider;
import com.java.beipuo.applied_oritech.blockentity.core.MEPatternCoreBlockEntity;

/** 36-slot pattern core that opens ExtendedAE's extended pattern provider menu. */
public class MEExtendedPatternCoreBlockEntity extends MEPatternCoreBlockEntity
        implements IGenericInvHost {
    public MEExtendedPatternCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ExtendedAEContent.PATTERN_CORE_ENTITY.get(), pos, state, 36);
    }

    @Override
    public void openMenu(Player player, MenuHostLocator locator) {
        MenuOpener.open(ContainerExPatternProvider.TYPE, player, locator);
    }

    @Override
    public void returnToMainMenu(Player player, ISubMenu subMenu) {
        MenuOpener.returnTo(ContainerExPatternProvider.TYPE, player, subMenu.getLocator());
    }

    @Override
    public GenericStackInv getGenericInv() {
        return getLogic().getReturnInv();
    }
}
