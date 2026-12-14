package com.gregtechceu.gtceu.core.mixins.ae2;

import com.gregtechceu.gtceu.integration.ae2.utils.AEPressureUtil;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.helpers.externalstorage.GenericStackInv;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Buffers of ME interfaces and pattern providers
 */
@Mixin(value = GenericStackInv.class, remap = false)
public class GenericStackInvMixin {

    @Inject(method = "insert(Lappeng/api/stacks/AEKey;JLappeng/api/config/Actionable;Lappeng/api/networking/security/IActionSource;)J",
            at = @At("HEAD"),
            cancellable = true)
    private void gtceu$refusePressurizedFluids(AEKey what, long amount, Actionable mode, IActionSource source,
                                               CallbackInfoReturnable<Long> cir) {
        if (AEPressureUtil.isBlocked(what)) cir.setReturnValue(0L);
    }

    @Inject(method = "insert(ILappeng/api/stacks/AEKey;JLappeng/api/config/Actionable;)J",
            at = @At("HEAD"),
            cancellable = true)
    private void gtceu$refusePressurizedFluids(int slot, AEKey what, long amount, Actionable mode,
                                               CallbackInfoReturnable<Long> cir) {
        if (AEPressureUtil.isBlocked(what)) cir.setReturnValue(0L);
    }
}
