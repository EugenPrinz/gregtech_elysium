package com.gregtechceu.gtceu.integration.recipeviewer.widgets;

import com.gregtechceu.gtceu.common.mui.GTGuiTextures;
import com.gregtechceu.gtceu.radiation.ItemConversions;
import com.gregtechceu.gtceu.radiation.ItemRadiation;
import com.gregtechceu.gtceu.radiation.RadiationField;
import com.gregtechceu.gtceu.radiation.RadiationModule;
import com.gregtechceu.gtceu.utils.lang.FormattingUtil;

import net.minecraft.world.item.ItemStack;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.drawable.progress.ProgressDrawable;
import brachy.modularui.integration.recipeviewer.RecipeSlotRole;
import brachy.modularui.integration.recipeviewer.RecipeViewerSlotWidget;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.ProgressWidget;
import brachy.modularui.widgets.layout.Flow;

/** Shows what an item becomes because of radiation or radioactive decay, and what it takes. */
public class ItemConversionWidget extends ParentWidget<ItemConversionWidget> {

    public static final int WIDTH = 150, HEIGHT = 50;

    /** The radiation that the example on the page is about, in mSv/h. */
    private static final double EXAMPLE_RADIATION = 10_000;
    private static final int FULL_STACK = 64;

    public ItemConversionWidget(ItemConversions conversions, ItemConversions.Page page) {
        size(WIDTH, HEIGHT);
        double amount = page.conversion().amount();

        Flow column = Flow.col().sizeRel(1f)
                .child(Flow.row().coverChildren().marginTop(2).marginBottom(4)
                        .child(slot(page.input(), RecipeSlotRole.INPUT))
                        .child(new ProgressWidget().size(20).marginLeft(8).marginRight(8)
                                .texture(GTGuiTextures.PROGRESS_ARROW.get(null), ProgressDrawable.Direction.RIGHT)
                                .clientValue(() -> System.currentTimeMillis() % 4_000 / 4_000.0))
                        .child(slot(page.conversion().result(), RecipeSlotRole.OUTPUT)));
        if (conversions == ItemConversions.DECAY) {
            column.child(Text.lang("gtceu.radiation.page.time", formatHours(amount)).asWidget());
        } else {
            column.child(Text.lang("gtceu.radiation.page.dose", RadiationModule.formatDose(amount)).asWidget()
                    .marginBottom(2))
                    .child(Text.lang("gtceu.radiation.page.example",
                            RadiationModule.formatDose(EXAMPLE_RADIATION), formatHours(amount / EXAMPLE_RADIATION))
                            .asWidget()
                            .addTooltipLine(Text.lang("gtceu.radiation.page.example.tooltip",
                                    RadiationModule.formatDose(EXAMPLE_RADIATION),
                                    formatHours(amount / EXAMPLE_RADIATION / ItemRadiation.getShare(FULL_STACK)))));
        }
        child(column);
    }

    private static RecipeViewerSlotWidget<ItemStack, ?> slot(ItemStack stack, RecipeSlotRole role) {
        return RecipeViewerSlotWidget.create(ItemStack.class).value(stack).recipeSlotRole(role);
    }

    private static String formatHours(double hours) {
        return FormattingUtil.formatTime((long) (hours * RadiationField.SECONDS_PER_HOUR * 20)).trim();
    }
}
