package com.gregtechceu.gtceu.common.loot.function;

import com.gregtechceu.gtceu.api.block.OreGrade;
import com.gregtechceu.gtceu.common.data.loot.GTLootFunctions;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.loot.LootModifier;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Multiplies the drop count by the {@link OreGrade} of the broken block.
 */
public class OreGradeFunction extends LootItemConditionalFunction {

    // spotless:off
    public static final MapCodec<OreGradeFunction> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            LootModifier.LOOT_CONDITIONS_CODEC.fieldOf("conditions").forGetter(fn -> fn.predicates)
    ).apply(instance, OreGradeFunction::new));
    // spotless:on

    protected OreGradeFunction(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    public LootItemFunctionType getType() {
        return GTLootFunctions.ORE_GRADE.get();
    }

    @Override
    public ItemStack run(ItemStack stack, LootContext context) {
        Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
        if (origin == null) {
            return stack;
        }
        OreGrade grade = OreGrade.of(context.getLevel().getSeed(), BlockPos.containing(origin));
        stack.setCount(stack.getCount() * grade.yield);
        return stack;
    }

    public static LootItemConditionalFunction.Builder<?> oreGrade() {
        return simpleBuilder(OreGradeFunction::new);
    }
}
