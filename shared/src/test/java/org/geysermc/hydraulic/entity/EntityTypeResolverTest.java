package org.geysermc.hydraulic.entity;

import org.geysermc.conduit.Value;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class EntityTypeResolverTest {
    private static final String FACTORY = "()Lnet/minecraft/world/entity/EntityType$EntityFactory;";
    private static final String CREATE = "(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)";

    @Test
    void constructorsCreateTheirOwnClass() {
        assertEquals("example.Moose", EntityTypeResolver.entityClass(builder(FACTORY, "example/Moose", "<init>", CREATE + "V")));
    }

    @Test
    void lambdasCreateWhatTheyReturn() {
        assertEquals("example.Raft", EntityTypeResolver.entityClass(builder(FACTORY, "example/ModEntities", "lambda$raft$0", CREATE + "Lexample/Raft;")));
    }

    @Test
    void otherLambdasAreNotFactories() {
        assertNull(EntityTypeResolver.entityClass(builder("()Ljava/util/function/Supplier;", "example/ModItems", "lambda$raft$0", "()Lnet/minecraft/world/item/Item;")));
    }

    private static Value builder(String descriptor, String owner, String method, String implDescriptor) {
        Value.Lambda factory = new Value.Lambda("create", descriptor, owner, method, implDescriptor, true, List.of());
        return new Value.StaticCall("net/minecraft/world/entity/EntityType$Builder", "of", List.of(factory));
    }
}
