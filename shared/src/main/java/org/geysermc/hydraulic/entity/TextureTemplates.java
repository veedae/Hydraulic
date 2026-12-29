package org.geysermc.hydraulic.entity;

import net.minecraft.resources.Identifier;
import org.geysermc.conduit.Value;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BinaryOperator;
import java.util.regex.Pattern;

/**
 * Finds the textures a texture location built at runtime can resolve to, such as
 * {@code "textures/entity/moobloom/moobloom_" + variant + ".png"}, by matching it against the
 * textures mods ship.
 */
final class TextureTemplates {
    private static final String ENTITY_TEXTURES = "textures/entity/";
    private static final String UNKNOWN = "[^/]*";
    private static final Pattern SPECIAL = Pattern.compile("[^a-zA-Z0-9_/:-]");
    private static final int LIMIT = 64;
    private static final String WITH_PATH = "withPath";
    private static final String GET_PATH = "getPath";
    private static final Set<String> FACTORIES = Set.of("fromNamespaceAndPath", "tryBuild", "<init>");
    private static final Set<String> PARSERS = Set.of("parse", "tryParse", "withDefaultNamespace");

    /**
     * Lists the textures a texture location can resolve to.
     *
     * @param texture the texture location, as summarized
     * @param textures the textures to match against, as {@code namespace:path}
     * @return every matching texture, as {@code namespace:path}, sorted
     */
    @NotNull
    static List<String> expand(@NotNull Value texture, @NotNull Collection<String> textures) {
        List<Pattern> patterns = new ArrayList<>();
        for (String template : identifiers(texture)) {
            patterns.add(Pattern.compile(template));
        }

        if (patterns.isEmpty()) {
            return List.of();
        }

        Set<String> found = new TreeSet<>();
        for (String candidate : textures) {
            for (Pattern pattern : patterns) {
                if (pattern.matcher(candidate).matches()) {
                    found.add(candidate);
                }
            }
        }

        return List.copyOf(found);
    }

    /**
     * Checks whether every texture a texture location can resolve to is known, rather than only some of them.
     *
     * @param texture the texture location, as summarized
     * @return whether they all are
     */
    static boolean coversAll(@NotNull Value texture) {
        return switch (texture) {
            case Value.Conditional(Value _, Value then, Value otherwise) -> coversAll(then) && coversAll(otherwise);
            case Value.Multiple(List<Value> values) -> values.stream().allMatch(TextureTemplates::coversAll);
            case Value.Literal _ -> true;
            default -> !identifiers(texture).isEmpty();
        };
    }

    /**
     * Lists the textures an entity is likely drawn with, going by their names, for when its renderer doesn't tell.
     *
     * @param entity the entity type
     * @param textures the textures to pick from, as {@code namespace:path}
     * @return the textures in the entity folder of its mod that mention every word in its name, best match first
     */
    @NotNull
    static List<String> named(@NotNull Identifier entity, @NotNull Collection<String> textures) {
        String folder = entity.getNamespace() + ":" + ENTITY_TEXTURES;
        List<String> words = List.of(entity.getPath().split("[/_]"));
        return textures.stream()
                .filter(texture -> texture.startsWith(folder) && words.stream().allMatch(texture.substring(folder.length())::contains))
                .sorted(Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder()))
                .toList();
    }

    @NotNull
    private static List<String> identifiers(@NotNull Value value) {
        return switch (value) {
            case Value.Conditional(Value _, Value then, Value otherwise) -> identifiers(List.of(then, otherwise));
            case Value.Multiple(List<Value> values) -> identifiers(values);
            case Value.StaticCall(String _, String name, List<Value> args) -> identifier(name, args);
            case Value.Constructed(String _, List<Value> args) -> identifier("<init>", args);
            case Value.InstanceCall(String _, String name, Value receiver, List<Value> args) when name.equals(WITH_PATH) ->
                    combine(identifiers(receiver), strings(args.getFirst()), (identifier, path) -> namespace(identifier) + ":" + path);
            // Such as looking up a variant in a map
            case Value.InstanceCall(String _, String _, Value receiver, List<Value> args) -> union(identifiers(receiver), identifiers(args));
            case Value.InstanceField(Value receiver, String _, String _) -> identifiers(receiver);
            default -> List.of();
        };
    }

    @NotNull
    private static List<String> identifiers(@NotNull List<Value> values) {
        return values.stream().flatMap(each -> identifiers(each).stream()).distinct().toList();
    }

    @NotNull
    private static List<String> identifier(@NotNull String factory, @NotNull List<Value> args) {
        if (FACTORIES.contains(factory) && args.size() == 2) {
            return combine(strings(args.get(0)), strings(args.get(1)), (namespace, path) -> namespace + ":" + path);
        }

        if (PARSERS.contains(factory) && args.size() == 1) {
            return strings(args.getFirst()).stream()
                .map(template -> template.contains(":") ? template : "minecraft:" + template)
                .toList();
        }

        return identifiers(args);
    }

    @NotNull
    private static String namespace(@NotNull String identifier) {
        return identifier.substring(0, identifier.indexOf(':'));
    }

    @NotNull
    private static String path(@NotNull String identifier) {
        return identifier.substring(identifier.indexOf(':') + 1);
    }

    // Templates are regular expressions: literal text escaped, anything unknown a single path segment.
    @NotNull
    private static List<String> strings(@NotNull Value value) {
        return switch (value) {
            case Value.Literal(String text) -> List.of(SPECIAL.matcher(text).replaceAll("\\\\$0"));
            case Value.Conditional(Value _, Value then, Value otherwise) -> union(strings(then), strings(otherwise));
            case Value.Operation(Value.Operator operator, List<Value> parts) when operator == Value.Operator.CONCAT -> {
                List<String> joined = List.of("");
                for (Value part : parts) {
                    joined = combine(joined, strings(part), String::concat);
                }

                yield joined;
            }

            case Value.InstanceCall(String _, String name, Value receiver, List<Value> _) when name.equals(GET_PATH) && !identifiers(receiver).isEmpty() ->
                    identifiers(receiver).stream().map(TextureTemplates::path).toList();
            default -> List.of(UNKNOWN);
        };
    }

    @NotNull
    private static List<String> combine(@NotNull List<String> first, @NotNull List<String> second, @NotNull BinaryOperator<String> combiner) {
        return first.stream().flatMap(a -> second.stream().map(b -> combiner.apply(a, b))).limit(LIMIT).toList();
    }

    @NotNull
    private static List<String> union(@NotNull List<String> a, @NotNull List<String> b) {
        List<String> out = new ArrayList<>(a);
        b.stream().filter(each -> !out.contains(each)).forEach(out::add);
        return out;
    }
}
