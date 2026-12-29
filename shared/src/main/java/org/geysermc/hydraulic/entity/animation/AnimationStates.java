package org.geysermc.hydraulic.entity.animation;

import net.minecraft.world.entity.AnimationState;
import org.geysermc.conduit.Value;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Recognises the animation states of entities, which mods can have their own kinds of.
 */
public final class AnimationStates {
    private AnimationStates() {
    }

    /**
     * Checks whether a class is vanilla's animation state, or one that extends it.
     *
     * @param name the internal name of the class
     * @return whether it is
     */
    public static boolean isAnimationState(@NotNull String name) {
        try {
            return AnimationState.class.isAssignableFrom(Class.forName(name.replace('/', '.'), false, AnimationStates.class.getClassLoader()));
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    /**
     * Gets the animation state a method is called on.
     *
     * @param call the call
     * @return the animation state, or null if the value isn't a call on one
     */
    @Nullable
    static Value calledOn(@NotNull Value call) {
        return call instanceof Value.InstanceCall(String owner, String _, Value state, _) && isAnimationState(owner) ? state : null;
    }
}
