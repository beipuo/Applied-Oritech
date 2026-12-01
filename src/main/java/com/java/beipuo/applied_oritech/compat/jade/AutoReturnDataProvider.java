package com.java.beipuo.applied_oritech.compat.jade;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.integrations.igtooltip.TooltipBuilder;
import appeng.api.integrations.igtooltip.TooltipContext;
import appeng.api.integrations.igtooltip.providers.BodyProvider;
import appeng.api.integrations.igtooltip.providers.ServerDataProvider;

import com.java.beipuo.applied_oritech.blockentity.behavior.AutoReturnHost;
import com.java.beipuo.applied_oritech.blockentity.core.MECoreBlockEntity;

/** Shows the auto-return toggle for addons and ME cores, plus the owning machine for cores. */
public final class AutoReturnDataProvider
        implements BodyProvider<BlockEntity>, ServerDataProvider<BlockEntity> {
    @Override
    public void provideServerData(Player player, BlockEntity host, CompoundTag data) {
        if (host instanceof AutoReturnHost autoReturn) {
            data.putBoolean("auto_return", autoReturn.isAutoReturn());
        }
        if (host instanceof MECoreBlockEntity core) {
            var pos = core.controllerPos();
            if (pos != null) {
                data.putLong("machine_pos", pos.asLong());
                if (core.getLevel() != null) {
                    data.putString(
                            "machine_name",
                            core.getLevel().getBlockState(pos).getBlock().getDescriptionId());
                }
            }
        }
    }

    @Override
    public void buildTooltip(BlockEntity host, TooltipContext context, TooltipBuilder tooltip) {
        var data = context.serverData();
        if (data.contains("auto_return")) {
            var enabled = data.getBoolean("auto_return");
            tooltip.addLine(
                    Component.translatable(
                            "message.applied_oritech.auto_return",
                            Component.translatable(
                                    enabled
                                            ? "message.applied_oritech.toggle_on"
                                            : "message.applied_oritech.toggle_off")));
        }
        if (host instanceof MECoreBlockEntity) {
            if (data.contains("machine_name") && data.contains("machine_pos")) {
                var p = BlockPos.of(data.getLong("machine_pos"));
                tooltip.addLine(
                        Component.translatable(
                                "message.applied_oritech.core_machine",
                                Component.translatable(data.getString("machine_name")),
                                p.getX(),
                                p.getY(),
                                p.getZ()));
            } else {
                tooltip.addLine(Component.translatable("message.applied_oritech.not_attached"));
            }
        }
    }
}
