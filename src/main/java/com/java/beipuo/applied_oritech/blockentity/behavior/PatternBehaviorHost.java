package com.java.beipuo.applied_oritech.blockentity.behavior;

import appeng.helpers.patternprovider.PatternProviderLogicHost;

import com.java.beipuo.applied_oritech.machine.MachinePushSource;

/** Host of a {@link PatternPushBehavior}: an AE2 pattern provider that drives an Oritech machine. */
public interface PatternBehaviorHost
        extends PatternProviderLogicHost, MachinePushSource, AutoReturnHost {}
