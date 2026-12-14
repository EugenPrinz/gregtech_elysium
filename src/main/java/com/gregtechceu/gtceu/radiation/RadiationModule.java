package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.common.network.GTNetwork;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.radiation.reactor.ReactorAssembly;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.ChunkWatchEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Map;

/**
 * Connects the radiation module to the game. Independent of the older environmental hazards.
 */
@Mod.EventBusSubscriber(modid = GTCEu.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RadiationModule {

    /** How often players are updated, in ticks. */
    static final int UPDATE_INTERVAL = 20;

    private RadiationModule() {}

    public static boolean isEnabled() {
        return ConfigHolder.INSTANCE.radiation.enabled;
    }

    /** For example "0.1 mSv/h", in the color of the danger. */
    public static MutableComponent formatRadiation(double radiation) {
        return Component.translatable("gtceu.radiation.level", formatNumber(radiation))
                .withStyle(RadiationLevel.of(radiation).color);
    }

    public static MutableComponent formatDose(double dose) {
        return Component.translatable("gtceu.radiation.dose", formatNumber(dose));
    }

    /** For example "12.5%". */
    public static String formatPercent(double part) {
        return new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(part * 100) + "%";
    }

    private static String formatNumber(double number) {
        // a comma would look like a decimal separator in some languages
        return String.format(Locale.ROOT, number < 10 ? "%.1f" : "%,.0f", number).replace(',', ' ');
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.tickCount % UPDATE_INTERVAL != 0 ||
                !(event.player instanceof ServerPlayer player)) {
            return;
        }
        if (!isEnabled()) {
            RadiationSickness.clear(player);
            return;
        }
        RadiationDose dose = RadiationDose.get(player);
        if (dose != null) dose.update(player);
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && isEnabled() && event.level instanceof ServerLevel level) {
            RadiationContainers.tick(level);
            IrradiatedCables.tick(level);
        }
    }

    @SubscribeEvent
    public static void onChunkWatch(ChunkWatchEvent.Watch event) {
        var containers = RadiationField.get(event.getLevel()).getContainers(event.getPos());
        if (!containers.isEmpty()) {
            GTNetwork.sendToPlayer(event.getPlayer(), new SPacketContainerRadiation(event.getPos(), containers));
        }
    }

    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof Level level)) return;
        RadiationField field = RadiationField.getExisting(level);
        if (field != null) field.setContainers(event.getChunk().getPos(), Map.of());
    }

    @SubscribeEvent
    public static void attachCapabilities(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof Player) {
            event.addCapability(GTCEu.id("radiation_dose"), new RadiationDose());
        }
    }

    @SubscribeEvent
    public static void attachItemCapabilities(AttachCapabilitiesEvent<ItemStack> event) {
        if (ItemConversions.DECAY.contains(event.getObject())) {
            event.addCapability(GTCEu.id("radioactive_decay"), new RadioactiveDecay(event.getObject()));
        } else if (RtgFuel.get(event.getObject()) != null) {
            event.addCapability(GTCEu.id("rtg_capsule"), new RtgFuel.Capsule(event.getObject()));
        }
    }

    /** The dose is gone after death, but not after leaving the End. */
    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (event.isWasDeath()) return;
        event.getOriginal().reviveCaps();
        RadiationDose oldDose = RadiationDose.get(event.getOriginal());
        RadiationDose newDose = RadiationDose.get(event.getEntity());
        if (oldDose != null && newDose != null) newDose.copyFrom(oldDose);
        event.getOriginal().invalidateCaps();
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level level) {
            RadiationField.unload(level);
            IrradiatedCables.unload(level);
        }
    }

    @SubscribeEvent
    public static void registerReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new RadioactiveMaterials());
        event.addListener(new RadiationShielding());
        event.addListener(new RadiationContainers());
        event.addListener(new RadiationArmor());
        event.addListener(ItemConversions.IRRADIATION);
        event.addListener(ItemConversions.DECAY);
        event.addListener(new RadioactiveFluids());
        event.addListener(new RtgFuel());
        event.addListener(new ReactorAssembly.Loader());
    }

    @SubscribeEvent
    public static void onTagsUpdated(TagsUpdatedEvent event) {
        RadiationShielding.clearCache();
    }

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        var packet = new SPacketSyncRadiationTables(RadioactiveMaterials.getStrengths(),
                RadiationShielding.getValues(), RadiationArmor.getProtections(),
                ItemConversions.IRRADIATION.getTable(), ItemConversions.DECAY.getTable(), RtgFuel.getFuels(),
                ReactorAssembly.getAll(), RadioactiveFluids.getStrengths(),
                RadiationContainers.getTransmissions());
        if (event.getPlayer() != null) {
            GTNetwork.sendToPlayer(event.getPlayer(), packet);
        } else {
            GTNetwork.sendToAll(packet);
        }
    }

    @Mod.EventBusSubscriber(modid = GTCEu.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {

        @SubscribeEvent
        public static void registerCapabilities(RegisterCapabilitiesEvent event) {
            event.register(RadiationDose.class);
        }
    }
}
