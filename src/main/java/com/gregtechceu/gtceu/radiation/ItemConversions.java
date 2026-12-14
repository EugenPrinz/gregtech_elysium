package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Items that become other items, after they received enough radiation or just after some time.
 * <p>
 * Loaded from {@code data/<namespace>/radiation/irradiation/*.json}, the amount is a dose in mSv, and from
 * {@code data/<namespace>/radiation/decay/*.json}, the amount is a time in in-game hours:
 * {@code { "materials": { "gtceu:uranium": { "result": "gtceu:plutonium", "amount": 500000 } }, "items": { ... } }}.
 * Materials are converted in all forms that both of them have.
 */
public class ItemConversions extends SimpleJsonResourceReloadListener {

    public static final ItemConversions IRRADIATION = new ItemConversions("radiation/irradiation");
    public static final ItemConversions DECAY = new ItemConversions("radiation/decay");

    private final String directory;
    // also read by the render thread of the client, so it's always replaced as a whole
    private volatile Table table = new Table(Map.of(), Map.of());
    /** Which items are in the table. This is looked up whenever a stack is created. */
    private volatile Map<Item, Boolean> contained = new ConcurrentHashMap<>();

    private ItemConversions(String directory) {
        super(new Gson(), directory);
        this.directory = directory;
    }

    /**
     * @param result the whole stack after the conversion
     */
    public record Conversion(ItemStack result, double amount) {}

    /** One item and what it becomes, for the recipe viewer. */
    public record Page(ItemConversions conversions, ItemStack input, Conversion conversion) {

        public ResourceLocation getId() {
            ResourceLocation item = BuiltInRegistries.ITEM.getKey(input.getItem());
            return GTCEu.id(conversions.getName() + "/" + item.getNamespace() + "/" + item.getPath());
        }
    }

    private record Entry(ResourceLocation result, double amount) {}

    record Table(Map<ResourceLocation, Entry> materials, Map<ResourceLocation, Entry> items) {

        static Table read(FriendlyByteBuf buf) {
            return new Table(readMap(buf), readMap(buf));
        }

        void write(FriendlyByteBuf buf) {
            writeMap(buf, materials);
            writeMap(buf, items);
        }

        private static Map<ResourceLocation, Entry> readMap(FriendlyByteBuf buf) {
            return buf.readMap(FriendlyByteBuf::readResourceLocation,
                    b -> new Entry(b.readResourceLocation(), b.readDouble()));
        }

        private static void writeMap(FriendlyByteBuf buf, Map<ResourceLocation, Entry> map) {
            buf.writeMap(map, FriendlyByteBuf::writeResourceLocation, (b, entry) -> {
                b.writeResourceLocation(entry.result);
                b.writeDouble(entry.amount);
            });
        }
    }

    Table getTable() {
        return table;
    }

    void setTable(Table table) {
        this.table = table;
        this.contained = new ConcurrentHashMap<>();
    }

    /** Only used for ids, see {@link #getTitle} for the translated name. */
    public String getName() {
        return directory.substring(directory.lastIndexOf('/') + 1);
    }

    public Component getTitle() {
        return Component.translatable("gtceu.radiation.page." + getName());
    }

    public ItemStack getIcon() {
        return this == DECAY ? ChemicalHelper.get(TagPrefix.ingot, GTMaterials.Plutonium241) :
                RadiationContent.GEIGER_COUNTER.asStack();
    }

    public List<Page> getPages() {
        List<Page> pages = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = new ItemStack(item);
            Conversion conversion = find(stack);
            if (conversion != null) pages.add(new Page(this, stack, conversion));
        }
        return pages;
    }

    /**
     * Like {@link #find}, but doesn't create any new stacks.
     */
    boolean contains(ItemStack stack) {
        Table table = this.table;
        if (stack.isEmpty() || table.materials.isEmpty() && table.items.isEmpty()) return false;
        return contained.computeIfAbsent(stack.getItem(), item -> contains(table, item));
    }

    private static boolean contains(Table table, Item item) {
        if (table.items.containsKey(BuiltInRegistries.ITEM.getKey(item))) return true;

        var materialEntry = ChemicalHelper.getMaterialEntry(item);
        if (materialEntry == null) return false;
        Entry entry = table.materials.get(materialEntry.material().getResourceLocation());
        return entry != null &&
                ChemicalHelper.getItem(materialEntry.tagPrefix(), GTRegistries.MATERIALS.get(entry.result)) != null;
    }

    /**
     * @return what the stack becomes, or {@code null} if it doesn't change
     */
    public @Nullable Conversion find(ItemStack stack) {
        Table table = this.table;
        if (stack.isEmpty() || table.materials.isEmpty() && table.items.isEmpty()) return null;

        Entry entry = table.items.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (entry != null) {
            return new Conversion(new ItemStack(BuiltInRegistries.ITEM.get(entry.result), stack.getCount()),
                    entry.amount);
        }
        var materialEntry = ChemicalHelper.getMaterialEntry(stack.getItem());
        if (materialEntry == null) return null;
        entry = table.materials.get(materialEntry.material().getResourceLocation());
        if (entry == null) return null;
        ItemStack result = ChemicalHelper.get(materialEntry.tagPrefix(),
                GTRegistries.MATERIALS.get(entry.result), stack.getCount());
        return result.isEmpty() ? null : new Conversion(result, entry.amount);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager,
                         ProfilerFiller profiler) {
        Map<ResourceLocation, Entry> materials = new HashMap<>(), items = new HashMap<>();
        new TreeMap<>(files).forEach((file, json) -> {
            try {
                JsonObject object = json.getAsJsonObject();
                read(object, "materials", GTRegistries.MATERIALS::containsKey, materials);
                read(object, "items", BuiltInRegistries.ITEM::containsKey, items);
            } catch (JsonParseException | IllegalStateException e) {
                GTCEu.LOGGER.error("Couldn't read {}/{}", directory, file, e);
            }
        });
        setTable(new Table(Map.copyOf(materials), Map.copyOf(items)));
    }

    private void read(JsonObject file, String section, Predicate<ResourceLocation> exists,
                      Map<ResourceLocation, Entry> entries) {
        for (var json : GsonHelper.getAsJsonObject(file, section, new JsonObject()).entrySet()) {
            JsonObject value = GsonHelper.convertToJsonObject(json.getValue(), json.getKey());
            ResourceLocation from = ResourceLocation.tryParse(json.getKey());
            ResourceLocation to = ResourceLocation.tryParse(GsonHelper.getAsString(value, "result"));
            double amount = GsonHelper.getAsDouble(value, "amount");
            if (from == null || to == null || !exists.test(from) || !exists.test(to) || !(amount > 0)) {
                GTCEu.LOGGER.error("Ignoring invalid conversion {}: {} in {}", json.getKey(), value, directory);
                continue;
            }
            entries.put(from, new Entry(to, amount));
        }
    }
}
