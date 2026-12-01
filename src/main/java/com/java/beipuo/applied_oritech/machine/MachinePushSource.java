package com.java.beipuo.applied_oritech.machine;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Something that can push AE2 pattern inputs into an attached Oritech machine. */
public interface MachinePushSource {
    @Nullable
    OritechMachineLink getMachineLink();

    @Nullable
    BlockPos controllerPos();

    boolean spendMachineEnergy(long cost);

    boolean hasMachineEnergy(long cost);

    /** True when the AE2 network backing this source is usable. */
    boolean isNetworkOnline();

    Level getLevel();
}
