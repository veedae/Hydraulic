package org.geysermc.hydraulic.compat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * A part of a block that the mod's client code draws on top of the block's model.
 *
 * @param model the model of the part
 * @param x how far the part is turned on X, as in a block state
 * @param y how far the part is turned on Y, as in a block state
 * @param z how far the part is turned on Z, as in a block state
 * @param when the states that have the part, as in a multipart block state
 */
public record PartCompat(@NotNull Identifier model, int x, int y, int z, @NotNull Map<String, String> when) {
    public static final Codec<PartCompat> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("model").forGetter(PartCompat::model),
            Codec.INT.optionalFieldOf("x", 0).forGetter(PartCompat::x),
            Codec.INT.optionalFieldOf("y", 0).forGetter(PartCompat::y),
            Codec.INT.optionalFieldOf("z", 0).forGetter(PartCompat::z),
            Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("when", Map.of()).forGetter(PartCompat::when)
    ).apply(instance, PartCompat::new));
}
