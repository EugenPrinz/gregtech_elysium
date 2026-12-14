package com.gregtechceu.gtceu.common.machine.multiblock.steam;

import com.gregtechceu.gtceu.api.block.property.GTBlockStateProperties;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.fluids.SteamGrade;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.machine.multiblock.part.SteamHatchPartMachine;
import com.gregtechceu.gtceu.common.mui.GTMultiblockTextUtil;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.utils.lang.FormattingUtil;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.BooleanSyncValue;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import lombok.Getter;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * A big hammer after the one of James Nasmyth. A blow takes a lot of high pressure steam at once, so the hammer has its
 * own receiver which is filled between the blows. Few boilers are enough to run it, but then it strikes less often.
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class SteamHammerMachine extends WorkableMultiblockMachine implements IMuiMachine {

    /** Keys of the recipe data */
    public static final String BLOWS = "hammer_blows", STEAM_PER_BLOW = "steam_per_blow";

    public static final SteamGrade STEAM = SteamGrade.HIGH;
    public static final int RECEIVER_CAPACITY = 64 * FluidType.BUCKET_VOLUME;
    /** How fast the receiver can be filled, in mB per tick */
    private static final int MAX_FLOW = 1000;
    private static final int FILL_INTERVAL = 5;

    /** Time between two blows */
    public static final int BLOW_TICKS = 40;
    /** Time the head needs to fall down */
    public static final int FALL_TICKS = 5;
    private static final int REST_TICKS = 4;
    private static final int LIFT_TICKS = 24;

    /** Position of the head relative to the controller: in the middle of the hammer, behind the controller */
    public static final int HEAD_DISTANCE = 3, HEAD_HEIGHT = 4, STROKE = 2;

    @SaveField
    @Getter
    private int receiverSteam = 0;
    /** Game time at which the head started to fall */
    @SyncToClient
    @Getter
    private long lastBlowTime = Long.MIN_VALUE / 2;

    /** The controller may already look elsewhere when the structure breaks */
    @Nullable
    private BlockPos formedHeadPos;
    private final List<NotifiableFluidTank> steamTanks = new ArrayList<>();
    @Nullable
    private TickableSubscription hammerSubs;

    public SteamHammerMachine(BlockEntityCreationInfo info) {
        super(info, new SteamHammerLogic());
    }

    //////////////////////////////////////
    // ******* Structure ********//
    //////////////////////////////////////

    @Override
    public void formStructure(String substructureName) {
        super.formStructure(substructureName);
        steamTanks.clear();
        for (var part : getParts()) {
            if (part instanceof SteamHatchPartMachine hatch && hatch.getSteamGrade() == STEAM) {
                steamTanks.add(hatch.tank);
            }
        }
        formedHeadPos = getHeadPos();
        setHeadActive(true);
        hammerSubs = subscribeServerTick(hammerSubs, this::tickHammer);
    }

    @Override
    public void invalidateStructure(String name) {
        super.invalidateStructure(name);
        steamTanks.clear();
        setHeadActive(false);
        unsubscribeHammer();
    }

    @Override
    public void onUnload() {
        super.onUnload();
        unsubscribeHammer();
    }

    private void unsubscribeHammer() {
        if (hammerSubs != null) {
            hammerSubs.unsubscribe();
            hammerSubs = null;
        }
    }

    /**
     * @return the block in the middle of the lowest layer of the head
     */
    public BlockPos getHeadPos() {
        return getBlockPos().relative(getFrontFacing().getOpposite(), HEAD_DISTANCE).above(HEAD_HEIGHT);
    }

    /** The blocks of the head are hidden in a formed hammer, the renderer draws the moving head instead */
    private void setHeadActive(boolean active) {
        if (!(getLevel() instanceof ServerLevel level)) return;
        BlockPos center = formedHeadPos;
        if (center == null) return;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 1, 1))) {
            if (!level.isLoaded(pos)) continue;
            var state = level.getBlockState(pos);
            if (!state.is(GTBlocks.STEAM_HAMMER_HEAD.get()) ||
                    state.getValue(GTBlockStateProperties.ACTIVE) == active) {
                continue;
            }
            level.setBlock(pos, state.setValue(GTBlockStateProperties.ACTIVE, active), Block.UPDATE_CLIENTS);
        }
    }

    //////////////////////////////////////
    // ********* Blows **********//
    //////////////////////////////////////

    private void tickHammer() {
        if (getOffsetTimer() % FILL_INTERVAL == 0) fillReceiver();
        if (getLevel().getGameTime() == lastBlowTime + FALL_TICKS) strike();
    }

    private void fillReceiver() {
        int wanted = Math.min(MAX_FLOW * FILL_INTERVAL, RECEIVER_CAPACITY - receiverSteam);
        for (NotifiableFluidTank tank : steamTanks) {
            if (wanted <= 0) break;
            int drained = tank.drainInternal(wanted, FluidAction.EXECUTE).getAmount();
            wanted -= drained;
            receiverSteam += drained;
        }
    }

    /**
     * Let the head fall if there is enough steam to lift it again.
     */
    private boolean startBlow(int steam) {
        if (receiverSteam < steam) return false;
        receiverSteam -= steam;
        lastBlowTime = getLevel().getGameTime();
        syncDataHolder.markClientSyncFieldDirty("lastBlowTime");
        return true;
    }

    private void strike() {
        if (!(getLevel() instanceof ServerLevel level)) return;
        Vec3 anvil = Vec3.atBottomCenterOf(getHeadPos().below(STROKE));
        level.sendParticles(ParticleTypes.LAVA, anvil.x, anvil.y + 0.1, anvil.z, 6, 0.8, 0, 0.8, 0);
        level.sendParticles(ParticleTypes.CLOUD, anvil.x, anvil.y + 0.1, anvil.z, 10, 1, 0, 1, 0.05);
        if (ConfigHolder.INSTANCE.machines.machineSounds) {
            level.playSound(null, anvil.x, anvil.y, anvil.z, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1.2f, 0.5f);
        }
        AABB strikeZone = new AABB(anvil.x - 1.5, anvil.y, anvil.z - 1.5, anvil.x + 1.5, anvil.y + STROKE,
                anvil.z + 1.5);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, strikeZone)) {
            entity.hurt(level.damageSources().anvil(null), Float.MAX_VALUE);
        }
    }

    /**
     * @param time game time including the partial tick
     * @return how far the head is below its resting position, in blocks
     */
    public float getHeadOffset(double time) {
        double ticks = time - lastBlowTime;
        if (ticks < 0 || ticks >= FALL_TICKS + REST_TICKS + LIFT_TICKS) return 0;
        if (ticks < FALL_TICKS) {
            double fall = ticks / FALL_TICKS;
            return (float) (STROKE * fall * fall);
        }
        if (ticks < FALL_TICKS + REST_TICKS) return STROKE;
        double lift = (ticks - FALL_TICKS - REST_TICKS) / LIFT_TICKS;
        return (float) (STROKE * (0.5 + 0.5 * Math.cos(Math.PI * lift)));
    }

    //////////////////////////////////////
    // ********** GUI ***********//
    //////////////////////////////////////

    @Override
    public void buildMainUI(ParentWidget<?> mainWidget, PosGuiData guiData, PanelSyncManager syncManager,
                            UISettings settings) {
        mainWidget.child(getMainTextPanel(syncManager).margin(4, 2));
    }

    @Override
    public List<IWidget> getWidgetsForDisplay(PanelSyncManager syncManager) {
        List<IWidget> widgets = new ArrayList<>();
        BooleanSyncValue isFormed = syncManager.getOrCreateSyncHandler("isFormed", BooleanSyncValue.class,
                () -> new BooleanSyncValue(this::isFormed));
        IntSyncValue steam = new IntSyncValue(this::getReceiverSteam);
        syncManager.syncValue("receiverSteam", steam);

        widgets.add(Text.dynamic(() -> Component.translatable("gui.gtceu.machine.steam_hammer.receiver",
                FormattingUtil.formatNumbers(steam.getIntValue()), FormattingUtil.formatNumbers(RECEIVER_CAPACITY)))
                .asWidget()
                .setEnabledIf(w -> isFormed.getBoolValue()));
        widgets.add(GTMultiblockTextUtil.addWorkingStatusLine(this, syncManager));
        widgets.addAll(GTMultiblockTextUtil.addRecipeFailReasonLines(this, syncManager));
        widgets.add(GTMultiblockTextUtil.addProgressLine(this, syncManager));
        widgets.add(GTMultiblockTextUtil.addOutputLines(this, syncManager));
        return widgets;
    }

    /**
     * A recipe is a row of blows. The work waits before each of them until there is enough steam.
     */
    public static class SteamHammerLogic extends RecipeLogic {

        @SaveField
        private boolean blowStarted = false;

        @Override
        public SteamHammerMachine getMachine() {
            return (SteamHammerMachine) super.getMachine();
        }

        @Override
        protected List<Class<?>> validMachineClasses() {
            return List.of(SteamHammerMachine.class);
        }

        @Override
        public void setupRecipe(GTRecipe recipe) {
            super.setupRecipe(recipe);
            blowStarted = false;
        }

        @Override
        public void handleRecipeWorking() {
            if (progress % BLOW_TICKS == 0 && !blowStarted) {
                if (lastRecipe == null || !getMachine().startBlow(lastRecipe.data.getInt(STEAM_PER_BLOW))) {
                    setWaiting(Component.translatable("gui.gtceu.machine.steam_hammer.low_steam"));
                    return;
                }
                blowStarted = true;
            }
            super.handleRecipeWorking();
            if (progress % BLOW_TICKS != 0) blowStarted = false;
        }
    }
}
