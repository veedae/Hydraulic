package org.geysermc.hydraulic.mixin.create;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import org.geysermc.hydraulic.api.BlockSetting;
import org.geysermc.hydraulic.api.BlockSettings;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Vector;

/**
 * The steps that a sequenced gearshift goes through.
 */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.kinetics.transmission.sequencer.SequencedGearshiftBlockEntity",
        "com.zurrtum.create.content.kinetics.transmission.sequencer.SequencedGearshiftBlockEntity"
}, remap = false)
public abstract class SequencedGearshiftBlockEntityMixin implements BlockSettings {
    @Unique
    private static final int MAX_STEPS = 5;
    @Unique
    private static final int MAX_AMOUNT = 600;
    @Unique
    private static final List<String> TYPES = List.of("TURN_ANGLE", "TURN_DISTANCE", "DELAY", "AWAIT", "END");
    @Unique
    private static final List<String> SPEEDS = List.of("FORWARD", "FORWARD_FAST", "BACK", "BACK_FAST");

    @Shadow
    Vector<?> instructions;

    @Shadow
    public abstract void run(int instructionIndex);

    @Override
    @NotNull
    public List<BlockSetting> blockSettings(@NotNull ServerPlayer player, @NotNull BlockHitResult hit) {
        List<CompoundTag> steps = new ArrayList<>();
        this.instructions.forEach(instruction -> steps.add(((InstructionInvoker) instruction).hydraulic$serialize()));
        while (steps.size() < MAX_STEPS) {
            CompoundTag end = new CompoundTag();
            end.putString("Type", "END");
            end.putString("Modifier", "FORWARD");
            end.putInt("Value", 1);
            steps.add(end);
        }

        List<BlockSetting> settings = new ArrayList<>();
        for (int i = 0; i < MAX_STEPS; i++) {
            CompoundTag step = steps.get(i);
            Component name = Component.translatable("create.gui.sequenced_gearshift.instruction").append(" " + (i + 1));
            settings.add(this.hydraulic$choice(name, "instruction.%s.descriptive", steps, step, "Type", TYPES));
            settings.add(this.hydraulic$choice(Component.translatable("create.gui.sequenced_gearshift.speed"), "speed.%s", steps, step, "Modifier", SPEEDS));
            settings.add(BlockSetting.number(Component.literal("Angle, distance or duration"), 1, MAX_AMOUNT, step.getIntOr("Value", 0), value -> {
                step.putInt("Value", value);
                this.hydraulic$setSteps(steps);
            }));
        }
        return settings;
    }

    @Unique
    private BlockSetting hydraulic$choice(Component name, String translation, List<CompoundTag> steps, CompoundTag step, String key, List<String> values) {
        List<Component> options = values.stream()
                .<Component>map(value -> Component.translatable("create.gui.sequenced_gearshift." + translation.formatted(value.toLowerCase(Locale.ROOT))))
                .toList();
        return BlockSetting.choice(name, options, Math.max(0, values.indexOf(step.getStringOr(key, ""))), option -> {
            step.putString(key, values.get(option));
            this.hydraulic$setSteps(steps);
        });
    }

    @Unique
    private void hydraulic$setSteps(List<CompoundTag> steps) {
        ListTag instructions = new ListTag();
        instructions.addAll(steps);
        this.run(-1);
        this.instructions = InstructionInvoker.hydraulic$deserializeAll(instructions);
    }
}
