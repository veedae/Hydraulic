package org.geysermc.hydraulic.menu.screen;

import net.kyori.adventure.key.Key;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.geysermc.conduit.ConduitContext;
import org.geysermc.conduit.Summary;
import org.geysermc.conduit.Value;
import org.geysermc.conduit.VirtualMachine;
import org.geysermc.conduit.VirtualMachineFactory;
import org.geysermc.conduit.asm.ClassInfo;
import org.geysermc.conduit.asm.ClassScanner;
import org.geysermc.hydraulic.entity.runtime.ValueEvaluator;
import org.geysermc.hydraulic.entity.runtime.ValueEvaluator.ClientObject;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.constant.ClassDesc;
import java.lang.reflect.AccessFlag;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Finds what the menu screens of a mod draw behind their slots, by reading the mod's client code.
 */
public final class ScreenScanner {
    private static final String CONSTRUCTOR = "<init>";
    private static final String VANILLA_SCREENS = "net/minecraft/client/gui/screens/inventory/";
    private static final String BASE_SCREEN = VANILLA_SCREENS + "AbstractContainerScreen";
    private static final String MINECRAFT = "net/minecraft/";
    /** The arguments that Minecraft creates a screen with, after the menu. */
    private static final List<ClassDesc> SCREEN_ARGUMENTS = List.of(
            ClassDesc.of("net.minecraft.world.entity.player.Inventory"), ClassDesc.of("net.minecraft.network.chat.Component")
    );

    private static final List<Value> CONSTRUCTOR_ARGUMENTS = List.of(new Value.Parameter(0), new Value.Parameter(1), new Value.Parameter(2));

    private final ConduitContext context;
    private final Logger logger;
    private final VirtualMachine vm;
    private final ValueEvaluator evaluator = new ValueEvaluator();
    private final Map<ClassDesc, String> screens = new HashMap<>();

    public ScreenScanner(@NotNull ConduitContext context, @NotNull Logger logger) {
        this.context = context;
        this.logger = logger;
        this.vm = VirtualMachineFactory.create(context).await();

        List<ClassInfo> classes = ClassScanner.scanAll(context.classLoader());
        Function<String, ClassInfo> lookup = ClassScanner.index(classes);
        for (ClassInfo type : classes) {
            ClassDesc menu = isMenuScreen(type, lookup) ? this.menu(type.name()) : null;
            if (menu != null) {
                this.screens.putIfAbsent(menu, type.name());
            }
        }
    }

    /**
     * Checks whether a class extends one of vanilla's screens for menus. Those only exist on the client, so the lookup
     * ends there.
     */
    private static boolean isMenuScreen(@NotNull ClassInfo type, @NotNull Function<String, ClassInfo> lookup) {
        ClassInfo last = type;
        while (last.superName() != null && lookup.apply(last.superName()) != null) {
            last = lookup.apply(last.superName());
        }
        return last.superName() != null && last.superName().startsWith(VANILLA_SCREENS);
    }

    /**
     * Finds the menu that a screen is for. How screens are registered differs between mods and loaders, but they all
     * take their menu in the constructor.
     *
     * @return the class of the menu, or {@code null} if the screen isn't opened by the server
     */
    @Nullable
    private ClassDesc menu(@NotNull String screen) {
        ClassModel code = this.read(screen);
        if (code == null || code.flags().has(AccessFlag.ABSTRACT)) {
            return null;
        }

        return code.methods().stream()
                .filter(method -> method.methodName().equalsString(CONSTRUCTOR))
                .map(method -> method.methodTypeSymbol().parameterList())
                .filter(arguments -> arguments.size() == 3 && arguments.subList(1, 3).equals(SCREEN_ARGUMENTS))
                .map(List::getFirst)
                .findFirst().orElse(null);
    }

    @Nullable
    private ClassModel read(@NotNull String className) {
        try (InputStream code = this.context.classLoader().getResourceAsStream(className + ".class")) {
            return code == null ? null : ClassFile.of().parse(code.readAllBytes());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Finds what the screen of a menu draws.
     *
     * @param menuClass the name of the menu's class
     * @param menu a menu to draw the screen of, or {@code null} if it can't be created. What depends on the menu is
     *     left out then
     * @return the background, or {@code null} if it couldn't be read
     */
    @Nullable
    public ScreenBackground background(@NotNull String menuClass, @Nullable AbstractContainerMenu menu) {
        String screen = this.screen(menuClass);
        if (screen == null) {
            this.logger.debug("Could not find the screen of {}", menuClass);
            return null;
        }

        try {
            return this.background(screen, this.create(screen, menu == null ? new ClientObject(Map.of()) : menu));
        } catch (RuntimeException | LinkageError e) {
            this.logger.debug("Could not find what {} draws", screen, e);
            return null;
        }
    }

    /**
     * Finds the screen of a menu, which can also be a screen for one of the menu's superclasses.
     */
    @Nullable
    private String screen(@NotNull String menu) {
        ClassModel code = this.read(menu.replace('.', '/'));
        while (code != null && !code.thisClass().asInternalName().startsWith(MINECRAFT)) {
            String screen = this.screens.get(code.thisClass().asSymbol());
            if (screen != null) {
                return screen;
            }
            code = code.superclass().map(superclass -> this.read(superclass.asInternalName())).orElse(null);
        }
        return null;
    }

    /**
     * Gets the fields that a screen has once it is opened, as if it filled the whole window.
     */
    @NotNull
    private ClientObject create(@NotNull String screen, @NotNull Object menu) {
        Object width = 176;
        Object height = 166;
        Summary constructor = this.vm.summarize(new Value.Constructed(screen, CONSTRUCTOR_ARGUMENTS));
        for (Summary.Invocation invocation : constructor.invocations()) {
            if (invocation.call() instanceof Value.InstanceCall(String owner, String name, Value.This _, List<Value> args)
                    && owner.replace('.', '/').equals(BASE_SCREEN) && name.equals(CONSTRUCTOR) && args.size() == 5) {
                width = this.evaluator.evaluate(args.get(3), menu);
                height = this.evaluator.evaluate(args.get(4), menu);
            }
        }

        Map<String, Object> fields = new HashMap<>(Map.of(
                "menu", menu, "leftPos", 0, "topPos", 0,
                "width", width, "height", height, "imageWidth", width, "imageHeight", height
        ));
        for (Summary.Assignment assignment : constructor.assignments()) {
            if (assignment.target() instanceof Value.This) {
                try {
                    fields.put(assignment.field(), this.evaluator.evaluate(assignment.value(), menu));
                } catch (RuntimeException | LinkageError e) {
                    this.logger.debug("Could not find the value of {} in {}", assignment.field(), screen);
                }
            }
        }
        return new ClientObject(fields);
    }

    @Nullable
    private ScreenBackground background(@NotNull String className, @NotNull ClientObject screen) {
        List<ScreenBackground.Image> images = new ArrayList<>();
        Summary drawn = this.vm.summarize(className, "extractBackground", null);
        for (Summary.Invocation invocation : drawn.invocations()) {
            if (!(invocation.call() instanceof Value.InstanceCall call) || !call.methodName().equals("blit") || call.args().size() < 10) {
                continue;
            }

            try {
                if (invocation.condition() == null || ValueEvaluator.number(this.evaluator.evaluate(invocation.condition(), screen)) != 0) {
                    images.add(this.image(call.args(), screen));
                }
            } catch (RuntimeException | LinkageError e) {
                // The first image is the background itself, the others are drawn on top of it
                if (images.isEmpty()) {
                    throw e;
                }
                this.logger.debug("Leaving out an image of {}: {}", className, call);
            }
        }
        return images.isEmpty() ? null : new ScreenBackground(size(screen, "imageWidth"), size(screen, "imageHeight"), images);
    }

    private static int size(@NotNull ClientObject screen, @NotNull String field) {
        return (int) ValueEvaluator.number(screen.fields().get(field));
    }

    /**
     * Reads the arguments of one of the {@code blit} methods of {@code GuiGraphicsExtractor}.
     */
    @NotNull
    private ScreenBackground.Image image(@NotNull List<Value> args, @NotNull ClientObject screen) {
        Identifier texture = (Identifier) this.evaluator.evaluate(args.get(1), screen);
        int[] numbers = args.subList(2, args.size()).stream()
                .mapToInt(arg -> (int) ValueEvaluator.number(this.evaluator.evaluate(arg, screen)))
                .toArray();
        // The longer methods also take the size of the part of the texture to draw
        boolean hasRegion = numbers.length >= 10;
        int textureSize = hasRegion ? 8 : 6;
        return new ScreenBackground.Image(
                Key.key(texture.getNamespace(), texture.getPath().replaceFirst("^textures/", "")),
                numbers[0], numbers[1], numbers[4], numbers[5], numbers[2], numbers[3],
                numbers[hasRegion ? 6 : 4], numbers[hasRegion ? 7 : 5], numbers[textureSize], numbers[textureSize + 1]
        );
    }
}
