package org.geysermc.hydraulic.compat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Describes the parts of a menu that only its Java screen knows about.
 *
 * @param buttons the buttons to show, instead of the ones Hydraulic finds
 * @param info lines about the menu's values, where {@code {0}} is replaced with the first value
 */
public record MenuCompat(@NotNull List<Button> buttons, @NotNull List<String> info) {
    public static final MenuCompat EMPTY = new MenuCompat(List.of(), List.of());

    public static final Codec<MenuCompat> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Button.CODEC.listOf().optionalFieldOf("buttons", List.of()).forGetter(MenuCompat::buttons),
            Codec.STRING.listOf().optionalFieldOf("info", List.of()).forGetter(MenuCompat::info)
    ).apply(instance, MenuCompat::new));

    /**
     * A button of a menu.
     *
     * @param id the ID the menu knows the button by
     * @param name the name to show
     * @param icon the item to show the button as
     */
    public record Button(int id, @NotNull String name, @NotNull Item icon) {
        public static final Codec<Button> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("id").forGetter(Button::id),
                Codec.STRING.fieldOf("name").forGetter(Button::name),
                BuiltInRegistries.ITEM.byNameCodec().optionalFieldOf("icon", Items.STONE_BUTTON).forGetter(Button::icon)
        ).apply(instance, Button::new));
    }
}
