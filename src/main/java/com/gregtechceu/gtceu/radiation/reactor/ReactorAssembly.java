package com.gregtechceu.gtceu.radiation.reactor;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.radiation.RadiationField;

import net.minecraft.ResourceLocationException;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * An item that can be put into the core of a reactor, loaded from {@code data/<namespace>/radiation/reactor/*.json}:
 * {@code { "values": { "gtceu:plutonium_assembly": { "kind": "fuel", "heat": 512, "flux": 10000, "life": 144,
 * "result": "gtceu:spent_assembly", "radiation": 24 } } }}.
 *
 * @param kind      what it does in the core
 * @param heat      of fuel, in EU/t
 * @param flux      the radiation that fuel gives to each neighbor, in mSv/h
 * @param life      how long fuel lasts, in in-game hours, or the dose that a blanket needs, in mSv
 * @param result    what it becomes then
 * @param radiation of the item itself, in mSv/h
 * @param reactors  where it can be used, {@code "reactors": ["fast", "water"]}
 */
public record ReactorAssembly(Kind kind, double heat, double flux, double life, @Nullable ResourceLocation result,
                              double radiation, Set<ReactorType> reactors) {

    private static final String PROGRESS = "gtceu_reactor_progress";

    // also read by the render thread of the client, so it's always replaced as a whole
    private static volatile Map<ResourceLocation, ReactorAssembly> assemblies = Map.of();

    public enum Kind implements StringRepresentable {

        /** Emits heat and irradiates its neighbors. */
        FUEL,
        /** Becomes something else because of the radiation of fuel next to it. */
        BLANKET,
        /** Gives the heat of its neighbors to the coolant. */
        COOLANT,
        /** Makes fuel next to it stronger. */
        REFLECTOR,
        /** Slows neutrons down, which makes fuel of the water reactor next to it stronger. */
        MODERATOR,
        /** Makes fuel next to it weaker, depending on how far it is inserted. */
        ABSORBER,
        /** Does nothing. */
        WASTE;

        @SuppressWarnings("deprecation")
        private static final EnumCodec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum ReactorType implements StringRepresentable {

        FAST,
        WATER;

        @SuppressWarnings("deprecation")
        private static final EnumCodec<ReactorType> CODEC = StringRepresentable.fromEnum(ReactorType::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static @Nullable ReactorAssembly get(ItemStack stack) {
        Map<ResourceLocation, ReactorAssembly> assemblies = ReactorAssembly.assemblies;
        return stack.isEmpty() || assemblies.isEmpty() ? null :
                assemblies.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /**
     * @return the radiation of the whole stack, in mSv/h
     */
    public static double getStrength(ItemStack stack) {
        ReactorAssembly assembly = get(stack);
        return assembly == null ? 0 : assembly.radiation * stack.getCount();
    }

    /**
     * @return how much of the fuel is used up, or how much of the blanket is converted, from 0 to 1
     */
    public static double getProgress(ItemStack stack) {
        return stack.hasTag() ? Mth.clamp(stack.getOrCreateTag().getDouble(PROGRESS), 0, 1) : 0;
    }

    /**
     * @return the same stack, or its result if it's finished
     */
    static ItemStack addProgress(ItemStack stack, ReactorAssembly assembly, double progress) {
        if (progress <= 0 || assembly.result == null) return stack;
        double total = getProgress(stack) + progress;
        if (total >= 1) return new ItemStack(BuiltInRegistries.ITEM.get(assembly.result), stack.getCount());
        stack.getOrCreateTag().putDouble(PROGRESS, total);
        return stack;
    }

    public static Map<ResourceLocation, ReactorAssembly> getAll() {
        return assemblies;
    }

    public static void setAll(Map<ResourceLocation, ReactorAssembly> newAssemblies) {
        assemblies = Map.copyOf(newAssemblies);
    }

    public static ReactorAssembly read(FriendlyByteBuf buf) {
        return new ReactorAssembly(buf.readEnum(Kind.class), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readNullable(FriendlyByteBuf::readResourceLocation), buf.readDouble(),
                buf.readEnumSet(ReactorType.class));
    }

    public static void write(FriendlyByteBuf buf, ReactorAssembly assembly) {
        buf.writeEnum(assembly.kind);
        buf.writeDouble(assembly.heat);
        buf.writeDouble(assembly.flux);
        buf.writeDouble(assembly.life);
        buf.writeNullable(assembly.result, FriendlyByteBuf::writeResourceLocation);
        buf.writeDouble(assembly.radiation);
        EnumSet<ReactorType> reactors = EnumSet.noneOf(ReactorType.class);
        reactors.addAll(assembly.reactors);
        buf.writeEnumSet(reactors, ReactorType.class);
    }

    public static class Loader extends SimpleJsonResourceReloadListener {

        public Loader() {
            super(new Gson(), "radiation/reactor");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager,
                             ProfilerFiller profiler) {
            Map<ResourceLocation, ReactorAssembly> newAssemblies = new HashMap<>();
            new TreeMap<>(files).forEach((file, json) -> {
                try {
                    JsonObject values = GsonHelper.getAsJsonObject(json.getAsJsonObject(), "values");
                    for (var entry : values.entrySet()) {
                        ResourceLocation item = ResourceLocation.parse(entry.getKey());
                        newAssemblies.put(item, parse(item, entry.getValue()));
                    }
                } catch (JsonParseException | IllegalStateException | ResourceLocationException e) {
                    GTCEu.LOGGER.error("Couldn't read radiation/reactor/{}", file, e);
                }
            });
            setAll(newAssemblies);
        }

        private static ReactorAssembly parse(ResourceLocation item, JsonElement json) {
            JsonObject object = GsonHelper.convertToJsonObject(json, item.toString());
            Kind kind = Kind.CODEC.byName(GsonHelper.getAsString(object, "kind"));
            String resultName = GsonHelper.getAsString(object, "result", null);
            ResourceLocation result = resultName == null ? null : ResourceLocation.parse(resultName);
            double life = GsonHelper.getAsDouble(object, "life", 0);
            if (kind == null || !BuiltInRegistries.ITEM.containsKey(item)) {
                throw new JsonParseException("Unknown kind or item: " + item);
            }
            if ((kind == Kind.FUEL || kind == Kind.BLANKET) &&
                    (!(life > 0) || result == null || !BuiltInRegistries.ITEM.containsKey(result))) {
                throw new JsonParseException(item + " needs a life and a valid result");
            }
            Set<ReactorType> reactors = EnumSet.noneOf(ReactorType.class);
            for (JsonElement element : GsonHelper.getAsJsonArray(object, "reactors")) {
                ReactorType type = ReactorType.CODEC.byName(element.getAsString());
                if (type == null) throw new JsonParseException("Unknown reactor " + element + " of " + item);
                reactors.add(type);
            }
            return new ReactorAssembly(kind, GsonHelper.getAsDouble(object, "heat", 0),
                    Mth.clamp(GsonHelper.getAsDouble(object, "flux", 0), 0, RadiationField.MAX_RADIATION), life, result,
                    GsonHelper.getAsDouble(object, "radiation", 0), reactors);
        }
    }
}
