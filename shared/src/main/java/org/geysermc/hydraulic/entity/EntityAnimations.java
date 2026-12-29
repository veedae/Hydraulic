package org.geysermc.hydraulic.entity;

import org.geysermc.hydraulic.entity.animation.AnimationCompiler.CompiledAnimation;
import org.geysermc.hydraulic.entity.animation.AnimationCompiler.KeyframeAnimation;
import org.geysermc.pack.bedrock.resource.entity.cliententity.Description;
import org.geysermc.pack.bedrock.resource.entity.cliententity.description.Scripts;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Collects the animations a client entity plays, which adults and babies have their own of.
 */
final class EntityAnimations {
    private static final String SETUP_ANIMATION = "setup";
    private static final String BABY_PREFIX = "baby_";

    private final boolean hasBaby;
    private final Map<String, String> animations = new LinkedHashMap<>();
    private final List<Map<String, String>> animate = new ArrayList<>();
    private final List<String> preAnimation = new ArrayList<>();
    private final List<String> initialize = new ArrayList<>();
    private final Map<String, String> adultVisibility = new LinkedHashMap<>();
    private final Map<String, String> babyVisibility = new LinkedHashMap<>();

    /**
     * @param hasBaby whether babies are drawn with a model of their own
     */
    EntityAnimations(boolean hasBaby) {
        this.hasBaby = hasBaby;
    }

    /**
     * Adds what plays on one of the entity's models.
     *
     * @param animation the animation
     * @param baby whether it is for the model of babies
     */
    void add(@NotNull CompiledAnimation animation, boolean baby) {
        String prefix = baby ? BABY_PREFIX : "";
        if (!animation.channels().isEmpty()) {
            this.animations.put(prefix + SETUP_ANIMATION, animation.name());
            this.animate.add(Map.of(prefix + SETUP_ANIMATION, this.whenAged("1", "0", baby)));
        }

        for (KeyframeAnimation keyframe : animation.keyframes()) {
            this.animations.put(prefix + keyframe.key(), keyframe.name());
            this.animate.add(Map.of(prefix + keyframe.key(), this.whenAged(keyframe.weight(), "0", baby)));
        }

        this.preAnimation.addAll(animation.preAnimation());
        this.initialize.addAll(animation.initialize());
        (baby ? this.babyVisibility : this.adultVisibility).putAll(animation.partVisibility());
    }

    /**
     * Gets when each bone is shown, for bones that are ever hidden.
     *
     * @return the conditions, by bone
     */
    @NotNull
    Map<String, String> partVisibility() {
        Set<String> bones = new HashSet<>(this.adultVisibility.keySet());
        bones.addAll(this.babyVisibility.keySet());

        // Both models can have a bone with the same name
        Map<String, String> visibility = new LinkedHashMap<>();
        for (String bone : bones) {
            visibility.put(bone, this.whenAged(this.adultVisibility.getOrDefault(bone, "1"), this.babyVisibility.getOrDefault(bone, "1"), false));
        }

        return visibility;
    }

    /**
     * Makes a client entity play the animations.
     *
     * @param description the client entity
     */
    void apply(@NotNull Description description) {
        if (this.animate.isEmpty()) {
            return;
        }

        description.animations(this.animations);

        Scripts scripts = new Scripts();
        scripts.animate(this.animate);
        if (!this.preAnimation.isEmpty()) {
            scripts.preAnimation(this.preAnimation.toArray(String[]::new));
        }

        if (!this.initialize.isEmpty()) {
            scripts.initialize(this.initialize.toArray(String[]::new));
        }

        description.scripts(scripts);
    }

    // Picks between what is for the model and what is for the other one
    @NotNull
    private String whenAged(@NotNull String own, @NotNull String other, boolean baby) {
        if (!this.hasBaby || own.equals(other)) {
            return own;
        }

        return "query.is_baby ? (" + (baby ? own : other) + ") : (" + (baby ? other : own) + ")";
    }
}
