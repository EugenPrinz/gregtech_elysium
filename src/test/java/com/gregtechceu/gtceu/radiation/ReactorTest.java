package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.block.MetaMachineBlock;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.multiblock.blueprint.StructureBlueprint;
import com.gregtechceu.gtceu.api.multiblock.error.SinglePredicateError;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.ingredient.FluidIngredient;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.gametest.util.TestUtils;
import com.gregtechceu.gtceu.radiation.reactor.FastReactorMachine;
import com.gregtechceu.gtceu.radiation.reactor.ReactorAssembly;
import com.gregtechceu.gtceu.radiation.reactor.ReactorCore;
import com.gregtechceu.gtceu.radiation.reactor.ReactorMachine;
import com.gregtechceu.gtceu.radiation.reactor.WaterReactorCore;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import com.tterrag.registrate.util.entry.BlockEntry;
import com.tterrag.registrate.util.entry.ItemEntry;
import lombok.experimental.ExtensionMethod;

/** The rules of the reactor core. */
@PrefixGameTestTemplate(false)
@GameTestHolder(GTCEu.MOD_ID)
@ExtensionMethod(TestUtils.class)
public class ReactorTest {

    private static final double UNLIMITED = 1.0E9;

    private static void assertClose(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) <= Math.max(1.0E-3, Math.abs(expected) * 1.0E-2),
                what + " should be " + expected + ", is " + actual);
    }

    /** F is plutonium, B a blanket, C a channel, R a reflector, A an absorber. U, W and G are for the water reactor. */
    private static ReactorAssembly[] layout(String... rows) {
        String cells = String.join("", rows);
        ReactorAssembly[] assemblies = new ReactorAssembly[ReactorCore.CELLS];
        for (int cell = 0; cell < ReactorCore.CELLS; cell++) {
            ItemEntry<? extends Item> item = switch (cells.charAt(cell)) {
                case 'F' -> RadiationContent.PLUTONIUM_ASSEMBLY;
                case 'B' -> RadiationContent.URANIUM_238_ASSEMBLY;
                case 'C' -> RadiationContent.SODIUM_CHANNEL;
                case 'R' -> RadiationContent.REFLECTOR_ASSEMBLY;
                case 'A' -> RadiationContent.ABSORBER_ASSEMBLY;
                case 'U' -> RadiationContent.ENRICHED_URANIUM_ASSEMBLY;
                case 'W' -> RadiationContent.WATER_CHANNEL;
                case 'G' -> RadiationContent.GRAPHITE_ASSEMBLY;
                default -> null;
            };
            if (item != null) assemblies[cell] = ReactorAssembly.get(item.asStack());
        }
        return assemblies;
    }

    private static final String[] ENERGY = { "RFCFR", "FCFCF", "CFCFC", "FCFCF", "RFCFR" };

    @GameTest(template = "empty", batch = "reactor")
    public static void reactorNeighborsTest(GameTestHelper helper) {
        ReactorAssembly[] cells = layout(".....", ".RF..", "..FA.", ".....", ".....");
        // one other fuel and one reflector
        assertClose(helper, new ReactorCore().getMultiplier(cells, 7, 0), 1.5, "Fuel next to fuel and a reflector");
        assertClose(helper, new ReactorCore().getMultiplier(cells, 12, 0), 1.25, "Fuel next to a withdrawn absorber");
        assertClose(helper, new ReactorCore().getMultiplier(cells, 12, 1), 0.5, "Fuel next to an inserted absorber");
        assertClose(helper, new ReactorCore().getMultiplier(cells, 6, 0), 0, "A reflector isn't fuel");
        // the next row doesn't begin next to the end of this one
        cells = layout("....F", "F....", ".....", ".....", ".....");
        assertClose(helper, new ReactorCore().getMultiplier(cells, 4, 0), 1, "Fuel at the edge");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reactor")
    public static void reactorCoolingTest(GameTestHelper helper) {
        ReactorCore core = new ReactorCore();
        ReactorAssembly[] cells = layout(ENERGY);
        double cooling = 0;
        for (int i = 0; i < 1_200; i++) cooling = core.update(cells, true, 0, UNLIMITED, 1);
        assertClose(helper, core.getTotalPower(), 7_168, "Power");
        helper.assertTrue(core.getHighestTemperature() > 350 && core.getHighestTemperature() < ReactorCore.WARM,
                "It should stay in the normal range, is " + core.getHighestTemperature());
        helper.assertTrue(cooling > 6_700 && cooling < 7_168, "Nearly all heat should be taken, is " + cooling);

        // off: no power, and it cools down
        for (int i = 0; i < 1_200; i++) core.update(cells, false, 0, UNLIMITED, 1);
        assertClose(helper, core.getTotalPower(), 0, "Power after it was switched off");
        helper.assertTrue(core.getHighestTemperature() < 250, "It should be cold, is " + core.getHighestTemperature());
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reactor")
    public static void reactorMeltdownTest(GameTestHelper helper) {
        ReactorCore core = new ReactorCore();
        ReactorAssembly[] cells = layout(ENERGY);
        int seconds = 0, warning = 0;
        while (core.getHighestTemperature() < ReactorCore.MELTING && seconds < 3_000) {
            helper.assertTrue(core.update(cells, true, 0, 0, 1) == 0, "There is nothing that could cool");
            seconds++;
            if (core.getHighestTemperature() < ReactorCore.WARM) warning = seconds;
        }
        helper.assertTrue(seconds > 300 && seconds < 600, "It should melt after some minutes, not " + seconds + " s");
        helper.assertTrue(seconds - warning > 120, "It should be too warm at least 2 minutes earlier, not " +
                (seconds - warning) + " s");

        // too dense, even with a channel and all the sodium in the world
        core = new ReactorCore();
        cells = layout("FFFFF", "FFFFF", "FFCFF", "FFFFF", "FFFFF");
        for (int i = 0; i < 600; i++) core.update(cells, true, 0, UNLIMITED, 1);
        helper.assertTrue(core.getHighestTemperature() > ReactorCore.MELTING, "Only fuel should be too much");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reactor")
    public static void reactorBreedingTest(GameTestHelper helper) {
        ReactorCore core = new ReactorCore();
        ReactorAssembly[] cells = layout("BBBBB", "BFCFB", "BCFCB", "BFCFB", "BBBBB");
        for (int i = 0; i < 600; i++) core.update(cells, true, 0, UNLIMITED, 1);
        // the corner of the core has no fuel next to it, the cell beside it has one
        assertClose(helper, core.getFlux(cells, 0), 0, "Radiation in the corner");
        assertClose(helper, core.getFlux(cells, 1), 10_000, "Radiation next to fuel");

        double hour = RadiationField.SECONDS_PER_HOUR, burned = 0, bred = 0;
        for (int cell = 0; cell < ReactorCore.CELLS; cell++) {
            if (cells[cell].kind() == ReactorAssembly.Kind.FUEL) burned += core.getProgress(cells, cell, hour);
            if (cells[cell].kind() == ReactorAssembly.Kind.BLANKET) bred += core.getProgress(cells, cell, hour);
        }
        assertClose(helper, burned, 5 / 144.0, "Fuel used up per hour");
        helper.assertTrue(bred > 1.3 * burned, "This layout should breed more than it burns, " + bred / burned);
        helper.succeed();
    }

    /** {@link GameTestHelper#relativePos} is wrong if the test is rotated, so this needs the real position. */
    static MetaMachine setMachine(GameTestHelper helper, BlockPos pos, MachineDefinition definition) {
        helper.getLevel().setBlockAndUpdate(pos, definition.defaultBlockState());
        return (MetaMachine) helper.getLevel().getBlockEntity(pos);
    }

    /** Also removes the radiation of all containers, they can be checked because of a player in another test. */
    static void clear(ServerLevel level, BlockPos from, BlockPos to) {
        for (BlockPos block : BlockPos.betweenClosed(from, to)) {
            level.removeBlock(block, false);
        }
        ChunkPos.rangeClosed(new ChunkPos(from), new ChunkPos(to))
                .forEach(chunk -> RadiationContainers.checkChunk(level, level.getChunk(chunk.x, chunk.z)));
    }

    private static final String[] WATER = { "UWUWU", "WUWUW", "UWUWU", "WUWUW", "UWUWU" };
    private static final String[] GRAPHITE = { "UGUGU", "WUWUW", "UGUGU", "WUWUW", "UGUGU" };

    @GameTest(template = "empty", batch = "reactor")
    public static void waterReactorPowerTest(GameTestHelper helper) {
        WaterReactorCore core = new WaterReactorCore();
        ReactorAssembly[] cells = layout("UU...", "UWUG.", "..A..", ".....", ".....");
        assertClose(helper, core.getMultiplier(cells, 0, 0), 0.1, "Fuel next to fuel");
        assertClose(helper, core.getMultiplier(cells, 1, 0), 0.4, "Fuel next to water");
        assertClose(helper, core.getMultiplier(cells, 7, 0), 0.9, "Fuel between water and graphite");
        assertClose(helper, core.getMultiplier(cells, 7, 1), 0.18, "Fuel next to an inserted absorber");

        double water = runWaterReactor(helper, WATER), graphite = runWaterReactor(helper, GRAPHITE);
        helper.assertTrue(water > 2_000 && water < 2_300, "Power with water: " + water);
        helper.assertTrue(graphite > 1.25 * water, "Graphite should be stronger: " + graphite);
        helper.succeed();
    }

    private static double runWaterReactor(GameTestHelper helper, String[] rows) {
        WaterReactorCore core = new WaterReactorCore();
        ReactorAssembly[] cells = layout(rows);
        for (int i = 0; i < 1_200; i++) core.update(cells, true, 0, UNLIMITED, 1);
        helper.assertTrue(core.getHighestTemperature() < WaterReactorCore.WARM,
                "It should stay in the normal range, is " + core.getHighestTemperature());
        return core.getTotalPower();
    }

    /** The reason to choose one or the other: what happens without water. */
    @GameTest(template = "empty", batch = "reactor")
    public static void waterReactorWithoutWaterTest(GameTestHelper helper) {
        for (String[] rows : new String[][] { WATER, GRAPHITE }) {
            WaterReactorCore core = new WaterReactorCore();
            ReactorAssembly[] cells = layout(rows);
            for (int i = 0; i < 600; i++) core.update(cells, true, 0, UNLIMITED, 1);
            double power = core.getTotalPower();
            for (int i = 0; i < 3_600; i++) core.update(cells, true, 0, 0, 1);
            if (rows == WATER) {
                helper.assertTrue(core.getTotalPower() < 0.15 * power, "It should stop: " + core.getTotalPower());
                helper.assertTrue(core.getHighestTemperature() < WaterReactorCore.WARM,
                        "It should stay cool: " + core.getHighestTemperature());
                // and it starts again
                for (int i = 0; i < 600; i++) core.update(cells, true, 0, UNLIMITED, 1);
                assertClose(helper, core.getTotalPower(), power, "Power with water again");
            } else {
                helper.assertTrue(core.getHighestTemperature() > ReactorCore.MELTING,
                        "Graphite should melt it: " + core.getHighestTemperature());
            }
        }
        helper.succeed();
    }

    /** Like {@link TestUtils#formMultiblock}, but also tells what is wrong. */
    static void form(GameTestHelper helper, MultiblockControllerMachine controller) {
        controller.checkAndFormStructure();
        var state = controller.getDefaultPatternState();
        helper.assertTrue(controller.isFormed(), "It didn't form: " + state.getState() + " " +
                state.getErrors().stream().map(error -> error instanceof SinglePredicateError count ?
                        count.debugName + " " + count.type + " " + count.actualCount :
                        error.type().id().getPath() + " at " + error.pos().subtract(controller.getBlockPos())).toList());
    }

    /** Everything except hatches, there are casings instead of them. The controller faces south. */
    static FastReactorMachine build(GameTestHelper helper, BlockPos pos) {
        return (FastReactorMachine) build(helper, pos, GTMultiMachines.FAST_REACTOR, GTBlocks.CASING_REACTOR);
    }

    private static ReactorMachine build(GameTestHelper helper, BlockPos pos, MachineDefinition definition,
                                        BlockEntry<Block> casing) {
        ReactorMachine reactor = (ReactorMachine) setMachine(helper, pos, definition);
        reactor.setFrontFacing(Direction.SOUTH);
        var blueprint = StructureBlueprint.of(reactor, StructureBlueprint.defaultSettings(reactor), false, item -> 0);
        for (StructureBlueprint.Cell cell : blueprint.getCells()) {
            if (cell.pos().equals(pos) || cell.expected().isAir()) continue;
            boolean hatch = cell.expected().getBlock() instanceof MetaMachineBlock;
            helper.getLevel().setBlockAndUpdate(cell.pos(), hatch ? casing.getDefaultState() : cell.expected());
        }
        return reactor;
    }

    @GameTest(template = "empty", batch = "reactor_meltdown")
    public static void reactorDestructionTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(BlockPos.ZERO).atY(250);
        FastReactorMachine reactor = build(helper, pos);
        reactor.getInventory().storage.setStackInSlot(0, RadiationContent.PLUTONIUM_ASSEMBLY.asStack());

        helper.startSequence()
                .thenExecuteAfter(2, reactor::meltDown)
                .thenExecuteAfter(2, () -> {
                    double radiation = RadiationField.get(level).getRadiation(Vec3.atCenterOf(pos.north(2).above(6)));
                    int casings = 0, corium = 0;
                    boolean controllerLeft = level.getBlockState(pos).is(GTMultiMachines.FAST_REACTOR.getBlock());
                    for (BlockPos block : BlockPos.betweenClosed(pos.offset(-3, -1, -4), pos.offset(3, 4, 0))) {
                        if (level.getBlockState(block).is(GTBlocks.CASING_REACTOR.get())) casings++;
                        if (level.getBlockState(block).is(RadiationContent.CORIUM.get())) corium++;
                        level.removeBlock(block, false);
                    }
                    helper.assertFalse(controllerLeft, "The controller should be gone");
                    helper.assertTrue(casings < 55, "The casing should be damaged, there are " + casings + " left");
                    helper.assertTrue(corium >= 9, "The core should be corium, there are only " + corium);
                    helper.assertTrue(radiation > 1_000 && radiation < RadiationField.MAX_RADIATION,
                            "It should be deadly above it, but is " + radiation);
                })
                .thenSucceed();
    }

    /** Builds a whole reactor, runs it until the fuel is used up, and checks the sodium and the buses. */
    @GameTest(template = "empty", batch = "reactor_machine", timeoutTicks = 2_000)
    public static void fastReactorTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(BlockPos.ZERO).atY(250);
        FastReactorMachine reactor = build(helper, pos);
        var sodium = (FluidHatchPartMachine) setMachine(helper, pos.east(), GTMachines.FLUID_IMPORT_HATCH[GTValues.EV]);
        var hotSodium = (FluidHatchPartMachine) setMachine(helper, pos.west(), GTMachines.FLUID_EXPORT_HATCH[GTValues.EV]);
        var input = (ItemBusPartMachine) setMachine(helper, pos.above(), GTMachines.ITEM_IMPORT_BUS[GTValues.EV]);
        var output = (ItemBusPartMachine) setMachine(helper, pos.below(), GTMachines.ITEM_EXPORT_BUS[GTValues.EV]);

        var inventory = reactor.getInventory().storage;
        // one fuel assembly with a channel beside it, that is nearly used up
        ItemStack old = RadiationContent.PLUTONIUM_ASSEMBLY.asStack();
        old.getOrCreateTag().putDouble("gtceu_reactor_progress", 0.9999);
        inventory.setStackInSlot(12, old);
        inventory.setStackInSlot(13, RadiationContent.SODIUM_CHANNEL.asStack());
        // more heat, so that it gets hot faster
        for (int cell : new int[] { 7, 8, 11, 17 }) {
            inventory.setStackInSlot(cell, RadiationContent.PLUTONIUM_ASSEMBLY.asStack());
        }
        input.getInventory().storage.setStackInSlot(0, RadiationContent.URANIUM_235_ASSEMBLY.asStack());
        input.getInventory().storage.setStackInSlot(1, RadiationContent.PLUTONIUM_ASSEMBLY.asStack());
        sodium.tank.setFluidInTank(0, GTMaterials.Sodium.getFluid(20_000));

        helper.startSequence()
                .thenExecuteAfter(5, () -> form(helper, reactor))
                .thenWaitUntil(() -> helper.assertTrue(reactor.isFormed(), "The reactor should form"))
                .thenExecute(() -> {
                    helper.assertTrue(reactor.getPower() == 0, "It should be off at first");
                    reactor.setWorkingEnabled(true);
                })
                .thenWaitUntil(() -> helper.assertTrue(
                        output.getInventory().getStackInSlot(0).is(RadiationContent.SPENT_ASSEMBLY.get()),
                        "The spent assembly should be in the output bus"))
                .thenExecuteAfter(25, () -> {
                    helper.assertTrue(inventory.getStackInSlot(12).is(RadiationContent.PLUTONIUM_ASSEMBLY.get()),
                            "The same kind of fuel should replace it, not " + inventory.getStackInSlot(12));
                    helper.assertTrue(input.getInventory().getStackInSlot(0)
                            .is(RadiationContent.URANIUM_235_ASSEMBLY.get()), "The other fuel should be left");
                })
                .thenWaitUntil(() -> helper.assertTrue(hotSodium.tank.getFluidInTank(0).getAmount() > 100,
                        "There should be hot sodium, the core has " + reactor.getHighestTemperature() + " °C"))
                .thenExecute(() -> {
                    int hot = hotSodium.tank.getFluidInTank(0).getAmount();
                    int cold = sodium.tank.getFluidInTank(0).getAmount();
                    double radiation = RadiationField.get(level).getRadiation(Vec3.atCenterOf(pos.north(8)));
                    inventory.clear();
                    clear(level, pos.offset(-3, -1, -4), pos.offset(3, 4, 0));
                    helper.assertTrue(hot + cold == 20_000, "No sodium should get lost, there is " + (hot + cold));
                    helper.assertTrue(radiation > 1, "A running reactor should radiate, but there is only " + radiation);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", batch = "water_reactor_machine", timeoutTicks = 3_000)
    public static void waterReactorTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(BlockPos.ZERO).atY(250);
        ReactorMachine reactor = build(helper, pos, GTMultiMachines.WATER_REACTOR, GTBlocks.CASING_WATER_REACTOR);
        var water = (FluidHatchPartMachine) setMachine(helper, pos.east(), GTMachines.FLUID_IMPORT_HATCH[GTValues.EV]);
        var steam = (FluidHatchPartMachine) setMachine(helper, pos.west(), GTMachines.FLUID_EXPORT_HATCH[GTValues.EV]);
        // what turbines give back, so the water can go around
        water.tank.setFluidInTank(0, GTMaterials.DistilledWater.getFluid(10_000));

        var inventory = reactor.getInventory().storage;
        helper.assertFalse(inventory.insertItem(0, RadiationContent.PLUTONIUM_ASSEMBLY.asStack(), true).isEmpty(),
                "Fuel of the other reactor shouldn't fit in");
        helper.assertTrue(inventory.insertItem(0, RadiationContent.ABSORBER_ASSEMBLY.asStack(), true).isEmpty(),
                "Absorbers are for both");
        String layout = String.join("", GRAPHITE);
        for (int cell = 0; cell < ReactorCore.CELLS; cell++) {
            inventory.setStackInSlot(cell, switch (layout.charAt(cell)) {
                case 'U' -> RadiationContent.ENRICHED_URANIUM_ASSEMBLY.asStack();
                case 'G' -> RadiationContent.GRAPHITE_ASSEMBLY.asStack();
                default -> RadiationContent.WATER_CHANNEL.asStack();
            });
        }

        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    form(helper, reactor);
                    reactor.setWorkingEnabled(true);
                })
                .thenWaitUntil(() -> helper.assertTrue(steam.tank.getFluidInTank(0).getAmount() > 50_000,
                        "There is too little steam, the core has " + reactor.getHighestTemperature() + " °C"))
                .thenExecute(() -> {
                    int boiled = steam.tank.getFluidInTank(0).getAmount();
                    int used = 10_000 - water.tank.getFluidInTank(0).getAmount();
                    inventory.clear();
                    clear(level, pos.offset(-3, -1, -4), pos.offset(3, 4, 0));
                    helper.assertTrue(Math.abs(used - boiled / 160.0) <= 1,
                            boiled + " mB of steam should need 1/160 of water, not " + used);
                })
                .thenSucceed();
    }

    /** The other half of the loop: large turbines give back as much water as the reactor needs for this steam. */
    @GameTest(template = "empty", batch = "reactor")
    public static void turbineWaterTest(GameTestHelper helper) {
        var recipe = (GTRecipe) helper.getLevel().getRecipeManager().byKey(GTCEu.id("steam_turbine/steam")).orElseThrow();
        var steam = (FluidIngredient) recipe.getInputContents(FluidRecipeCapability.CAP).get(0).content();
        var water = (FluidIngredient) recipe.getOutputContents(FluidRecipeCapability.CAP).get(0).content();
        helper.assertTrue(water.test(GTMaterials.DistilledWater.getFluid(1_000)), "It should give back distilled water");
        int steamPerWater = ConfigHolder.INSTANCE.machines.largeBoilers.steamPerWater;
        helper.assertTrue(steam.getAmount() == water.getAmount() * steamPerWater,
                steam.getAmount() + " mB of steam give back " + water.getAmount() + " mB of water");
        helper.succeed();
    }
}
