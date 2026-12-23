package org.geysermc.hydraulic.menu;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Items;
import org.geysermc.hydraulic.compat.MenuCompat;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.CodeElement;
import java.lang.classfile.CodeModel;
import java.lang.classfile.Instruction;
import java.lang.classfile.MethodModel;
import java.lang.classfile.Opcode;
import java.lang.classfile.instruction.BranchInstruction;
import java.lang.classfile.instruction.ConstantInstruction;
import java.lang.classfile.instruction.LoadInstruction;
import java.lang.classfile.instruction.LookupSwitchInstruction;
import java.lang.classfile.instruction.SwitchCase;
import java.lang.classfile.instruction.TableSwitchInstruction;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Finds the buttons of a menu.
 * <p>
 * Only the Java screen knows which buttons it draws, but the menu's {@code clickMenuButton} has to tell them
 * apart, so the IDs it compares against are read from its code.
 */
final class MenuButtons {
    private static final Logger LOGGER = LoggerFactory.getLogger(MenuButtons.class);

    private static final String METHOD = "clickMenuButton";
    /** The local variable holding the button, after {@code this} and the player. */
    private static final int BUTTON_VARIABLE = 2;

    private static final Map<Class<?>, SortedSet<Integer>> CACHE = new ConcurrentHashMap<>();

    private MenuButtons() {
    }

    /**
     * Gets the buttons a menu reacts to.
     *
     * @param menu the menu
     * @return its buttons, ordered by their IDs
     */
    @NotNull
    static List<MenuCompat.Button> of(@NotNull AbstractContainerMenu menu) {
        return CACHE.computeIfAbsent(menu.getClass(), MenuButtons::findIds).stream()
                .map(id -> new MenuCompat.Button(id, "Button " + (id + 1), Items.STONE_BUTTON))
                .toList();
    }

    @NotNull
    private static SortedSet<Integer> findIds(@NotNull Class<?> menuClass) {
        for (Class<?> type = menuClass; type != AbstractContainerMenu.class; type = type.getSuperclass()) {
            try (InputStream input = type.getResourceAsStream("/" + type.getName().replace('.', '/') + ".class")) {
                if (input == null) {
                    continue;
                }

                for (MethodModel method : ClassFile.of().parse(input.readAllBytes()).methods()) {
                    if (method.methodName().equalsString(METHOD) && method.code().isPresent()) {
                        return comparedValues(method.code().get());
                    }
                }
            } catch (IOException e) {
                LOGGER.warn("Could not read the buttons of {}", type.getName(), e);
            }
        }
        return new TreeSet<>();
    }

    @NotNull
    private static SortedSet<Integer> comparedValues(@NotNull CodeModel code) {
        SortedSet<Integer> values = new TreeSet<>();
        List<CodeElement> instructions = code.elementStream().filter(Instruction.class::isInstance).toList();
        for (int i = 0; i + 2 < instructions.size(); i++) {
            if (!(instructions.get(i) instanceof LoadInstruction load) || load.slot() != BUTTON_VARIABLE) {
                continue;
            }

            CodeElement next = instructions.get(i + 1);
            CodeElement afterNext = instructions.get(i + 2);
            switch (next) {
                case TableSwitchInstruction table -> addCases(values, table.cases());
                case LookupSwitchInstruction lookup -> addCases(values, lookup.cases());
                // Comparing to 0 has instructions of its own
                case BranchInstruction branch when branch.opcode() == Opcode.IFEQ || branch.opcode() == Opcode.IFNE -> values.add(0);
                case ConstantInstruction constant when constant.constantValue() instanceof Integer value && isEqualityCheck(afterNext) -> values.add(value);
                default -> {
                }
            }
        }
        return values;
    }

    private static boolean isEqualityCheck(@NotNull CodeElement instruction) {
        return instruction instanceof BranchInstruction branch
                && (branch.opcode() == Opcode.IF_ICMPEQ || branch.opcode() == Opcode.IF_ICMPNE);
    }

    private static void addCases(@NotNull SortedSet<Integer> values, @NotNull List<SwitchCase> cases) {
        cases.forEach(switchCase -> values.add(switchCase.caseValue()));
    }
}
