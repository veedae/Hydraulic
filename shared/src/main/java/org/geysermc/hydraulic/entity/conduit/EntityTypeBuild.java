package org.geysermc.hydraulic.entity.conduit;

import org.geysermc.conduit.Value;

/**
 * An entity type being built, such as {@code EntityType.Builder.of(Bunny::new, ...).build(key)}.
 *
 * <p>Every mod builds its entity types this way regardless of how it registers them, and the key
 * carries the type's name.
 *
 * @param builder the builder, with everything that was called on it
 * @param key the key the type is built with
 */
public record EntityTypeBuild(Value builder, ResourceKey key) {
}
