package com.gregtechceu.gtceu.core.mixins.jei;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.fluids.FluidStack;

import com.mojang.blaze3d.systems.RenderSystem;
import mezz.jei.library.render.FluidTankRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = FluidTankRenderer.class, remap = false)
public class FluidTankRendererMixin {

    // Not in render(): JEI's jar is optimized and reuses the slot of "this" there,
    // so injecting at its end fails bytecode verification.
    @Inject(method = "drawFluid", at = @At("TAIL"), remap = false)
    private void gtceu$drawFreezingIndicator(GuiGraphics graphics, int width, int height, Object ingredient, int x,
                                             int y, CallbackInfo ci) {
        if (!(ingredient instanceof FluidStack stack) || stack.isEmpty() || width < 6 || height < 6) return;
        var fluid = stack.getFluid();
        var material = ChemicalHelper.getMaterial(fluid);
        if (material == null || !material.requiresMetalFreezing() ||
                !fluid.isSame(material.getFluid(FluidStorageKeys.LIQUID)))
            return;
        // the color of the fluid is still set here
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        graphics.pose().pushPose();
        graphics.pose().translate(x + width - 5, y, 200);
        graphics.pose().scale(0.75f, 0.75f, 1.0f);
        graphics.blit(GTCEu.id("textures/gui/fluid_overlay/flame.png"), 0, 0, 0, 0, 8, 8, 8, 8);
        graphics.pose().popPose();
    }
}
