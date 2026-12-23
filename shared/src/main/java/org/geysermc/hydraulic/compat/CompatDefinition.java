package org.geysermc.hydraulic.compat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

/**
 * What a {@code compat.json} says about a mod.
 *
 * @param menus the fixes for the mod's menus, by menu type
 * @param actions what the mod's keys do, instead of the actions Hydraulic finds
 */
public record CompatDefinition(@NotNull Map<Identifier, MenuCompat> menus, @NotNull List<ActionCompat> actions) {
    public static final CompatDefinition EMPTY = new CompatDefinition(Map.of(), List.of());

    public static final Codec<CompatDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Identifier.CODEC, MenuCompat.CODEC).optionalFieldOf("menus", Map.of()).forGetter(CompatDefinition::menus),
            ActionCompat.CODEC.listOf().optionalFieldOf("actions", List.of()).forGetter(CompatDefinition::actions)
    ).apply(instance, CompatDefinition::new));
}
