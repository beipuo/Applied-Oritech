package com.java.beipuo.applied_oritech.compat.extendedae;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.storage.MEStorage;
import appeng.helpers.externalstorage.GenericStackInv;
import appeng.menu.ISubMenu;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuHostLocator;

import com.glodblock.github.extendedae.api.IPage;
import com.glodblock.github.extendedae.api.caps.IGenericInvHost;
import com.glodblock.github.extendedae.api.caps.IMEStorageAccess;
import com.glodblock.github.extendedae.container.ContainerExInterface;
import com.java.beipuo.applied_oritech.blockentity.core.MEInterfaceCoreBlockEntity;

/** 36-slot interface core that opens ExtendedAE's extended interface menu. */
public class MEExtendedInterfaceCoreBlockEntity extends MEInterfaceCoreBlockEntity
        implements IPage, IGenericInvHost, IMEStorageAccess {
    private int page;

    public MEExtendedInterfaceCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ExtendedAEContent.INTERFACE_CORE_ENTITY.get(), pos, state, 36);
    }

    @Override
    public void openMenu(Player player, MenuHostLocator locator) {
        MenuOpener.open(ContainerExInterface.TYPE, player, locator);
    }

    @Override
    public void returnToMainMenu(Player player, ISubMenu subMenu) {
        MenuOpener.returnTo(ContainerExInterface.TYPE, player, subMenu.getLocator());
    }

    @Override
    public void setPage(int page) {
        this.page = Math.clamp(page, 0, 1);
    }

    @Override
    public int getPage() {
        return page;
    }

    @Override
    public GenericStackInv getGenericInv() {
        return getInterfaceLogic().getStorage();
    }

    @Override
    public MEStorage getMEStorage() {
        return getInterfaceLogic().getInventory();
    }
}
