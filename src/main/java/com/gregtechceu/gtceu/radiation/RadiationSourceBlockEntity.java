package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.api.mui.GTGuiScreen;
import com.gregtechceu.gtceu.common.mui.GTGuiTextures;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import brachy.modularui.api.IUIHolder;
import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.ModularPanel;
import brachy.modularui.screen.ModularScreen;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.DoubleSyncValue;
import brachy.modularui.value.sync.EnumSyncValue;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widgets.CycleButtonWidget;
import brachy.modularui.widgets.SliderWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import lombok.Getter;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

@Getter
public class RadiationSourceBlockEntity extends BlockEntity implements IRadiationSource, IUIHolder<PosGuiData> {

    private static final int MAX_STRENGTH = (int) RadiationField.MAX_RADIATION;
    private static final int MAX_SIZE = 16;
    private static final int MIN_ANGLE = 5, MAX_ANGLE = 90;

    private static final int PANEL_WIDTH = 176, ROW_HEIGHT = 16, LABEL_WIDTH = 60, CONTROL_WIDTH = 102;

    private Form form = Form.POINT;
    private int strength = 1_000;
    /** The radius of a sphere, the length of a line, or how far a box goes in every direction. */
    private int size = 3;
    /** Between the axis and the side of a cone, in degrees. */
    private int angle = 30;
    private Direction direction = Direction.UP;
    private DebugView debugView = DebugView.OFF;

    public RadiationSourceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    //////////////////////////////////////
    // ********** Source ***********//
    //////////////////////////////////////

    @Override
    public double getRadiationStrength() {
        return strength;
    }

    @Override
    public RadiationShape getRadiationShape() {
        BlockPos pos = getBlockPos();
        Vec3 center = Vec3.atCenterOf(pos);
        return switch (form) {
            case POINT -> new RadiationShape.Point(center);
            case SPHERE -> new RadiationShape.Sphere(center, size);
            case BOX -> RadiationShape.box(pos.offset(-size, -size, -size), pos.offset(size, size, size));
            case LINE -> createLine(direction);
            case CONE -> new RadiationShape.Cone(center, Vec3.atLowerCornerOf(direction.getNormal()), angle);
            case CORNER -> new RadiationShape.Compound(List.of(createLine(direction),
                    createLine(direction.getAxis().isVertical() ? Direction.EAST : direction.getClockWise())));
        };
    }

    private RadiationShape createLine(Direction direction) {
        return new RadiationShape.Segment(Vec3.atCenterOf(getBlockPos()),
                Vec3.atCenterOf(getBlockPos().relative(direction, size)));
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (getLevel() != null) RadiationField.get(getLevel()).addSource(this);
    }

    /** Called when the block is removed, and when the chunk is unloaded. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        if (getLevel() != null) RadiationField.get(getLevel()).removeSource(this);
    }

    //////////////////////////////////////
    // ********* Settings **********//
    //////////////////////////////////////

    public void setForm(Form form) {
        this.form = form;
        onChanged();
    }

    public void setStrength(int strength) {
        this.strength = Mth.clamp(strength, 1, MAX_STRENGTH);
        onChanged();
    }

    public void setSize(int size) {
        this.size = Mth.clamp(size, 1, MAX_SIZE);
        onChanged();
    }

    public void setAngle(int angle) {
        this.angle = Mth.clamp(angle, MIN_ANGLE, MAX_ANGLE);
        onChanged();
    }

    public void setDirection(Direction direction) {
        this.direction = direction;
        onChanged();
    }

    public void setDebugView(DebugView debugView) {
        this.debugView = debugView;
        onChanged();
    }

    private void onChanged() {
        setChanged();
        if (getLevel() != null && !getLevel().isClientSide) {
            getLevel().sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("form", form.getSerializedName());
        tag.putInt("strength", strength);
        tag.putInt("size", size);
        tag.putInt("angle", angle);
        tag.putString("direction", direction.getSerializedName());
        tag.putString("debug", debugView.getSerializedName());
    }

    @Override
    @SuppressWarnings("deprecation")
    public void load(CompoundTag tag) {
        super.load(tag);
        form = Form.CODEC.byName(tag.getString("form"), form);
        if (tag.contains("strength")) strength = Mth.clamp(tag.getInt("strength"), 1, MAX_STRENGTH);
        if (tag.contains("size")) size = Mth.clamp(tag.getInt("size"), 1, MAX_SIZE);
        if (tag.contains("angle")) angle = Mth.clamp(tag.getInt("angle"), MIN_ANGLE, MAX_ANGLE);
        direction = Direction.CODEC.byName(tag.getString("direction"), direction);
        debugView = DebugView.CODEC.byName(tag.getString("debug"), debugView);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    //////////////////////////////////////
    // ************ UI *************//
    //////////////////////////////////////

    @Override
    @OnlyIn(Dist.CLIENT)
    public ModularScreen createScreen(PosGuiData data, ModularPanel<?> mainPanel) {
        return new GTGuiScreen(mainPanel);
    }

    @Override
    public ModularPanel<?> buildUI(PosGuiData data, PanelSyncManager syncManager, UISettings settings) {
        return new ModularPanel<>("radiation_source")
                .width(PANEL_WIDTH)
                .coverChildrenHeight()
                .background(GTGuiTextures.BACKGROUND)
                .child(Flow.col()
                        .margin(7)
                        .widthRelOffset(1, -14)
                        .coverChildrenHeight()
                        .childPadding(3)
                        .child(Text.lang("block.gtceu.radiation_source").asWidget().height(ROW_HEIGHT - 4))
                        .child(row("shape", cycleButton(Form.class, this::getForm, this::setForm), () -> true))
                        .child(row("strength", new TextFieldWidget()
                                .value(new IntSyncValue(this::getStrength, this::setStrength).allowC2S())
                                .setNumbers(1, MAX_STRENGTH)
                                .size(CONTROL_WIDTH, ROW_HEIGHT), () -> true))
                        // every step is 10 times stronger
                        .child(row("strength_steps", new SliderWidget()
                                .value(new DoubleSyncValue(() -> Math.log10(strength),
                                        value -> setStrength((int) Math.round(Math.pow(10, value)))).allowC2S())
                                .bounds(0, Math.log10(MAX_STRENGTH))
                                .background(GTGuiTextures.FLUID_SLOT)
                                .size(CONTROL_WIDTH, ROW_HEIGHT), () -> true))
                        .child(row("size", slider(this::getSize, this::setSize, 1, MAX_SIZE),
                                () -> form.settings.contains(Setting.SIZE)))
                        .child(row("angle", slider(this::getAngle, this::setAngle, MIN_ANGLE, MAX_ANGLE),
                                () -> form.settings.contains(Setting.ANGLE)))
                        .child(row("direction",
                                cycleButton(Direction.class, this::getDirection, this::setDirection),
                                () -> form.settings.contains(Setting.DIRECTION)))
                        .child(row("debug", cycleButton(DebugView.class, this::getDebugView, this::setDebugView),
                                () -> true)));
    }

    /** Settings that the current shape doesn't have are hidden, but keep their place. */
    private IWidget row(String name, IWidget control, BooleanSupplier visible) {
        return Flow.row()
                .height(ROW_HEIGHT)
                .widthRel(1)
                .setEnabledIf(widget -> visible.getAsBoolean())
                .child(Text.dynamic(() -> getLabel(name)).asWidget().width(LABEL_WIDTH).height(ROW_HEIGHT))
                .child(control);
    }

    private Component getLabel(String name) {
        String key = "gtceu.radiation.source." + name;
        return switch (name) {
            case "size" -> Component.translatable(key, size);
            case "angle" -> Component.translatable(key, angle);
            default -> Component.translatable(key);
        };
    }

    private static SliderWidget slider(IntSupplier getter, IntConsumer setter, int min, int max) {
        return new SliderWidget()
                .value(new IntSyncValue(getter, setter).allowC2S())
                .bounds(min, max)
                .stopper(1)
                .stopperTexture(null)
                .background(GTGuiTextures.FLUID_SLOT)
                .size(CONTROL_WIDTH, ROW_HEIGHT);
    }

    private static <T extends Enum<T> & StringRepresentable> CycleButtonWidget cycleButton(
                                                                                           Class<T> type, Supplier<T> getter,
                                                                                           Consumer<T> setter) {
        String prefix = "gtceu.radiation." + type.getSimpleName().toLowerCase(Locale.ROOT) + ".";
        CycleButtonWidget button = new CycleButtonWidget()
                .value(new EnumSyncValue<>(type, getter, setter).allowC2S())
                .stateCount(type.getEnumConstants().length)
                .size(CONTROL_WIDTH, ROW_HEIGHT);
        for (T value : type.getEnumConstants()) {
            button.stateOverlay(value, Text.lang(prefix + value.getSerializedName()));
        }
        return button;
    }

    private enum Setting {
        SIZE,
        ANGLE,
        DIRECTION
    }

    public enum Form implements StringRepresentable {

        POINT,
        SPHERE(Setting.SIZE),
        BOX(Setting.SIZE),
        LINE(Setting.SIZE, Setting.DIRECTION),
        CONE(Setting.ANGLE, Setting.DIRECTION),
        /** Two lines, an example of a compound shape. */
        CORNER(Setting.SIZE, Setting.DIRECTION);

        private static final EnumCodec<Form> CODEC = StringRepresentable.fromEnum(Form::values);

        private final Set<Setting> settings = EnumSet.noneOf(Setting.class);

        Form(Setting... settings) {
            this.settings.addAll(List.of(settings));
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum DebugView implements StringRepresentable {

        OFF,
        SHAPE,
        /** Also the radiation around the player. */
        FIELD;

        private static final EnumCodec<DebugView> CODEC = StringRepresentable.fromEnum(DebugView::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
