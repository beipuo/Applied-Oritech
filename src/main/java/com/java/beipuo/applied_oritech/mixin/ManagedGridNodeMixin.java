package com.java.beipuo.applied_oritech.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.google.common.collect.ClassToInstanceMap;

import appeng.me.ManagedGridNode;

import com.java.beipuo.applied_oritech.blockentity.grid.AOGridTicking;

/**
 * {@code addService} stores services in a {@code MutableClassToInstanceMap}, so a second
 * {@code IGridTickable} silently replaces the first. Our ME blocks need both the AE2 logic's ticker
 * and our own; this merges them (see {@link AOGridTicking#mergeService}). Nodes without an
 * {@code AOGridTicker} are unaffected.
 */
@Mixin(value = ManagedGridNode.class, remap = false)
public abstract class ManagedGridNodeMixin {
    @SuppressWarnings({"rawtypes", "unchecked"})
    @Redirect(method = "addService(Ljava/lang/Class;Lappeng/api/networking/IGridNodeService;)Lappeng/me/ManagedGridNode;",
            at = @At(value = "INVOKE",
                    target = "Lcom/google/common/collect/ClassToInstanceMap;putInstance(Ljava/lang/Class;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object appliedOritech$mergeTickers(ClassToInstanceMap map, Class type, Object value) {
        return map.putInstance(type, AOGridTicking.mergeService(type, map.get(type), value));
    }
}
