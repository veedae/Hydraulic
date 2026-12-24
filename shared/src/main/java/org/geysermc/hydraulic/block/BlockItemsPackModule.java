package org.geysermc.hydraulic.block;

import com.google.auto.service.AutoService;
import net.minecraft.core.registries.BuiltInRegistries;
import org.geysermc.conduit.ConduitContext;
import org.geysermc.geyser.api.event.lifecycle.GeyserDefineResourcePacksEvent;
import org.geysermc.hydraulic.pack.PackModule;
import org.geysermc.hydraulic.pack.context.PackEventContext;
import org.jetbrains.annotations.NotNull;

import java.util.Set;

/**
 * Finds the blocks that need their items shown to Bedrock players, see {@link BlockItems}.
 */
@AutoService(PackModule.class)
public class BlockItemsPackModule extends PackModule<BlockItemsPackModule> {
    public BlockItemsPackModule() {
        this.listenOn(GeyserDefineResourcePacksEvent.class, this::findBlocks);
    }

    private void findBlocks(@NotNull PackEventContext<GeyserDefineResourcePacksEvent, BlockItemsPackModule> context) {
        // Reading the code of a mod is slow, and most mods don't add block entities
        boolean hasBlockEntities = BuiltInRegistries.BLOCK_ENTITY_TYPE.keySet().stream()
                .anyMatch(type -> type.getNamespace().equals(context.mod().namespace()));
        ConduitContext code = hasBlockEntities ? context.modCode() : null;
        if (code == null) {
            return;
        }

        try (code) {
            Set<String> blockEntities = ItemRendererScanner.scan(code);
            BlockItems.addDrawn(blockEntities);
            context.logger().debug("The renderers of these draw items: {}", blockEntities);
        }
    }
}
