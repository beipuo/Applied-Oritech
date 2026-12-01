package com.java.beipuo.applied_oritech.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import appeng.me.ManagedGridNode;

import com.google.common.collect.ClassToInstanceMap;
import com.java.beipuo.applied_oritech.blockentity.grid.AOGridTicking;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

/**
 * {@code addService} stores services in a {@code MutableClassToInstanceMap}, so a second
 * {@code IGridTickable} silently replaces the first. Our ME blocks need both the AE2 logic's ticker
 * and our own; this merges them (see {@link AOGridTicking#mergeService}). Nodes without an
 * {@code AOGridTicker} are unaffected.
 */
@Mixin(value = ManagedGridNode.class, remap = false)
public abstract class ManagedGridNodeMixin {
    @WrapOperation(
            method =
                    "addService(Ljava/lang/Class;Lappeng/api/networking/IGridNodeService;)Lappeng/me/ManagedGridNode;",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lcom/google/common/collect/ClassToInstanceMap;putInstance(Ljava/lang/Class;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object appliedOritech$mergeTickers(
            ClassToInstanceMap<?> map, Class<?> type, Object value, Operation<Object> original) {
        return original.call(map, type, AOGridTicking.mergeService(type, map.get(type), value));
    }
}
