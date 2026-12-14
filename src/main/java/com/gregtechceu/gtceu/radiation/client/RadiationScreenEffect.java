package com.gregtechceu.gtceu.radiation.client;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.core.mixins.client.bloom.PostChainAccessor;
import com.gregtechceu.gtceu.radiation.RadiationField;
import com.gregtechceu.gtceu.radiation.RadiationLevel;
import com.gregtechceu.gtceu.radiation.RadiationModule;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.google.gson.JsonSyntaxException;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;

/**
 * Disturbs the picture like the sensor of a camera that is hit by radiation: noise, flashing dots and faded colors.
 * Begins above the radiation that the body tolerates, and gets stronger up to the highest radiation.
 */
@Mod.EventBusSubscriber(modid = GTCEu.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RadiationScreenEffect {

    private static final ResourceLocation SHADER = GTCEu.id("shaders/post/radiation.json");
    /** The radiation is only known once per second, so changes are spread over about this time. */
    private static final float SMOOTHING_MILLIS = 400;
    private static final float INVISIBLE = 0.01f;

    private static float targetIntensity, intensity;
    private static long lastRender;

    private static @Nullable PostChain shader;
    private static boolean failedToLoad;
    private static int width, height;

    private RadiationScreenEffect() {}

    public static void setRadiation(double radiation) {
        targetIntensity = getIntensity(radiation);
    }

    /**
     * @return 0 for all safe radiation, then the same step for every time it gets 10 times stronger, up to 1
     */
    private static float getIntensity(double radiation) {
        double safe = RadiationLevel.SAFE.limit;
        if (radiation <= safe) return 0;
        return (float) Math.min(1, Math.log(radiation / safe) / Math.log(RadiationField.MAX_RADIATION / safe));
    }

    /** Called after the level and the hand were rendered, but before the GUI. */
    public static void render(float partialTick) {
        long now = Util.getMillis();
        float elapsed = Math.min(now - lastRender, 1000);
        lastRender = now;

        float target = RadiationModule.isEnabled() ? targetIntensity : 0;
        intensity = Mth.lerp(1 - (float) Math.exp(-elapsed / SMOOTHING_MILLIS), intensity, target);
        float visible = intensity * ConfigHolder.INSTANCE.client.radiationEffect;
        if (visible < INVISIBLE) return;

        PostChain chain = getShader();
        if (chain == null) return;
        ((PostChainAccessor) chain).getPasses().forEach(pass -> {
            pass.getEffect().safeGetUniform("Intensity").set(visible);
            pass.getEffect().safeGetUniform("Seconds").set(now % 100_000 / 1000f);
        });
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.resetTextureMatrix();
        chain.process(partialTick);
    }

    private static @Nullable PostChain getShader() {
        Minecraft minecraft = Minecraft.getInstance();
        if (shader == null && !failedToLoad) {
            try {
                shader = new PostChain(minecraft.getTextureManager(), minecraft.getResourceManager(),
                        minecraft.getMainRenderTarget(), SHADER);
                width = height = 0;
            } catch (IOException | JsonSyntaxException e) {
                GTCEu.LOGGER.error("Failed to load shader {}", SHADER, e);
                failedToLoad = true;
            }
        }
        Window window = minecraft.getWindow();
        if (shader != null && (width != window.getWidth() || height != window.getHeight())) {
            width = window.getWidth();
            height = window.getHeight();
            shader.resize(width, height);
        }
        return shader;
    }

    private static void closeShader() {
        if (shader != null) shader.close();
        shader = null;
        failedToLoad = false;
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        targetIntensity = intensity = 0;
    }

    @Mod.EventBusSubscriber(modid = GTCEu.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {

        @SubscribeEvent
        public static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((ResourceManagerReloadListener) resourceManager -> closeShader());
        }
    }
}
