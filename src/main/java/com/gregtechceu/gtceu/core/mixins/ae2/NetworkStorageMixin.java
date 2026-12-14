package com.gregtechceu.gtceu.core.mixins.ae2;

import com.gregtechceu.gtceu.integration.ae2.utils.AEPressureUtil;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.me.storage.NetworkStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Everything that enters an ME network
 */
@Mixin(value = NetworkStorage.class, remap = false)
public class NetworkStorageMixin {

    @Inject(method = "insert(Lappeng/api/stacks/AEKey;JLappeng/api/config/Actionable;Lappeng/api/networking/security/IActionSource;)J",
            at = @At("HEAD"),
            cancellable = true)
    private void gtceu$refusePressurizedFluids(AEKey what, long amount, Actionable mode, IActionSource source,
                                               CallbackInfoReturnable<Long> cir) {
        if (AEPressureUtil.isBlocked(what)) cir.setReturnValue(0L);
    }
}
