package org.geysermc.hydraulic.compat;

import com.google.auto.service.AutoService;
import net.kyori.adventure.key.Key;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.geysermc.hydraulic.pack.AssetGenerator;
import org.geysermc.hydraulic.pack.ModAssets;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.jetbrains.annotations.NotNull;
import team.unnamed.creative.ResourcePack;
import team.unnamed.creative.blockstate.BlockState;
import team.unnamed.creative.blockstate.Condition;
import team.unnamed.creative.blockstate.MultiVariant;
import team.unnamed.creative.blockstate.Selector;
import team.unnamed.creative.blockstate.Variant;
import team.unnamed.creative.item.Item;
import team.unnamed.creative.item.ItemModel;
import team.unnamed.creative.item.tint.TintSource;
import team.unnamed.creative.model.Model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Puts the backpacks of Sophisticated Backpacks together, which the mod does while drawing them.
 * They always have the default colors, as dyed ones only have theirs in the block entity.
 */
@AutoService(AssetGenerator.class)
public final class SophisticatedBackpacks implements AssetGenerator {
    private static final String MOD = "sophisticatedbackpacks";
    private static final String BACKPACK = "backpack";

    private static final List<Part> PARTS = List.of(
            new Part("base", Condition.NONE, true),
            new Part("straps", Condition.NONE, true),
            new Part("left_pouch", Condition.match("left_tank", "false"), true),
            new Part("left_tank", Condition.match("left_tank", "true"), false),
            new Part("right_pouch", Condition.match("right_tank", "false"), true),
            new Part("right_tank", Condition.match("right_tank", "true"), false),
            new Part("front_pouch", Condition.match("battery", "false"), true),
            new Part("battery", Condition.match("battery", "true"), false),
            new Part("sleeping_bag", Condition.match("sleeping_bag", "true"), false)
    );

    private static final Map<String, Integer> FACINGS = Map.of("north", 0, "east", 90, "south", 180, "west", 270);

    // The main color, the accent color and the one of the sleeping bag
    private static final List<TintSource> TINTS = List.of(TintSource.constant(0xCC613A), TintSource.constant(0x622E1A), TintSource.constant(0x6F8598));

    @Override
    public void generate(@NotNull ModInfo mod, @NotNull ModAssets assets, @NotNull ResourcePack pack) {
        if (!mod.id().equals(MOD)) {
            return;
        }

        for (Identifier block : BuiltInRegistries.BLOCK.keySet()) {
            if (block.getNamespace().equals(MOD) && block.getPath().endsWith(BACKPACK)) {
                generate(block.getPath(), assets, pack);
            }
        }
    }

    static void generate(String name, ModAssets assets, ResourcePack pack) {
        Model original = assets.model(Key.key(MOD, "block/" + name));
        Model base = assets.model(Key.key(MOD, "block/" + BACKPACK));
        if (original == null || base == null) {
            return;
        }

        List<Selector> selectors = new ArrayList<>();
        List<ItemModel> itemModels = new ArrayList<>();
        for (Part part : PARTS) {
            Key key = Key.key(MOD, "block/" + name + "/" + part.name());
            pack.model(Model.model()
                    .key(key)
                    .parent(Key.key(MOD, "block/" + BACKPACK + "_" + part.name()))
                    .textures(original.textures())
                    .display(base.display())
                    .build());

            FACINGS.forEach((facing, rotation) -> {
                Condition condition = Condition.match("facing", facing);
                selectors.add(Selector.of(
                        part.condition() == Condition.NONE ? condition : Condition.and(condition, part.condition()),
                        MultiVariant.of(Variant.builder().model(key).y(rotation).build())
                ));
            });
            if (part.inInventory()) {
                itemModels.add(ItemModel.reference(key, TINTS));
            }
        }

        Key key = Key.key(MOD, name);
        pack.blockState(BlockState.of(key, Map.of(), selectors));
        pack.item(Item.item(key, ItemModel.composite(itemModels)));
    }

    /**
     * A part of a backpack.
     *
     * @param name what the model of the part ends with
     * @param condition when the part is there
     * @param inInventory whether the item has it too
     */
    private record Part(String name, Condition condition, boolean inInventory) {
    }
}
