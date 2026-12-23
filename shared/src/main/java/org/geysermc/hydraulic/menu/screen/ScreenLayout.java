package org.geysermc.hydraulic.menu.screen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.geysermc.hydraulic.menu.MenuLayout;
import org.geysermc.hydraulic.menu.MenuLayout.SlotInfo;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Where a Java screen has its slots.
 *
 * @param menu the name of the menu's class
 * @param slots the menu's own slots, in reading order
 * @param inventory the first slot of the player's main inventory, if the menu shows it
 * @param hotbar the first slot of the player's hotbar, if the menu shows it
 */
public record ScreenLayout(@NotNull String menu, @NotNull List<Position> slots, @NotNull Optional<Position> inventory, @NotNull Optional<Position> hotbar) {
    private static final int FIRST_INVENTORY_SLOT = 9;

    public static final Codec<ScreenLayout> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("menu").forGetter(ScreenLayout::menu),
            Position.CODEC.listOf().fieldOf("slots").forGetter(ScreenLayout::slots),
            Position.CODEC.optionalFieldOf("inventory").forGetter(ScreenLayout::inventory),
            Position.CODEC.optionalFieldOf("hotbar").forGetter(ScreenLayout::hotbar)
    ).apply(instance, ScreenLayout::new));

    /**
     * A position on the Java screen, in pixels.
     */
    public record Position(int x, int y) {
        public static final Codec<Position> CODEC = Codec.INT.listOf().comapFlatMap(
                numbers -> numbers.size() == 2
                        ? DataResult.success(new Position(numbers.getFirst(), numbers.getLast()))
                        : DataResult.error(() -> "Not a position: " + numbers),
                position -> List.of(position.x(), position.y())
        );

        /**
         * Gets where a slot is.
         *
         * @param slot the slot
         * @return its position
         */
        @NotNull
        public static Position of(@NotNull SlotInfo slot) {
            return new Position(slot.x(), slot.y());
        }
    }

    /**
     * Creates the layout of a menu.
     *
     * @param menu the menu
     * @return the layout
     */
    @NotNull
    public static ScreenLayout of(@NotNull AbstractContainerMenu menu) {
        return of(menu.getClass().getName(), MenuLayout.slots(menu));
    }

    /**
     * Creates the layout from the slots of a menu.
     *
     * @param menu the name of the menu's class
     * @param slots the slots
     * @return the layout
     */
    @NotNull
    public static ScreenLayout of(@NotNull String menu, @NotNull List<SlotInfo> slots) {
        return new ScreenLayout(
                menu,
                slots.stream()
                        .filter(slot -> !slot.isInventory())
                        .map(Position::of)
                        .distinct()
                        .sorted(Comparator.comparingInt(Position::y).thenComparingInt(Position::x))
                        .toList(),
                inventorySlot(slots, FIRST_INVENTORY_SLOT),
                inventorySlot(slots, 0)
        );
    }

    @NotNull
    private static Optional<Position> inventorySlot(@NotNull List<SlotInfo> slots, int inventorySlot) {
        return slots.stream().filter(slot -> slot.inventorySlot() == inventorySlot).findFirst().map(Position::of);
    }
}
