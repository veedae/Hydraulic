package org.geysermc.hydraulic.entity.conduit;

import org.geysermc.conduit.CaptureChannel;
import org.geysermc.conduit.Intercept;
import org.geysermc.conduit.Value;

@Intercept("net.minecraft.world.entity.EntityType$Builder")
public class EntityTypeBuilder {

    @Intercept.Capture
    public static CaptureChannel<EntityTypeBuild> CAPTURE;

    public static void build(Value builder, ResourceKey key) {
        CAPTURE.emit(new EntityTypeBuild(builder, key));
    }
}
