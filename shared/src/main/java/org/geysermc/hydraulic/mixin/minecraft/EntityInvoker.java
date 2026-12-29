package org.geysermc.hydraulic.mixin.minecraft;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Exposes how an entity moves and seats its riders, which decides how it is animated and where Bedrock shows them.
 */
@Mixin(Entity.class)
public interface EntityInvoker {

    /**
     * Gets whether the entity moves through the air in every direction, as flying mobs do.
     *
     * @return whether it does
     */
    @Invoker("omnidirectionalAirMover")
    boolean hydraulic$omnidirectionalAirMover();

    /**
     * Works out where a rider of this entity sits.
     *
     * @param rider the rider
     * @param mover given the position the rider belongs at
     */
    @Invoker("positionRider")
    void hydraulic$positionRider(Entity rider, Entity.MoveFunction mover);
}
