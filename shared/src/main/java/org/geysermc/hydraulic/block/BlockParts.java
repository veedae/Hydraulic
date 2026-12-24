package org.geysermc.hydraulic.block;

import net.kyori.adventure.key.Key;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.geysermc.hydraulic.compat.CompatManager;
import org.geysermc.hydraulic.compat.PartCompat;
import org.geysermc.hydraulic.util.HydraulicKey;
import org.geysermc.hydraulic.util.SingletonBlockGetter;
import org.geysermc.pack.converter.type.model.ModelStitcher;
import org.geysermc.pack.converter.util.LogListener;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.ResourcePack;
import team.unnamed.creative.blockstate.Condition;
import team.unnamed.creative.blockstate.MultiVariant;
import team.unnamed.creative.blockstate.Selector;
import team.unnamed.creative.blockstate.Variant;
import team.unnamed.creative.item.Item;
import team.unnamed.creative.item.ReferenceItemModel;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.Model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;

/**
 * Adds the parts of blocks that are missing from their models because the mod's client code draws them, like the moving
 * parts of a machine. The item usually shows the whole block, so the parts are taken from there unless a compat file has
 * them.
 */
public final class BlockParts {
    private final ResourcePack pack;
    private final ModelStitcher.Provider modelProvider;
    private final CompatManager compat;
    private final LogListener logListener;

    public BlockParts(@NotNull ResourcePack pack, @NotNull ModelStitcher.Provider modelProvider, @NotNull CompatManager compat, @NotNull LogListener logListener) {
        this.pack = pack;
        this.modelProvider = modelProvider;
        this.compat = compat;
        this.logListener = logListener;
    }

    /**
     * Adds the missing parts to all blocks in the pack.
     */
    public void add() {
        for (team.unnamed.creative.blockstate.BlockState blockState : List.copyOf(this.pack.blockStates())) {
            Identifier id = HydraulicKey.of(blockState.key()).identifier();
            Block block = BuiltInRegistries.BLOCK.getValue(id);
            List<PartCompat> parts = this.compat.parts(id);
            if (!parts.isEmpty()) {
                this.addParts(block, blockState, parts);
            } else if (block instanceof EntityBlock) {
                // Only blocks with a block entity can have parts that are drawn by code
                this.addItem(block, blockState);
            }
        }
    }

    private void addParts(Block block, team.unnamed.creative.blockstate.BlockState blockState, List<PartCompat> parts) {
        if (blockState.multipart().isEmpty()) {
            this.replaceVariants(blockState, (states, variant) -> this.withParts(block, states, variant, parts));
            return;
        }

        List<Selector> selectors = new ArrayList<>(blockState.multipart());
        for (PartCompat part : parts) {
            Model base = Model.model().key(Key.key(part.model().toString())).build();
            List<Condition> conditions = part.when().entrySet().stream().<Condition>map(entry -> Condition.match(entry.getKey(), entry.getValue())).toList();
            selectors.add(Selector.of(Condition.and(conditions), MultiVariant.of(Variant.builder().model(this.merge(block, base, List.of(part))).build())));
        }
        this.pack.blockState(team.unnamed.creative.blockstate.BlockState.of(blockState.key(), selectors));
    }

    private void addItem(Block block, team.unnamed.creative.blockstate.BlockState blockState) {
        Model item = this.itemModel(blockState.key());
        if (item != null && !blockState.variants().isEmpty()) {
            List<Element> known = this.elements(blockState);
            this.replaceVariants(blockState, (states, variant) -> this.withItem(block, states, variant, item, known));
        }
    }

    private void replaceVariants(team.unnamed.creative.blockstate.BlockState blockState, BiFunction<String, Variant, Map<String, Variant>> replacements) {
        Map<String, MultiVariant> variants = new LinkedHashMap<>();
        blockState.variants().forEach((states, multiVariant) -> {
            if (multiVariant.variants().size() > 1) {
                variants.put(states, multiVariant);
            } else {
                replacements.apply(states, multiVariant.variants().getFirst()).forEach((key, variant) -> variants.put(key, MultiVariant.of(variant)));
            }
        });
        this.pack.blockState(team.unnamed.creative.blockstate.BlockState.of(blockState.key(), variants));
    }

    /**
     * Adds the parts that a compat file has.
     */
    private Map<String, Variant> withParts(Block block, String states, Variant variant, List<PartCompat> parts) {
        Model model = this.stitch(variant.model());
        if (model == null) {
            return Map.of(states, variant);
        }

        Map<String, Variant> variants = new LinkedHashMap<>();
        for (BlockState state : states(block, states)) {
            List<PartCompat> shown = parts.stream().filter(part -> StateMatcher.matches(state, part.when())).toList();
            // Blocks that are only drawn by code often have the same variant for every state
            Variant.Builder turned = model.elements().isEmpty() ? ItemAligner.usualTurn(state) : variant.toBuilder();
            variants.put(StateMatcher.variant(state), turned.model(shown.isEmpty() ? model.key() : this.merge(block, model, shown)).build());
        }
        return variants;
    }

    private Key merge(Block block, Model model, List<PartCompat> parts) {
        // Many states have the same parts
        Key key = key(block, model, "parts_" + Integer.toHexString(parts.hashCode()));
        if (this.pack.model(key) != null) {
            return key;
        }

        ModelMerger merger = new ModelMerger();
        merger.add(model, DefaultUvs.fill(model).elements());
        for (PartCompat part : parts) {
            Model partModel = this.stitch(Key.key(part.model().toString()));
            if (partModel == null) {
                this.logListener.warn("Missing model " + part.model() + " for a part of " + key);
            } else {
                merger.add(partModel, RotationBaker.bake(DefaultUvs.fill(partModel), part.x(), part.y(), part.z()));
            }
        }
        this.pack.model(merger.merge(key));
        return key;
    }

    /**
     * Adds the parts that only the item has.
     */
    private Map<String, Variant> withItem(Block block, String states, Variant variant, Model item, List<Element> known) {
        Model model = this.stitch(variant.model());
        if (model == null) {
            return Map.of(states, variant);
        }
        if (model.elements().isEmpty()) {
            Map<String, Variant> variants = new LinkedHashMap<>();
            for (BlockState state : states(block, states)) {
                variants.put(StateMatcher.variant(state), ItemAligner.turn(item, state, state.getShape(new SingletonBlockGetter(state), BlockPos.ZERO)));
            }
            return variants;
        }

        // Many variants only differ in their rotation
        Key key = key(block, model, "item");
        if (this.pack.model(key) == null) {
            List<Element> missing = ItemAligner.missingElements(model, item, known);
            if (missing.isEmpty()) {
                return Map.of(states, variant);
            }

            ModelMerger merger = new ModelMerger();
            merger.add(model, DefaultUvs.fill(model).elements());
            merger.add(item, missing);
            this.pack.model(merger.merge(key));
        }
        return Map.of(states, variant.toBuilder().model(key).build());
    }

    /**
     * Gets the model of an item, if it is more than a flat texture.
     */
    @Nullable
    private Model itemModel(Key key) {
        Item item = this.pack.item(key);
        Model model = item != null && item.model() instanceof ReferenceItemModel reference ? this.stitch(reference.model()) : null;
        return model == null || model.elements().isEmpty() ? null : model;
    }

    /**
     * Gets the elements in all models of a block.
     */
    private List<Element> elements(team.unnamed.creative.blockstate.BlockState blockState) {
        return blockState.variants().values().stream()
                .flatMap(multiVariant -> multiVariant.variants().stream())
                .map(Variant::model).distinct()
                .map(this::stitch).filter(Objects::nonNull)
                .flatMap(model -> model.elements().stream())
                .toList();
    }

    @Nullable
    private Model stitch(Key key) {
        Model model = this.modelProvider.model(key);
        return model == null ? null : new ModelStitcher(this.modelProvider, model, this.logListener).stitch();
    }

    /**
     * Gets the states of a block that a variant is for.
     */
    private static List<BlockState> states(Block block, String variant) {
        return block.getStateDefinition().getPossibleStates().stream()
                .filter(state -> variant.isEmpty() || StateMatcher.matches(state, variant))
                .toList();
    }

    /**
     * Gets the key for a model with more parts, which has the block in it as blocks can share a model.
     */
    private static Key key(Block block, Model model, String parts) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(block);
        return Key.key(id.getNamespace(), model.key().value() + "_with_" + id.getPath() + "_" + parts);
    }
}
