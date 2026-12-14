package com.gregtechceu.gtceu.api.block;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@PrefixGameTestTemplate(false)
@GameTestHolder(GTCEu.MOD_ID)
public class OreGradeTest {

    /** Every grade occurs, and none of them dominates, in a 32x32x32 block area. */
    @GameTest(template = "empty")
    public static void oreGradeDistributionTest(GameTestHelper helper) {
        long seed = helper.getLevel().getSeed();
        Map<OreGrade, Integer> counts = new EnumMap<>(OreGrade.class);
        int total = 0;
        for (int x = 0; x < 32; x++) {
            for (int y = -32; y < 0; y++) {
                for (int z = 0; z < 32; z++) {
                    counts.merge(OreGrade.of(seed, new BlockPos(x, y, z)), 1, Integer::sum);
                    total++;
                }
            }
        }
        for (OreGrade grade : OreGrade.values()) {
            double share = counts.getOrDefault(grade, 0) / (double) total;
            helper.assertTrue(share > 0.05 && share < 0.8,
                    "Ore grade " + grade + " has an implausible share " + share + " (" + counts + ")");
        }
        helper.succeed();
    }

    /** A broken GT ore block drops raw ore multiplied by the grade of its position. */
    @GameTest(template = "empty")
    public static void oreGradeDropTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Block ore = ChemicalHelper.getBlock(TagPrefix.ore, GTMaterials.Copper);
        ItemStack rawOre = ChemicalHelper.get(TagPrefix.rawOre, GTMaterials.Copper);
        BlockState state = ore.defaultBlockState();

        for (int i = 0; i < 4; i++) {
            BlockPos pos = helper.absolutePos(new BlockPos(i, 1, 0));
            helper.setBlock(new BlockPos(i, 1, 0), state);
            List<ItemStack> drops = Block.getDrops(state, level, pos, null);
            int expected = OreGrade.of(level.getSeed(), pos).yield;
            int actual = drops.stream().filter(stack -> stack.is(rawOre.getItem()))
                    .mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(actual == expected,
                    "Expected " + expected + " raw copper at " + pos + ", got " + actual + " " + drops);
        }
        helper.succeed();
    }
}
