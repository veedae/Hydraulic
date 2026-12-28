package org.geysermc.hydraulic.item;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import org.geysermc.hydraulic.pack.ModAssets;
import org.geysermc.hydraulic.util.HydraulicKey;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.item.CompositeItemModel;
import team.unnamed.creative.item.ConditionItemModel;
import team.unnamed.creative.item.ItemModel;
import team.unnamed.creative.item.RangeDispatchItemModel;
import team.unnamed.creative.item.ReferenceItemModel;
import team.unnamed.creative.item.SelectItemModel;
import team.unnamed.creative.item.property.CountItemNumericProperty;
import team.unnamed.creative.item.property.HasComponentItemBooleanProperty;
import team.unnamed.creative.item.property.ItemBooleanProperty;
import team.unnamed.creative.item.property.ItemStringProperty;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Works out which models Java shows for an item in the inventory.
 * <p>
 * Java can pick models based on things like how much an item is damaged or if it's being used, but
 * Bedrock items always look the same. So this picks what's shown for an item nothing has happened to yet.
 */
public final class ItemModels {
    // What the properties that aren't about the item itself are in the inventory. Anything else uses the fallback.
    private static final Map<ItemStringProperty, JsonElement> INVENTORY_VALUES = Map.of(
            ItemStringProperty.displayContext(), new JsonPrimitive("gui"),
            ItemStringProperty.mainHand(), new JsonPrimitive("right"),
            ItemStringProperty.chargeType(), new JsonPrimitive("none"),
            ItemStringProperty.contextDimension(), new JsonPrimitive("minecraft:overworld"),
            ItemStringProperty.contextEntityType(), new JsonPrimitive("minecraft:player")
    );

    private ItemModels() {
    }

    /**
     * Gets the models that are shown for an item in the inventory.
     *
     * @param assets the assets of every mod
     * @param item the item
     * @return the models, which are all shown at once. Empty if there are none, e.g. as the item is drawn by code.
     */
    @NotNull
    public static List<ReferenceItemModel> inInventory(@NotNull ModAssets assets, @NotNull Item item) {
        Identifier location = item.components().get(DataComponents.ITEM_MODEL);
        team.unnamed.creative.item.Item definition = location == null ? null : assets.item(HydraulicKey.of(location));
        return definition == null ? List.of() : resolve(definition.model(), item.components()).toList();
    }

    static Stream<ReferenceItemModel> resolve(@Nullable ItemModel model, @NotNull DataComponentMap components) {
        return switch (model) {
            case ReferenceItemModel reference -> Stream.of(reference);
            case CompositeItemModel composite -> composite.models().stream().flatMap(child -> resolve(child, components));
            case ConditionItemModel condition -> resolve(isMet(condition.condition(), components) ? condition.onTrue() : condition.onFalse(), components);
            case SelectItemModel select -> resolve(select(select), components);
            case RangeDispatchItemModel rangeDispatch -> resolve(dispatch(rangeDispatch), components);
            case null, default -> Stream.empty();
        };
    }

    private static boolean isMet(ItemBooleanProperty condition, DataComponentMap components) {
        if (condition instanceof HasComponentItemBooleanProperty hasComponent) {
            DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.getValue(Identifier.parse(hasComponent.component()));
            return !hasComponent.ignoreDefault() && type != null && components.has(type);
        }

        return false; // Everything else needs the item to be used or changed first
    }

    @Nullable
    private static ItemModel select(SelectItemModel model) {
        JsonElement value = INVENTORY_VALUES.get(model.property());
        for (SelectItemModel.Case selectCase : model.cases()) {
            if (value != null && selectCase.when().contains(value)) {
                return selectCase.model();
            }
        }

        // Without a fallback Java shows the missing model, which is never what the item should look like
        return model.fallback() != null || model.cases().isEmpty() ? model.fallback() : model.cases().getFirst().model();
    }

    @Nullable
    private static ItemModel dispatch(RangeDispatchItemModel model) {
        float value = model.property() instanceof CountItemNumericProperty count && !count.normalize() ? model.scale() : 0;
        return model.entries().stream()
                .filter(entry -> entry.threshold() <= value)
                .max(Comparator.comparingDouble(RangeDispatchItemModel.Entry::threshold))
                .map(RangeDispatchItemModel.Entry::model)
                .orElse(model.fallback());
    }
}
