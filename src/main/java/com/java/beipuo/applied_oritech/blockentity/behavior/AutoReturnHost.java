package com.java.beipuo.applied_oritech.blockentity.behavior;

/** A block entity whose machine outputs can be swept back into the ME network on a toggle. */
public interface AutoReturnHost {
    boolean isAutoReturn();

    /** @return the new state */
    boolean toggleAutoReturn();
}
