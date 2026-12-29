package org.geysermc.hydraulic.entity.runtime;

import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import org.geysermc.hydraulic.mixin.minecraft.SynchedEntityDataAccessor;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.MetadataTypes;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Turns the values entities sync into the ones Geyser knows. They are numbered in the order an entity's classes define
 * them, so a mod that adds some to one of vanilla's classes moves those of every class that extends it.
 */
public final class SyncedValues {
    private static final String VANILLA_PACKAGE = "net.minecraft.";
    private static final String ACCESSOR = Type.getDescriptor(EntityDataAccessor.class);

    private static final ClassValue<Integer> DEFINED = new ClassValue<>() {
        @Override
        protected Integer computeValue(Class<?> entityClass) {
            return entityClass.getName().startsWith(VANILLA_PACKAGE) ? countAccessors(entityClass) : 0;
        }
    };

    private SyncedValues() {
    }

    /**
     * Gets how many values an entity of a class syncs without any mods.
     *
     * @param entityClass the class
     * @return the number of values
     */
    public static int count(@NotNull Class<?> entityClass) {
        int count = 0;
        for (Class<?> defining = entityClass; defining != null; defining = defining.getSuperclass()) {
            count += DEFINED.get(defining);
        }

        return count;
    }

    /**
     * Leaves out the values Geyser can't read, and numbers the others the way vanilla does.
     *
     * @param packet the values that are sent
     * @param entity the entity they are of, or null if it isn't known
     * @return the values to send to Geyser
     */
    @NotNull
    public static ClientboundSetEntityDataPacket forGeyser(@NotNull ClientboundSetEntityDataPacket packet, @Nullable Entity entity) {
        List<SynchedEntityData.DataValue<?>> values = new ArrayList<>();
        for (SynchedEntityData.DataValue<?> value : packet.packedItems()) {
            int id = entity == null ? value.id() : vanillaId(entity.getClass(), value.id());
            if (id >= 0 && EntityDataSerializers.getSerializedId(value.serializer()) < MetadataTypes.size()) {
                values.add(id == value.id() ? value : withId(value, id));
            }
        }

        return new ClientboundSetEntityDataPacket(packet.id(), values);
    }

    @NotNull
    private static <T> SynchedEntityData.DataValue<T> withId(@NotNull SynchedEntityData.DataValue<T> value, int id) {
        return new SynchedEntityData.DataValue<>(id, value.serializer(), value.value());
    }

    private static int vanillaId(@NotNull Class<?> entityClass, int id) {
        Class<?> defining = entityClass;
        while (id < firstId(defining)) {
            defining = defining.getSuperclass();
        }

        // What a mod adds to a class comes after what the class defines itself
        int offset = id - firstId(defining);
        int defined = DEFINED.get(defining);
        return offset < defined ? count(defining) - defined + offset : -1;
    }

    private static int firstId(@NotNull Class<?> entityClass) {
        return entityClass == Entity.class ? 0 : SynchedEntityDataAccessor.hydraulic$idRegistry().getCount(entityClass.getSuperclass());
    }

    // The loaded class also has the fields that mods added to it
    private static int countAccessors(@NotNull Class<?> entityClass) {
        int[] count = new int[1];
        try (InputStream stream = entityClass.getResourceAsStream("/" + Type.getInternalName(entityClass) + ".class")) {
            if (stream == null) {
                return 0;
            }

            new ClassReader(stream).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
                    if (descriptor.equals(ACCESSOR)) {
                        count[0]++;
                    }
                    return null;
                }
            }, ClassReader.SKIP_CODE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        return count[0];
    }
}
