package org.geysermc.hydraulic.entity;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import org.geysermc.geyser.api.entity.custom.CustomEntityDefinition;
import org.geysermc.geyser.api.event.lifecycle.GeyserDefineEntitiesEvent;
import org.geysermc.hydraulic.block.BlockModel;
import org.geysermc.hydraulic.item.ItemIcon;
import org.geysermc.hydraulic.item.ItemModels;
import org.geysermc.hydraulic.pack.PackLogListener;
import org.geysermc.hydraulic.pack.context.PackPostProcessContext;
import org.geysermc.hydraulic.util.GeoUtil;
import org.geysermc.pack.bedrock.resource.entity.ClientEntity;
import org.geysermc.pack.bedrock.resource.entity.Entity;
import org.geysermc.pack.bedrock.resource.entity.cliententity.Description;
import org.geysermc.pack.bedrock.resource.entity.cliententity.description.Scripts;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Converts the entities that are drawn without a model, for the entity module.
 */
final class SpriteEntities {
    private static final String DEFAULT = "default";
    private static final String BILLBOARD = "billboard";

    private final Map<String, List<SpriteEntity>> entities = new ConcurrentHashMap<>();

    /**
     * Stores a mod's entities for later use.
     *
     * @param mod the mod's id
     * @param entities the entities
     */
    void preProcess(@NotNull String mod, @NotNull List<SpriteEntity> entities) {
        this.entities.put(mod, List.copyOf(entities));
    }

    /**
     * Gets the identifiers of a mod's entities.
     *
     * @param mod the mod's id
     * @return the identifiers
     */
    @NotNull
    List<String> ids(@NotNull String mod) {
        return this.entities.getOrDefault(mod, List.of()).stream().map(entity -> entity.id().toString()).toList();
    }

    /**
     * Adds a mod's entities to its pack.
     *
     * @param context the context of the pack
     */
    void postProcess(@NotNull PackPostProcessContext<?> context) {
        for (SpriteEntity sprite : this.entities.getOrDefault(context.mod().id(), List.of())) {
            String texture = texture(context, sprite);
            if (texture == null && sprite.item() != null) {
                context.logger().warn("Could not find the icon of the item {} is drawn as", sprite.id());
            }

            ClientEntity clientEntity = new ClientEntity();
            clientEntity.description(texture == null ? invisible(sprite.id()) : sprite(sprite, texture));

            Entity entity = new Entity();
            entity.formatVersion("1.10.0");
            entity.clientEntity(clientEntity);
            context.bedrockResourcePack().addClientEntity(entity, "entity/" + sprite.id().getPath() + ".entity.json");
        }
    }

    /**
     * Registers a mod's entities with Geyser.
     *
     * @param mod the mod's id
     * @param event the event to register them in
     */
    void defineEntities(@NotNull String mod, @NotNull GeyserDefineEntitiesEvent event) {
        for (SpriteEntity entity : this.entities.getOrDefault(mod, List.of())) {
            event.register(CustomEntityDefinition.of(entity.id().toString()));
        }
    }

    @Nullable
    private static String texture(@NotNull PackPostProcessContext<?> context, @NotNull SpriteEntity sprite) {
        if (sprite.item() == null) {
            return null;
        }

        PackLogListener logListener = new PackLogListener(context.logger());
        ItemIcon icon = ItemIcon.of(context.allAssets(), sprite.item(), logListener);
        if (icon != null) {
            return icon.addTo(context.bedrockResourcePack(), context.allAssets(), context.mod(), BuiltInRegistries.ITEM.getKey(sprite.item()));
        }

        // Items with a 3D model, such as blocks, have no icon
        return ItemModels.inInventory(context.allAssets(), sprite.item()).stream()
                .map(reference -> context.allAssets().model(reference.model()))
                .filter(Objects::nonNull)
                .map(model -> BlockModel.of(context.allAssets(), model, logListener).texture(BlockModel.PARTICLE))
                .filter(particle -> particle != null && particle.key() != null && context.allAssets().texture(particle.key()) != null)
                .findFirst()
                .map(particle -> context.allAssets().bedrockPath(particle.key()))
                .orElse(null);
    }

    // Everything here is what Bedrock itself draws snowballs with
    @NotNull
    private static Description sprite(@NotNull SpriteEntity sprite, @NotNull String texture) {
        // The geometry is twice the size of a snowball, which Geyser makes up for when it throws them itself
        boolean thrown = ThrowableItemProjectile.class.isAssignableFrom(EntityClasses.of(sprite.id()));
        Scripts scripts = new Scripts();
        scripts.scale(Float.toString(thrown ? sprite.scale() : sprite.scale() / 2));
        scripts.animate(List.of(Map.of(BILLBOARD, "1")));

        Description description = new Description();
        description.identifier(sprite.id().toString());
        description.materials(Map.of(DEFAULT, "snowball"));
        description.textures(Map.of(DEFAULT, texture));
        description.geometry(Map.of(DEFAULT, "geometry.item_sprite"));
        description.renderControllers(new String[] { "controller.render.item_sprite" });
        description.animations(Map.of(BILLBOARD, "animation.actor.billboard"));
        description.scripts(scripts);
        return description;
    }

    @NotNull
    private static Description invisible(@NotNull Identifier id) {
        Description description = new Description();
        description.identifier(id.toString());
        description.materials(Map.of(DEFAULT, "entity_alphatest"));
        description.geometry(Map.of(DEFAULT, GeoUtil.EMPTY_GEOMETRY));
        description.renderControllers(new String[0]);
        return description;
    }
}
