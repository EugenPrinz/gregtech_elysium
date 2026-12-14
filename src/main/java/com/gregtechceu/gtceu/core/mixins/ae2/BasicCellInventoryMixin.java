package com.gregtechceu.gtceu.core.mixins.ae2;

import com.gregtechceu.gtceu.integration.ae2.utils.AEPressureUtil;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.me.cells.BasicCellInventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Storage cells which are filled without a network, as in an ME chest
 */
@Mixin(value = BasicCellInventory.class, remap = false)
public class BasicCellInventoryMixin {

    @Inject(method = "insert(Lappeng/api/stacks/AEKey;JLappeng/api/config/Actionable;Lappeng/api/networking/security/IActionSource;)J",
            at = @At("HEAD"),
            cancellable = true)
    private void gtceu$refusePressurizedFluids(AEKey what, long amount, Actionable mode, IActionSource source,
                                               CallbackInfoReturnable<Long> cir) {
        if (AEPressureUtil.isBlocked(what)) cir.setReturnValue(0L);
    }
}
