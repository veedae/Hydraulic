package org.geysermc.hydraulic.compat;

import com.google.auto.service.AutoService;
import com.mojang.logging.LogUtils;
import net.kyori.adventure.key.Key;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.geysermc.hydraulic.block.BlockModel;
import org.geysermc.hydraulic.block.ElementBaker;
import org.geysermc.hydraulic.block.ModelRotation;
import org.geysermc.hydraulic.pack.AssetGenerator;
import org.geysermc.hydraulic.pack.ModAssets;
import org.geysermc.hydraulic.pack.PackLogListener;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import team.unnamed.creative.ResourcePack;
import team.unnamed.creative.base.Axis3D;
import team.unnamed.creative.blockstate.BlockState;
import team.unnamed.creative.blockstate.Condition;
import team.unnamed.creative.blockstate.MultiVariant;
import team.unnamed.creative.blockstate.Selector;
import team.unnamed.creative.blockstate.Variant;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.Model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Generates the models for Diagonal Fences, Diagonal Walls and Diagonal Windows.
 * <p>
 * These replace every fence, wall and pane with a copy that can also connect diagonally, e.g. {@code minecraft:oak_fence}
 * with {@code diagonalfences:minecraft/oak_fence}. The copy uses the models of the original for the normal sides, and the
 * same ones turned by 45 degrees for the diagonal sides.
 */
@AutoService(AssetGenerator.class)
public final class DiagonalBlocks implements AssetGenerator {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final String WALLS = "diagonalwalls";
    private static final String WINDOWS = "diagonalwindows";
    private static final Set<String> MODS = Set.of("diagonalfences", WALLS, WINDOWS);

    // The properties for each side clockwise, so every second one is diagonal
    private static final List<String> SIDES = List.of("north", "north_east", "east", "south_east", "south", "south_west", "west", "north_west");

    @Override
    public void generate(@NotNull ModInfo mod, @NotNull ModAssets assets, @NotNull ResourcePack pack) {
        if (!MODS.contains(mod.id())) {
            return;
        }

        for (Identifier block : BuiltInRegistries.BLOCK.keySet()) {
            int namespaceEnd = block.getPath().indexOf('/');
            if (!block.getNamespace().equals(mod.id()) || namespaceEnd == -1) {
                continue;
            }

            BlockState original = assets.blockState(Key.key(block.getPath().substring(0, namespaceEnd), block.getPath().substring(namespaceEnd + 1)));
            Key key = Key.key(block.getNamespace(), block.getPath());
            if (original != null && assets.blockState(key) == null) {
                pack.blockState(blockState(mod.id(), key, original, assets, pack));
            }
        }
    }

    static BlockState blockState(String mod, Key key, BlockState original, ModAssets assets, ResourcePack pack) {
        List<Selector> sides = original.multipart();
        if (mod.equals(WALLS)) {
            sides = sides.stream().flatMap(DiagonalBlocks::withoutHeight).toList();
        }

        Condition straight = Condition.and(notOnlyConnected("south_east"), notOnlyConnected("south_west"));

        List<Selector> selectors = new ArrayList<>();
        List<Selector> diagonal = new ArrayList<>();
        for (Selector selector : sides) {
            Condition condition = selector.condition();
            String side = matches(condition).map(Condition.Match::key).filter(SIDES::contains).findFirst().orElse(null);
            if (side == null && (condition != Condition.NONE || !mod.equals(WINDOWS))) {
                selectors.add(selector);
            } else if (side == null) {
                // The center of windows turns along if it only connects to two opposite diagonal sides
                selectors.add(Selector.of(straight, selector.variant()));
                diagonal.add(Selector.of(onlyConnected("south_east"), diagonal(selector.variant(), Axis3D.X, assets, pack)));
                diagonal.add(Selector.of(onlyConnected("south_west"), diagonal(selector.variant(), Axis3D.Z, assets, pack)));
            } else if (matches(condition).anyMatch(match -> SIDES.contains(match.key()) && match.value().equals("true"))) {
                selectors.add(selector);
                Condition turned = map(condition, match -> SIDES.contains(match.key()) ? Condition.match(turn(match.key(), 1), match.value()) : match);
                diagonal.add(Selector.of(turned, diagonal(selector.variant(), axis(side), assets, pack)));
            } else {
                // Covers the center on a side without a connection
                selectors.add(Selector.of(Condition.and(condition, straight), selector.variant()));
                diagonal.add(Selector.of(onlyConnected(turn(side, -1)), diagonal(selector.variant(), axis(turn(side, 2)), assets, pack)));
            }
        }

        selectors.addAll(diagonal);
        return BlockState.of(key, original.variants(), selectors);
    }

    /**
     * Turns what is drawn by 45 degrees, by adding models with turned elements to the pack.
     *
     * @param stretched the axis to stretch the models on, as diagonal sides are longer
     */
    private static MultiVariant diagonal(MultiVariant variants, Axis3D stretched, ModAssets assets, ResourcePack pack) {
        return MultiVariant.of(variants.variants().stream().map(variant -> diagonal(variant, stretched, assets, pack)).toList());
    }

    private static Variant diagonal(Variant variant, Axis3D stretched, ModAssets assets, ResourcePack pack) {
        Model model = assets.model(variant.model());
        if (model == null) {
            return variant;
        }

        ModelRotation rotation = ModelRotation.of(variant);
        Key rotated = rotation.appendTo(model.key());
        Key key = Key.key(rotated.namespace(), rotated.value() + "_diagonal_" + stretched.name().toLowerCase(Locale.ROOT));
        if (pack.model(key) == null) {
            List<Element> elements = BlockModel.of(assets, model, new PackLogListener(LOGGER)).elements();
            pack.model(Model.model()
                    .key(key)
                    .parent(model.key())
                    .elements(ElementBaker.rotate(elements, rotation).stream()
                            .map(element -> ElementBaker.turnDiagonally(element, stretched))
                            .toList())
                    .build());
        }

        return Variant.builder().model(key).weight(variant.weight()).build();
    }

    /**
     * The diagonal walls only have low sides, which are {@code true} or {@code false} like for other blocks.
     *
     * @return the selector, or nothing if it's only for tall sides
     */
    private static Stream<Selector> withoutHeight(Selector selector) {
        if (selector.condition() == Condition.NONE) {
            return Stream.of(selector);
        }

        Condition condition = map(selector.condition(), match -> {
            String values = Arrays.stream(match.value().toString().split("\\|"))
                    .filter(value -> !value.endsWith("tall"))
                    .map(value -> value.replace("low", "true").replace("none", "false"))
                    .collect(Collectors.joining("|"));
            return values.isEmpty() ? null : Condition.match(match.key(), values);
        });
        return condition == null ? Stream.empty() : Stream.of(Selector.of(condition, selector.variant()));
    }

    private static Condition onlyConnected(String side) {
        return Condition.and(SIDES.stream().map(other -> Condition.match(other, String.valueOf(isSameLine(side, other)))).toList());
    }

    private static Condition notOnlyConnected(String side) {
        return Condition.or(SIDES.stream().map(other -> Condition.match(other, String.valueOf(!isSameLine(side, other)))).toList());
    }

    private static boolean isSameLine(String side, String other) {
        return side.equals(other) || turn(side, 4).equals(other);
    }

    private static String turn(String side, int turns) {
        return SIDES.get(Math.floorMod(SIDES.indexOf(side) + turns, SIDES.size()));
    }

    private static Axis3D axis(String side) {
        return side.equals("north") || side.equals("south") ? Axis3D.Z : Axis3D.X;
    }

    private static Stream<Condition.Match> matches(Condition condition) {
        return switch (condition) {
            case Condition.And and -> and.conditions().stream().flatMap(DiagonalBlocks::matches);
            case Condition.Or or -> or.conditions().stream().flatMap(DiagonalBlocks::matches);
            case Condition.Match match -> Stream.of(match);
            default -> Stream.empty();
        };
    }

    /**
     * Changes the properties in a condition.
     *
     * @param mapper changes a property, or removes it by returning null
     * @return the condition, or null if nothing is left of it
     */
    @Nullable
    private static Condition map(Condition condition, Function<Condition.Match, Condition> mapper) {
        return switch (condition) {
            case Condition.And and -> {
                List<Condition> conditions = map(and.conditions(), mapper);
                yield conditions.isEmpty() ? null : Condition.and(conditions);
            }
            case Condition.Or or -> {
                List<Condition> conditions = map(or.conditions(), mapper);
                yield conditions.isEmpty() ? null : Condition.or(conditions);
            }
            case Condition.Match match -> mapper.apply(match);
            default -> condition;
        };
    }

    private static List<Condition> map(List<Condition> conditions, Function<Condition.Match, Condition> mapper) {
        return conditions.stream().map(child -> map(child, mapper)).filter(Objects::nonNull).toList();
    }
}
