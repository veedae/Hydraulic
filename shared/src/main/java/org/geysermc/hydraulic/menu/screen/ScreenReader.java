package org.geysermc.hydraulic.menu.screen;

import net.kyori.adventure.key.Key;
import net.minecraft.resources.Identifier;
import org.geysermc.conduit.Summary;
import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.entity.runtime.ValueEvaluator;
import org.geysermc.hydraulic.entity.runtime.ValueEvaluator.ClientObject;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads what a Java screen draws behind its slots from its code.
 */
final class ScreenReader {
    private static final String BASE_SCREEN = ScreenScanner.VANILLA_SCREENS + "AbstractContainerScreen";
    private static final List<Value> CONSTRUCTOR_ARGUMENTS = List.of(new Value.Parameter(0), new Value.Parameter(1), new Value.Parameter(2));
    /** Where screens draw their background, which only some do in the method that is meant for it. */
    private static final List<String> DRAWING_METHODS = List.of("extractBackground", "extractContents");
    private static final int DEFAULT_WIDTH = 176;
    private static final int DEFAULT_HEIGHT = 166;
    private static final int TEXTURE_SIZE = 256;
    /** How many methods of a mod that call each other are followed. */
    private static final int MAX_DEPTH = 3;

    private final ClientCode code;
    private final Logger logger;

    ScreenReader(@NotNull ClientCode code, @NotNull Logger logger) {
        this.code = code;
        this.logger = logger;
    }

    /**
     * Reads the background of a screen.
     *
     * @param className the name of the screen's class
     * @param menu the menu of the screen
     * @return the background, or {@code null} if the screen doesn't draw any
     */
    @Nullable
    ScreenBackground read(@NotNull String className, @NotNull Object menu) {
        Summary constructor = this.code.summarize(new Value.Constructed(className, CONSTRUCTOR_ARGUMENTS));
        if (constructor == null) {
            return null;
        }

        List<Value> superArguments = superArguments(constructor);
        ClientObject screen = this.open(className, menu, constructor, superArguments);
        int width = size(screen, "imageWidth");
        int height = size(screen, "imageHeight");

        List<ScreenBackground.Image> images = new ArrayList<>();
        for (String method : DRAWING_METHODS) {
            Summary drawn = images.isEmpty() ? this.code.summarize(className, method) : null;
            if (drawn != null) {
                this.addImages(images, drawn, screen, 0);
            }
        }

        // Vanilla's screens draw the texture that they are created with
        Identifier texture = images.isEmpty() ? this.texture(superArguments, menu) : null;
        if (texture != null) {
            images.add(new ScreenBackground.Image(key(texture), 0, 0, width, height, 0, 0, width, height, TEXTURE_SIZE, TEXTURE_SIZE));
        }
        return images.isEmpty() ? null : new ScreenBackground(width, height, images);
    }

    /**
     * Gets what a screen passes to the constructor of vanilla's screen that it extends.
     */
    @NotNull
    private static List<Value> superArguments(@NotNull Summary constructor) {
        return constructor.invocations().stream()
                .map(Summary.Invocation::call)
                .filter(call -> call instanceof Value.InstanceCall(String owner, String name, Value.This _, List<Value> _)
                        && owner.replace('.', '/').startsWith(ScreenScanner.VANILLA_SCREENS) && name.equals(ScreenScanner.CONSTRUCTOR))
                .map(call -> ((Value.InstanceCall) call).args())
                .findFirst().orElse(List.of());
    }

    /**
     * Gets the fields that a screen has once it is opened, as if it filled the whole window.
     */
    @NotNull
    private ClientObject open(@NotNull String className, @NotNull Object menu, @NotNull Summary constructor, @NotNull List<Value> superArguments) {
        Map<String, Object> fields = new HashMap<>(Map.of("imageWidth", DEFAULT_WIDTH, "imageHeight", DEFAULT_HEIGHT));
        // Only the base screen can be given a size
        if (superArguments.size() == 5) {
            fields.put("imageWidth", this.code.evaluate(superArguments.get(3), menu));
            fields.put("imageHeight", this.code.evaluate(superArguments.get(4), menu));
        }
        fields.put("menu", menu);
        fields.putAll(this.code.fields(constructor, menu));
        fields.putAll(this.code.fields(this.code.summarize(className, "init"), new ClientObject(className, fields)));

        fields.putAll(Map.of("width", fields.get("imageWidth"), "height", fields.get("imageHeight"), "leftPos", 0, "topPos", 0));
        return new ClientObject(className, fields);
    }

    private static int size(@NotNull ClientObject screen, @NotNull String field) {
        return (int) ValueEvaluator.number(screen.fields().get(field));
    }

    @Nullable
    private Identifier texture(@NotNull List<Value> superArguments, @NotNull Object menu) {
        for (Value argument : superArguments) {
            try {
                if (this.code.evaluate(argument, menu) instanceof Identifier texture) {
                    return texture;
                }
            } catch (RuntimeException | LinkageError ignored) {
                // Not a texture
            }
        }
        return null;
    }

    /**
     * Adds the images that a method draws, and those that the mod's other methods draw for it.
     *
     * @param images the images to add to
     * @param method the method
     * @param subject what to evaluate the method in
     * @param depth how many methods called each other to get here
     */
    private void addImages(@NotNull List<ScreenBackground.Image> images, @NotNull Summary method, @NotNull Object subject, int depth) {
        for (Summary.Invocation invocation : method.invocations()) {
            if (!(invocation.call() instanceof Value.InstanceCall call)) {
                continue;
            }

            boolean isImage = call.methodName().equals("blit") && call.args().size() >= 10;
            // The summary already has what the object's own methods draw
            boolean draws = depth < MAX_DEPTH && !(call.receiver() instanceof Value.This)
                    && call.args().stream().anyMatch(argument -> isGraphics(argument, subject));
            if (!isImage && !draws) {
                continue;
            }

            try {
                if (invocation.condition() != null && ValueEvaluator.number(this.code.evaluate(invocation.condition(), subject)) == 0) {
                    continue;
                }
                if (isImage) {
                    images.add(this.image(call.args(), subject));
                    continue;
                }
                Summary called = this.code.summarize(call, subject);
                if (called != null) {
                    this.addImages(images, called, new ClientCode.Call(call, subject), depth + 1);
                }
            } catch (RuntimeException | LinkageError e) {
                // The first image is the background itself, the others are drawn on top of it
                if (images.isEmpty() && isImage) {
                    throw e;
                }
                this.logger.debug("Leaving out an image: {}", call);
            }
        }
    }

    /**
     * Checks whether a value is what a screen is drawn with, which is the first parameter of the screen's methods.
     */
    private static boolean isGraphics(@NotNull Value value, @NotNull Object subject) {
        return value instanceof Value.Parameter(int index)
                && (subject instanceof ClientCode.Call(Value.InstanceCall call, Object caller) ? isGraphics(call.args().get(index), caller) : index == 0);
    }

    /**
     * Reads the arguments of one of the {@code blit} methods of {@code GuiGraphicsExtractor}.
     */
    @NotNull
    private ScreenBackground.Image image(@NotNull List<Value> args, @NotNull Object subject) {
        Identifier texture = (Identifier) this.code.evaluate(args.get(1), subject);
        int[] numbers = args.subList(2, args.size()).stream()
                .mapToInt(arg -> (int) ValueEvaluator.number(this.code.evaluate(arg, subject)))
                .toArray();
        // The longer methods also take the size of the part of the texture to draw
        boolean hasRegion = numbers.length >= 10;
        int textureSize = hasRegion ? 8 : 6;
        return new ScreenBackground.Image(
                key(texture),
                numbers[0], numbers[1], numbers[4], numbers[5], numbers[2], numbers[3],
                numbers[hasRegion ? 6 : 4], numbers[hasRegion ? 7 : 5], numbers[textureSize], numbers[textureSize + 1]
        );
    }

    @NotNull
    private static Key key(@NotNull Identifier texture) {
        return Key.key(texture.getNamespace(), texture.getPath().replaceFirst("^textures/", ""));
    }
}
