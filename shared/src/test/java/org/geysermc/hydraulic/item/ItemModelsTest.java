package org.geysermc.hydraulic.item;

import com.google.gson.JsonPrimitive;
import net.kyori.adventure.key.Key;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import team.unnamed.creative.item.ItemModel;
import team.unnamed.creative.item.RangeDispatchItemModel;
import team.unnamed.creative.item.SelectItemModel;
import team.unnamed.creative.item.property.ItemBooleanProperty;
import team.unnamed.creative.item.property.ItemNumericProperty;
import team.unnamed.creative.item.property.ItemStringProperty;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ItemModelsTest {
    private static final ItemModel A = ItemModel.reference(Key.key("test:a"));
    private static final ItemModel B = ItemModel.reference(Key.key("test:b"));

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void compositesShowEveryModel() {
        assertEquals(List.of("test:a", "test:b"), resolve(ItemModel.composite(List.of(A, B))));
    }

    @Test
    void itemsAreNotBeingUsed() {
        assertEquals(List.of("test:b"), resolve(ItemModel.conditional(ItemBooleanProperty.usingItem(), A, B)));
    }

    @Test
    void componentConditionsUseTheDefaultComponents() {
        ItemModel model = ItemModel.conditional(ItemBooleanProperty.hasComponent("minecraft:unbreakable", false), A, B);
        assertEquals(List.of("test:b"), resolve(model));
        assertEquals(List.of("test:a"), resolve(model, DataComponentMap.builder().set(DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE).build()));
    }

    @Test
    void selectUsesTheInventory() {
        SelectItemModel.Case inInventory = SelectItemModel.Case._case(A, List.of(new JsonPrimitive("ground"), new JsonPrimitive("gui")));
        assertEquals(List.of("test:a"), resolve(ItemModel.select().property(ItemStringProperty.displayContext()).addCase(inInventory).fallback(B).build()));
        assertEquals(List.of("test:b"), resolve(ItemModel.select().property(ItemStringProperty.trimMaterial()).addCase(inInventory).fallback(B).build()));
    }

    @Test
    void rangeDispatchStartsAtZero() {
        ItemModel full = ItemModel.rangeDispatch(ItemNumericProperty.damage(), 1, List.of(entry(0, A), entry(0.5f, B)), null);
        assertEquals(List.of("test:a"), resolve(full));

        ItemModel aboveZero = ItemModel.rangeDispatch(ItemNumericProperty.damage(), 1, List.of(entry(0.5f, B)), A);
        assertEquals(List.of("test:a"), resolve(aboveZero));
    }

    private static RangeDispatchItemModel.Entry entry(float threshold, ItemModel model) {
        return RangeDispatchItemModel.Entry.entry(threshold, model);
    }

    private static List<String> resolve(ItemModel model) {
        return resolve(model, DataComponentMap.EMPTY);
    }

    private static List<String> resolve(ItemModel model, DataComponentMap components) {
        return ItemModels.resolve(model, components).map(reference -> reference.model().asString()).toList();
    }
}
