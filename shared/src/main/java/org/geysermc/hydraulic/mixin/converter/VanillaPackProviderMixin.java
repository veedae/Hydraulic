package org.geysermc.hydraulic.mixin.converter;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.geysermc.pack.converter.util.VanillaPackProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.util.List;

@Mixin(value = VanillaPackProvider.class, remap = false)
public class VanillaPackProviderMixin {
    /**
     * Extra paths to keep when stripping the vanilla jar.
     */
    @Unique
    private static final List<String> KEPT_PATHS = List.of(
            "/assets/minecraft/items/", // Used for items that look like vanilla ones
            "/assets/minecraft/equipment/", // Used for armor that looks like vanilla armor
            "/assets/minecraft/textures/entity/", // Used for entities that look like vanilla ones
            "/assets/minecraft/textures/block/", // Used to check if blocks are transparent or animated
            "/assets/minecraft/textures/item/", // Used for icons
            "/assets/minecraft/textures/particle/", // Used for particles that look like vanilla ones
            "/assets/minecraft/textures/colormap/", // Used to resolve item tints
            "/net/minecraft/client/particle/", // Used to run the particles of mods
            "/net/minecraft/client/animation/", // The rest is used to run what draws the blocks of mods
            "/net/minecraft/client/color/",
            "/net/minecraft/client/model/",
            "/net/minecraft/client/renderer/",
            "/net/minecraft/client/resources/model/",
            "/com/mojang/blaze3d/vertex/"
    );

    /**
     * Written next to the vanilla version, so that a jar stripped of files that are kept now is downloaded again.
     */
    @Unique
    private static final String KEPT_PATHS_ID = " " + Integer.toHexString(KEPT_PATHS.hashCode());

    @WrapOperation(
            method = "*",
            at = @At(value = "INVOKE", target = "Ljava/util/List;contains(Ljava/lang/Object;)Z")
    )
    private static boolean keepExtraPaths(List<?> instance, Object value, Operation<Boolean> original) {
        return original.call(instance, value) || (value instanceof String path && KEPT_PATHS.stream().anyMatch(path::startsWith));
    }

    @WrapOperation(
            method = "create(Ljava/nio/file/Path;Ljava/lang/String;Lorg/geysermc/pack/converter/util/LogListener;)V",
            at = @At(value = "INVOKE", target = "Ljava/nio/file/Files;writeString(Ljava/nio/file/Path;Ljava/lang/CharSequence;[Ljava/nio/file/OpenOption;)Ljava/nio/file/Path;")
    )
    private static Path writeKeptPaths(Path path, CharSequence version, OpenOption[] options, Operation<Path> original) {
        return original.call(path, version + KEPT_PATHS_ID, options);
    }

    @ModifyReturnValue(method = "readCachedVersion", at = @At("RETURN"))
    private static String checkKeptPaths(String version) {
        return version != null && version.endsWith(KEPT_PATHS_ID) ? version.substring(0, version.length() - KEPT_PATHS_ID.length()) : null;
    }
}
