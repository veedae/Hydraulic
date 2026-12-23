package org.geysermc.hydraulic.compat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

import java.util.HexFormat;

/**
 * Describes something a mod does when a key is pressed on its Java client.
 *
 * @param name the name to show
 * @param payload the ID of the payload the client sends
 * @param data the content of the payload, written as hexadecimal
 */
public record ActionCompat(@NotNull String name, @NotNull Identifier payload, byte @NotNull [] data) {
    private static final Codec<byte[]> HEX = Codec.STRING.comapFlatMap(ActionCompat::parseHex, HexFormat.of()::formatHex);

    public static final Codec<ActionCompat> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("name").forGetter(ActionCompat::name),
            Identifier.CODEC.fieldOf("payload").forGetter(ActionCompat::payload),
            HEX.optionalFieldOf("data", new byte[0]).forGetter(ActionCompat::data)
    ).apply(instance, ActionCompat::new));

    @NotNull
    private static DataResult<byte[]> parseHex(@NotNull String hex) {
        try {
            return DataResult.success(HexFormat.of().parseHex(hex));
        } catch (IllegalArgumentException e) {
            return DataResult.error(() -> "Not hexadecimal: " + hex);
        }
    }
}
