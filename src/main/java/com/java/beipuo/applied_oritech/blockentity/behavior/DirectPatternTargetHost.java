package com.java.beipuo.applied_oritech.blockentity.behavior;

import org.jetbrains.annotations.Nullable;

import appeng.helpers.patternprovider.PatternProviderTarget;

/**
 * A pattern provider host whose push target is not an adjacent block. AE2's
 * {@code PatternProviderLogic} only looks one block away from each side returned by
 * {@code getTargets()}; for hosts implementing this interface {@code PatternProviderLogicMixin}
 * replaces that lookup (and the adjacent crafting-machine check) with {@link #directPatternTarget()}.
 */
public interface DirectPatternTargetHost {
    @Nullable
    PatternProviderTarget directPatternTarget();
}
