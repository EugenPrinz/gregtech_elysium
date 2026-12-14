package com.gregtechceu.gtceu.core.mixins.ae2;

import com.gregtechceu.gtceu.integration.ae2.utils.AEPressureUtil;

import net.minecraftforge.fluids.capability.IFluidHandler;

import appeng.me.storage.ExternalStorageFacade;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Tanks connected with storage buses and import buses
 */
@Mixin(value = ExternalStorageFacade.class, remap = false)
public class ExternalStorageFacadeMixin {

    @ModifyVariable(method = "of(Lnet/minecraftforge/fluids/capability/IFluidHandler;)Lappeng/me/storage/ExternalStorageFacade;",
                    at = @At("HEAD"),
                    argsOnly = true)
    private static IFluidHandler gtceu$hidePressurizedFluids(IFluidHandler handler) {
        return AEPressureUtil.hidePressurizedFluids(handler);
    }
}
