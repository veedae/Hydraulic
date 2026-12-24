package org.geysermc.hydraulic.compat;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.commands.arguments.NbtPathArgument.NbtPath;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

/**
 * What a {@code compat.json} says about a mod.
 *
 * @param menus the fixes for the mod's menus, by menu type
 * @param actions what the mod's keys do, instead of the actions Hydraulic finds
 * @param parts what the mod's code draws on top of its blocks, instead of the parts Hydraulic finds
 * @param items where blocks show the items they hold, by the block entity and the path to them in its data, instead of the
 *     items Hydraulic finds. Only these blocks of the mod show items then
 * @param models how to write the mod's own model formats in vanilla's, see {@link ModelFormats}
 */
public record CompatDefinition(@NotNull Map<Identifier, MenuCompat> menus, @NotNull List<ActionCompat> actions,
                               @NotNull Map<Identifier, List<PartCompat>> parts, @NotNull Map<Identifier, Map<NbtPath, Vec3>> items,
                               @NotNull Map<Identifier, JsonElement> models) {
    public static final CompatDefinition EMPTY = new CompatDefinition(Map.of(), List.of(), Map.of(), Map.of(), Map.of());

    public static final Codec<CompatDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Identifier.CODEC, MenuCompat.CODEC).optionalFieldOf("menus", Map.of()).forGetter(CompatDefinition::menus),
            ActionCompat.CODEC.listOf().optionalFieldOf("actions", List.of()).forGetter(CompatDefinition::actions),
            Codec.unboundedMap(Identifier.CODEC, PartCompat.CODEC.listOf()).optionalFieldOf("parts", Map.of()).forGetter(CompatDefinition::parts),
            Codec.unboundedMap(Identifier.CODEC, Codec.unboundedMap(NbtPath.CODEC, Vec3.CODEC)).optionalFieldOf("items", Map.of()).forGetter(CompatDefinition::items),
            Codec.unboundedMap(Identifier.CODEC, ExtraCodecs.JSON).optionalFieldOf("models", Map.of()).forGetter(CompatDefinition::models)
    ).apply(instance, CompatDefinition::new));
}
