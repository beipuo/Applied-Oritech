package com.java.beipuo.applied_oritech.blockentity.behavior;

import appeng.helpers.InterfaceLogicHost;

import com.java.beipuo.applied_oritech.machine.MachinePushSource;

/** Host of an {@link InterfaceBehavior}: an AE2 interface that stocks an Oritech machine. */
public interface InterfaceBehaviorHost
        extends InterfaceLogicHost, MachinePushSource, AutoReturnHost {}
