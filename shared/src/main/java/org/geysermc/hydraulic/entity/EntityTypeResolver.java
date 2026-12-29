package org.geysermc.hydraulic.entity;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.geysermc.conduit.ConduitContext;
import org.geysermc.conduit.Conduits;
import org.geysermc.conduit.Trace;
import org.geysermc.conduit.Value;
import org.geysermc.conduit.VirtualMachine;
import org.geysermc.hydraulic.entity.animation.Values;
import org.geysermc.hydraulic.entity.conduit.ResourceKey;
import org.geysermc.hydraulic.entity.runtime.ValueEvaluator;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.constant.MethodTypeDesc;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Works out which entity type a renderer is registered for. Mods keep track of their types in many ways, such as
 * fields, suppliers or registry objects from a library, so this looks for the things those have in common.
 */
final class EntityTypeResolver {
    private static final String CONSTRUCTOR = "<init>";
    private static final String REGISTER = "register";
    private static final String DEFERRED_REGISTER = "net/neoforged/neoforge/registries/DeferredRegister";
    private static final String RESOURCE_KEY = "net/minecraft/resources/ResourceKey";
    private static final String ENTITY_TYPE = "ENTITY_TYPE";
    private static final String ENTITY_FACTORY = "Lnet/minecraft/world/entity/EntityType$EntityFactory;";
    private static final String CREATE = "create";
    private static final int MAX_SUPPLIERS = 8;

    private final VirtualMachine vm;
    private final ConduitContext context;
    // The class of the entities of every type the mod builds
    private final Map<Identifier, String> builtTypes;

    EntityTypeResolver(@NotNull VirtualMachine vm, @NotNull ConduitContext context, @NotNull Map<Identifier, String> builtTypes) {
        this.vm = vm;
        this.context = context;
        this.builtTypes = builtTypes;
    }

    /**
     * Finds an entity type.
     *
     * @param type the type, as it's given to the renderer registration
     * @return the type, or null if it can't be found
     */
    @Nullable
    Type resolve(@Nullable Value type) {
        if (type == null) {
            return null;
        }

        List<Value> values = this.withSupplied(type);
        String entityClass = values.stream().map(EntityTypeResolver::entityClass).filter(Objects::nonNull).findFirst().orElse(null);
        Identifier id = this.id(values);
        if (id == null) {
            // Types can share a class, so this is only used if there is nothing better
            id = this.builtTypes.entrySet().stream()
                    .filter(built -> built.getValue().equals(entityClass))
                    .map(Map.Entry::getKey)
                    .findFirst()
                    .orElse(null);
        }

        return id == null ? null : new Type(id, entityClass != null ? entityClass : this.builtTypes.get(id));
    }

    @Nullable
    private Identifier id(@NotNull List<Value> values) {
        for (Value value : values) {
            Identifier id = this.keyId(value);
            if (id == null) {
                id = deferredId(value);
            }
            if (id == null) {
                id = this.registeredId(value);
            }
            if (id != null) {
                return id;
            }
        }

        return values.stream().map(EntityTypeResolver::namedId).filter(Objects::nonNull).findFirst().orElse(null);
    }

    /**
     * Finds the class of the entities a type creates, from the factory it's built with.
     *
     * @param type what builds the type
     * @return the name of the class, or null if it can't be found
     */
    @Nullable
    static String entityClass(@Nullable Value type) {
        Value factory = Values.find(type, value -> value instanceof Value.Lambda lambda && lambda.descriptor().endsWith(ENTITY_FACTORY));
        String created = factory instanceof Value.Lambda lambda ? created(lambda) : null;
        if (created != null) {
            return created;
        }

        // Libraries can have a factory of their own, which is still mostly a reference to the constructor
        Value constructor = Values.find(type, value -> value instanceof Value.Lambda lambda && CONSTRUCTOR.equals(lambda.implMethod()));
        return constructor instanceof Value.Lambda lambda ? created(lambda) : null;
    }

    @Nullable
    private static String created(@NotNull Value.Lambda factory) {
        if (factory.implMethod() == null) {
            return null;
        }

        String created = factory.implMethod().equals(CONSTRUCTOR)
                ? factory.implOwner().replace('/', '.')
                : org.objectweb.asm.Type.getReturnType(factory.implDescriptor()).getClassName();
        return created.equals(Object.class.getName()) ? null : created;
    }

    /**
     * Adds what the suppliers in a value return, as those can build the type themselves.
     */
    private List<Value> withSupplied(@NotNull Value type) {
        List<Value> values = new ArrayList<>(List.of(type));
        Set<Value> followed = Collections.newSetFromMap(new IdentityHashMap<>());
        for (int i = 0; i < values.size() && values.size() < MAX_SUPPLIERS; i++) {
            Values.find(values.get(i), value -> {
                if (value instanceof Value.Lambda lambda && followed.add(lambda)) {
                    Value supplied = this.supplied(lambda);
                    if (supplied != null) {
                        values.add(supplied);
                    }
                }
                return false;
            });
        }

        return values;
    }

    @Nullable
    private Value supplied(@NotNull Value.Lambda lambda) {
        boolean supplier = lambda.implStatic() && MethodTypeDesc.ofDescriptor(lambda.implDescriptor()).parameterCount() == lambda.captures().size();
        if (!supplier) {
            return null;
        }

        try {
            Trace trace = this.vm.trace(lambda.implOwner(), lambda.implMethod(), lambda.captures());
            return trace == null ? null : trace.returned();
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    // Every type is built with a key that has its name
    @Nullable
    private Identifier keyId(@NotNull Value value) {
        Value key = Values.find(value, inner -> inner instanceof Value.StaticCall(String owner, String name, List<Value> args)
                && owner.equals(RESOURCE_KEY) && name.equals(CREATE)
                && Values.contains(args.getFirst(), registry -> registry instanceof Value.Field(String _, String field) && field.equals(ENTITY_TYPE)));
        return key == null ? null : identifier(Conduits.as(key, ResourceKey.class, this.context));
    }

    @Nullable
    private static Identifier deferredId(@NotNull Value value) {
        if (value instanceof Value.InstanceCall(String _, String _, Value holder, List<Value> _)
                && holder instanceof Value.InstanceCall(String owner, String name, Value register, List<Value> args)
                && owner.equals(DEFERRED_REGISTER) && name.equals(REGISTER)
                && !args.isEmpty() && args.getFirst() instanceof Value.Literal(String path)
                && register instanceof Value.StaticCall(String createOwner, String create, List<Value> createArgs)
                && createOwner.equals(DEFERRED_REGISTER) && create.equals(CREATE)
                && createArgs.size() == 2 && createArgs.get(1) instanceof Value.Literal(String namespace)) {
            return Identifier.fromNamespaceAndPath(namespace, path);
        }

        return null;
    }

    // Every type is registered by the time mods are scanned, so it can be read from the field it's stored in
    @Nullable
    private Identifier registeredId(@NotNull Value value) {
        // Don't create anything, as that could try to register the type again
        if (Values.contains(value, inner -> inner instanceof Value.Constructed || inner instanceof Value.StaticCall)) {
            return null;
        }

        try {
            return new ValueEvaluator().evaluate(value, this) instanceof net.minecraft.world.entity.EntityType<?> live
                    ? BuiltInRegistries.ENTITY_TYPE.getResourceKey(live).map(net.minecraft.resources.ResourceKey::identifier).orElse(null)
                    : null;
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    // The helpers of some libraries only take the name, and add the namespace of the mod by themselves
    @Nullable
    private static Identifier namedId(@NotNull Value value) {
        Set<String> names = new HashSet<>();
        Values.find(value, inner -> {
            if (inner instanceof Value.Literal(String name)) {
                names.add(name);
            }
            return false;
        });

        List<Identifier> found = names.isEmpty() ? List.of() : BuiltInRegistries.ENTITY_TYPE.keySet().stream()
                .filter(id -> !id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE) && names.contains(id.getPath()))
                .toList();
        return found.size() == 1 ? found.getFirst() : null;
    }

    /**
     * Gets the identifier of a key.
     *
     * @param key the key, as read from a mod
     * @return the identifier, or null if it isn't known
     */
    @Nullable
    static Identifier identifier(@Nullable ResourceKey key) {
        org.geysermc.hydraulic.entity.conduit.Identifier id = key == null ? null : key.identifier();
        return id == null || id.namespace() == null || id.path() == null ? null : Identifier.fromNamespaceAndPath(id.namespace(), id.path());
    }

    /**
     * An entity type.
     *
     * @param id the id of the type
     * @param entityClass the name of the class its entities are made from, or null if it isn't known
     */
    record Type(@NotNull Identifier id, @Nullable String entityClass) {
    }
}
