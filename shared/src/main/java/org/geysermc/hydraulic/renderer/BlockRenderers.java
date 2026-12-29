package org.geysermc.hydraulic.renderer;

import net.kyori.adventure.key.Key;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import org.geysermc.conduit.ConduitContext;
import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.HydraulicImpl;
import org.geysermc.hydraulic.client.ClientEvaluator;
import org.geysermc.hydraulic.entity.animation.Values;
import org.geysermc.hydraulic.entity.conduit.ModelLayerLocation;
import org.geysermc.hydraulic.entity.conduit.ModelLayerRegistration;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.geysermc.hydraulic.util.ConduitUtil;
import org.geysermc.hydraulic.util.RegistryUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URLClassLoader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Finds out what blocks look like that aren't only shown with models. Those have a block entity that the client draws in
 * code, so that code is run once for each state of a block.
 */
public final class BlockRenderers {
    private static final String RENDERER_PROVIDER = "net/minecraft/client/renderer/blockentity/BlockEntityRendererProvider";
    private static final String DRAWER = BlockRenderers.class.getPackageName() + ".client.ClientBlockDrawer";

    private final HydraulicImpl hydraulic;
    private final ClassLoader loader;
    private final ClientEvaluator evaluator;
    private final BlockDrawer drawer;
    private final RendererLevel level;
    private final Map<Identifier, FluidTextures> fluids = new HashMap<>();
    private final BlockEntityTypes types = new BlockEntityTypes();
    // Those that can't be drawn, to only log that once for each of them
    private final Set<BlockEntityType<?>> failed = new HashSet<>();

    /**
     * @param hydraulic the Hydraulic instance
     * @throws ReflectiveOperationException if the classes of the client can't be used
     */
    public BlockRenderers(@NotNull HydraulicImpl hydraulic) throws ReflectiveOperationException {
        this.hydraulic = hydraulic;
        this.loader = new RendererClassLoader(hydraulic.getPackManager().vanillaClasses());
        this.evaluator = new ClientEvaluator(this.loader);
        this.drawer = (BlockDrawer) Class.forName(DRAWER, true, this.loader).getConstructor().newInstance();
        this.level = new RendererLevel(hydraulic.server());
    }

    /**
     * Adds everything a mod registers to draw its blocks with.
     *
     * @param mod the mod
     * @param logger the logger
     */
    public void add(@NotNull ModInfo mod, @NotNull Logger logger) {
        ConduitContext conduit = ConduitUtil.open(this.hydraulic, mod);
        try (URLClassLoader _ = conduit.classLoader()) {
            RendererScanner scanner = new RendererScanner(conduit, RENDERER_PROVIDER);
            // Renderers need their models when they are made
            scanner.layers().forEach(layer -> this.addLayer(layer, logger));
            scanner.skullModels().forEach(model -> this.addSkull(model, logger));
            scanner.renderers().forEach(renderer -> this.addRenderer(renderer, logger));
            scanner.fluidModels().forEach(model -> this.addFluid(model, logger));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void addLayer(@NotNull ModelLayerRegistration registration, @NotNull Logger logger) {
        ModelLayerLocation location = registration.location();
        Identifier model = Identifier.fromNamespaceAndPath(location.model().namespace(), location.model().path());
        try {
            this.drawer.addLayer(model, location.layer(), this.evaluator.provided(registration.definition()));
        } catch (RuntimeException | LinkageError e) {
            logger.debug("Could not build the model layer {}#{}", model, location.layer(), e);
        }
    }

    private void addRenderer(@NotNull RendererScanner.Renderer renderer, @NotNull Logger logger) {
        try {
            Set<BlockEntityType<?>> types = this.types.find(renderer.type());
            if (types.isEmpty() && renderer.provider() instanceof Value.Lambda provider && Values.created(provider) != null) {
                types = this.types.find(Class.forName(Values.created(provider), false, this.loader));
            }
            if (types.isEmpty()) {
                logger.debug("Block entity renderer registration for {} could not be resolved", renderer.type());
                return;
            }

            Object provider = this.evaluator.evaluate(renderer.provider(), this);
            types.forEach(type -> this.drawer.addRenderer(type, provider));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            logger.warn("Could not use the renderer {}", renderer.provider(), e);
        }
    }

    private void addSkull(@NotNull RendererScanner.SkullModel registration, @NotNull Logger logger) {
        try {
            SkullBlock.Type type = (SkullBlock.Type) this.evaluator.evaluate(registration.type(), this);
            Object first = this.evaluator.evaluate(registration.first(), this);
            Object second = this.evaluator.evaluate(registration.second(), this);
            if (first instanceof Identifier texture) {
                this.drawer.addSkull(type, texture, second);
            } else {
                this.drawer.addSkull(type, (Identifier) second, first);
            }
        } catch (RuntimeException | LinkageError e) {
            logger.warn("Could not use the model of the skull {}", registration.type(), e);
        }
    }

    private void addFluid(@NotNull RendererScanner.FluidModel registration, @NotNull Logger logger) {
        try {
            FluidTextures textures = this.drawer.fluid(this.evaluator.evaluate(registration.model(), this));
            Set<Identifier> fluids = registration.registeredWith().stream()
                    .map(value -> {
                        Identifier registered = RegistryUtil.registeredId(BuiltInRegistries.FLUID, value);
                        return registered == null ? RegistryUtil.namedId(BuiltInRegistries.FLUID, value) : registered;
                    })
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            if (fluids.isEmpty()) {
                fluids = Set.of(namedAfter(textures.still()));
            }
            fluids.forEach(fluid -> this.fluids.put(fluid, textures));
        } catch (RuntimeException | LinkageError e) {
            logger.warn("Could not use the model of the fluid {}", registration.registeredWith(), e);
        }
    }

    // A fluid that isn't read from a field can't be found in the registry, but usually has the name of its texture
    private static Identifier namedAfter(Key texture) {
        String name = texture.value().substring(texture.value().lastIndexOf('/') + 1).replaceFirst("_still$", "");
        return Identifier.fromNamespaceAndPath(texture.namespace(), name);
    }

    /**
     * Gets what a fluid is shown with.
     *
     * @param fluid the fluid
     * @return the textures, or null if they aren't known
     */
    @Nullable
    public FluidTextures fluid(@NotNull Fluid fluid) {
        return this.fluids.get(BuiltInRegistries.FLUID.getKey(fluid));
    }

    /**
     * Draws a state of a block.
     *
     * @param state the state
     * @param logger the logger
     * @return the cubes that are shown in addition to the models of the block
     */
    @NotNull
    public List<DrawnCube> draw(@NotNull BlockState state, @NotNull Logger logger) {
        BlockEntity entity = null;
        try {
            entity = state.getBlock() instanceof EntityBlock block ? block.newBlockEntity(BlockPos.ZERO, state) : null;
            if (entity == null || !this.drawer.hasRenderer(entity.getType()) || this.failed.contains(entity.getType())) {
                return List.of();
            }

            this.level.show(entity);
            return this.drawer.draw(entity);
        } catch (RuntimeException | LinkageError e) {
            if (entity != null) {
                this.failed.add(entity.getType());
            }
            logger.warn("Could not draw the block {}: {}", BuiltInRegistries.BLOCK.getKey(state.getBlock()), e.toString());
            logger.debug("Stack trace", e);
            return List.of();
        }
    }
}
