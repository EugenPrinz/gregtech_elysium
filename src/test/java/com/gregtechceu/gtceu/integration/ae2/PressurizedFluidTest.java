package com.gregtechceu.gtceu.integration.ae2;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageCells;
import appeng.core.definitions.AEItems;
import appeng.helpers.externalstorage.GenericStackInv;
import appeng.me.storage.ExternalStorageFacade;
import appeng.me.storage.NetworkStorage;

/**
 * High pressure steam has to stay out of ME networks, otherwise they replace steel pipes for free
 */
@GameTestHolder(GTCEu.MOD_ID)
@PrefixGameTestTemplate(false)
public class PressurizedFluidTest {

    private static final String BATCH = "aePressure";
    private static final IActionSource SOURCE = IActionSource.empty();

    private static void assertTakesOnlyOrdinarySteam(GameTestHelper helper, String what, MEStorage storage) {
        helper.assertTrue(storage.insert(AEFluidKey.of(GTMaterials.Steam.getFluid()), 1000, Actionable.SIMULATE,
                SOURCE) > 0, what + " doesn't take ordinary steam");
        helper.assertTrue(storage.insert(AEFluidKey.of(GTMaterials.HighPressureSteam.getFluid()), 1000,
                Actionable.MODULATE, SOURCE) == 0, what + " takes high pressure steam");
    }

    @GameTest(template = "empty_5x5", batch = BATCH)
    public static void networkRefusesPressurizedFluidsTest(GameTestHelper helper) {
        var cell = StorageCells.getCellInventory(AEItems.FLUID_CELL_1K.stack(), null);
        assertTakesOnlyOrdinarySteam(helper, "Storage cell", cell);

        // the creative way in is closed as well: the network itself refuses, whatever is connected to it
        NetworkStorage network = new NetworkStorage();
        network.mount(0, new GenericStackInv(null, 9));
        assertTakesOnlyOrdinarySteam(helper, "Network", network);

        GenericStackInv buffer = new GenericStackInv(null, 9);
        assertTakesOnlyOrdinarySteam(helper, "Interface", buffer);
        helper.assertTrue(buffer.insert(0, AEFluidKey.of(GTMaterials.HighPressureSteam.getFluid()), 1000,
                Actionable.SIMULATE) == 0, "Interface slot takes high pressure steam");
        helper.succeed();
    }

    @GameTest(template = "empty_5x5", batch = BATCH)
    public static void storageBusDoesNotSeePressurizedFluidsTest(GameTestHelper helper) {
        FluidTank tank = new FluidTank(16000);
        var facade = ExternalStorageFacade.of(tank);
        assertTakesOnlyOrdinarySteam(helper, "Storage bus", facade);

        tank.setFluid(GTMaterials.HighPressureSteam.getFluid(5000));
        helper.assertTrue(facade.getStackInSlot(0) == null, "Import bus sees high pressure steam");
        helper.assertTrue(facade.getAvailableStacks().isEmpty(), "Storage bus lists high pressure steam");
        helper.assertTrue(facade.extract(AEFluidKey.of(GTMaterials.HighPressureSteam.getFluid()), 1000,
                Actionable.MODULATE, SOURCE) == 0, "Storage bus extracts high pressure steam");
        helper.assertTrue(tank.getFluidAmount() == 5000, "Steam was taken out of the tank");

        tank.setFluid(new FluidStack(GTMaterials.Steam.getFluid(), 5000));
        helper.assertTrue(facade.extract(AEFluidKey.of(GTMaterials.Steam.getFluid()), 1000,
                Actionable.MODULATE, SOURCE) == 1000, "Storage bus doesn't extract ordinary steam");
        helper.succeed();
    }
}
