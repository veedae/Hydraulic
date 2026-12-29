package org.geysermc.hydraulic.particle;

import com.google.auto.service.AutoService;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.kyori.adventure.key.Key;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.geysermc.conduit.ConduitContext;
import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.Constants;
import org.geysermc.hydraulic.pack.PackModule;
import org.geysermc.hydraulic.pack.context.PackPostProcessContext;
import org.geysermc.hydraulic.pack.context.PackPreProcessContext;
import org.geysermc.hydraulic.particle.client.ParticleFactories;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.geysermc.hydraulic.util.ConduitUtil;
import org.geysermc.hydraulic.util.ImageUtil;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import team.unnamed.creative.texture.Texture;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Makes the particles of mods visible on Bedrock.
 */
@AutoService(PackModule.class)
public class ParticlePackModule extends PackModule<ParticlePackModule> {
    private static final String CLASS = ".class";

    // The textures of every type of particle that can be shown, by mod id
    private final Map<String, Map<Identifier, List<Key>>> particles = new HashMap<>();
    private ParticleFactories factories;

    public ParticlePackModule() {
        this.preProcess(this::preProcess);
        this.postProcess(this::postProcess);
    }

    private void preProcess(@NotNull PackPreProcessContext<ParticlePackModule> context) {
        Map<Identifier, List<Key>> textures = textures(context.mod(), context.logger());
        if (textures.isEmpty() || context.mod().origin().isEmpty()) {
            return;
        }

        Map<Identifier, Value> providers;
        ConduitContext conduit = ConduitUtil.open(context.hydraulic(), context.mod());
        try (URLClassLoader _ = conduit.classLoader()) {
            providers = ParticleScanner.scan(conduit, context.hydraulic().particleProviderInfo(), context.logger());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        if (this.factories == null) {
            this.factories = new ParticleFactories(vanillaClasses(context.hydraulic().getPackManager().getVanillaPath())::get);
        }

        textures.keySet().removeIf(type -> !this.register(type, providers.get(type), textures.get(type).size(), context.logger()));
        this.particles.put(context.mod().id(), textures);
        context.logger().info("Particles to convert: {} in mod {}", textures.size(), context.mod().id());
    }

    private boolean register(@NotNull Identifier type, Value provider, int textures, @NotNull Logger logger) {
        if (provider == null) {
            logger.warn("Could not find what shows the particle {}", type);
            return false;
        }

        try {
            ModdedParticles.register(BuiltInRegistries.PARTICLE_TYPE.getValue(type), this.factories.create(provider, textures));
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            logger.warn("Could not use what shows the particle {}", type, e);
            return false;
        }
    }

    private void postProcess(@NotNull PackPostProcessContext<ParticlePackModule> context) {
        this.particles.getOrDefault(context.mod().id(), Map.of()).forEach((type, keys) -> {
            List<BufferedImage> images = new ArrayList<>();
            for (Key key : keys) {
                Texture texture = context.allAssets().texture(key);
                BufferedImage image = texture == null ? null : ImageUtil.readFirstFrame(texture);
                images.add(image == null ? new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB) : image);
            }

            String name = type.getNamespace() + "/" + type.getPath();
            String texture = "textures/particles/" + name;
            context.bedrockResourcePack().addExtraFile(ImageUtil.toPng(sideBySide(images)), texture + ".png");
            for (ParticleEffect effect : ParticleEffect.all(type)) {
                String file = "particles/" + effect.identifier().replace(':', '/') + ".json";
                context.bedrockResourcePack().addExtraFile(effect.toJson(texture, images.size()), file);
            }
        });
    }

    @Override
    public boolean test(@NotNull PackPostProcessContext<ParticlePackModule> context) {
        return this.particles.containsKey(context.mod().id());
    }

    /**
     * Puts images next to each other, all stretched to the same size as they would be when they are shown.
     */
    private static BufferedImage sideBySide(@NotNull List<BufferedImage> images) {
        int width = images.stream().mapToInt(BufferedImage::getWidth).max().orElse(1);
        int height = images.stream().mapToInt(BufferedImage::getHeight).max().orElse(1);
        BufferedImage combined = new BufferedImage(width * images.size(), height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = combined.createGraphics();
        for (int i = 0; i < images.size(); i++) {
            graphics.drawImage(images.get(i), i * width, 0, width, height, null);
        }
        graphics.dispose();
        return combined;
    }

    // Gets the textures of each type of particle that this mod has the file of
    private static Map<Identifier, List<Key>> textures(@NotNull ModInfo mod, @NotNull Logger logger) {
        Map<Identifier, List<Key>> textures = new LinkedHashMap<>();
        for (Identifier type : BuiltInRegistries.PARTICLE_TYPE.keySet()) {
            Path file = type.getNamespace().equals(Identifier.DEFAULT_NAMESPACE)
                    ? null : mod.resolveFile("assets/" + type.getNamespace() + "/particles/" + type.getPath() + ".json");
            if (file == null) {
                continue;
            }

            try (Reader reader = Files.newBufferedReader(file)) {
                JsonArray names = Constants.GSON.fromJson(reader, JsonObject.class).getAsJsonArray("textures");
                List<Key> keys = new ArrayList<>();
                for (JsonElement name : names == null ? new JsonArray() : names) {
                    Key key = Key.key(name.getAsString());
                    keys.add(Key.key(key.namespace(), "particle/" + key.value()));
                }
                if (!keys.isEmpty()) {
                    textures.put(type, keys);
                }
            } catch (IOException | RuntimeException e) {
                logger.warn("Could not read the textures of the particle {}", type, e);
            }
        }
        return textures;
    }

    // Particles of mods often extend one of vanilla's, which a server doesn't have
    private static Map<String, byte[]> vanillaClasses(@NotNull Path vanillaPack) {
        Map<String, byte[]> classes = new HashMap<>();
        try (ZipFile zip = new ZipFile(vanillaPack.toFile())) {
            for (ZipEntry entry : zip.stream().filter(entry -> entry.getName().endsWith(CLASS)).toList()) {
                classes.put(entry.getName().substring(0, entry.getName().length() - CLASS.length()), zip.getInputStream(entry).readAllBytes());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return classes;
    }
}
