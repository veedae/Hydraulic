package audit;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.geysermc.geyser.api.block.custom.*;
import org.geysermc.geyser.api.block.custom.component.*;
import org.geysermc.geyser.api.block.custom.nonvanilla.JavaBlockState;
import org.geysermc.geyser.registry.BlockRegistries;

import java.io.Writer;
import java.nio.file.*;
import java.util.*;

/** Dumps the blocks Geyser registered, next to the states Minecraft has. */
public class AuditMod {
    static void start() {
        Thread thread = new Thread(() -> {
            try {
                Path trigger = Path.of("AUDIT");
                while (!Files.exists(trigger)) Thread.sleep(500);
                Files.delete(trigger);
                dump();
                System.out.println("AUDIT dumped");
            } catch (Throwable t) {
                System.out.println("AUDIT failed");
                t.printStackTrace();
            }
        }, "audit");
        thread.setDaemon(true);
        thread.start();
    }

    private static void dump() throws Exception {
        Map<String, Object> root = new LinkedHashMap<>();
        Map<String, Object> blocks = new LinkedHashMap<>();
        for (CustomBlockData data : BlockRegistries.CUSTOM_BLOCKS.get()) {
            Map<String, Object> block = new LinkedHashMap<>();
            Map<String, Object> properties = new LinkedHashMap<>();
            data.properties().forEach((name, property) -> properties.put(name, property.values()));
            block.put("properties", properties);
            block.put("components", components(data.components()));
            List<Object> permutations = new ArrayList<>();
            for (CustomBlockPermutation permutation : data.permutations()) permutations.add(List.of(permutation.condition(), components(permutation.components())));
            block.put("permutations", permutations);
            blocks.put(data.identifier(), block);
        }
        root.put("blocks", blocks);
        root.put("network", network());

        Map<Integer, Object> overrides = new HashMap<>();
        for (Map.Entry<JavaBlockState, CustomBlockState> entry : BlockRegistries.NON_VANILLA_BLOCK_STATE_OVERRIDES.get().entrySet()) {
            Map<String, Object> state = new LinkedHashMap<>();
            state.put("block", entry.getValue().block().identifier());
            state.put("properties", entry.getValue().properties());
            state.put("collision", entry.getKey().collision().length);
            overrides.put(entry.getKey().javaId(), state);
        }
        Map<String, Object> states = new LinkedHashMap<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals("minecraft")) continue;
            for (BlockState java : block.getStateDefinition().getPossibleStates()) {
                Map<String, Object> state = new LinkedHashMap<>();
                state.put("bedrock", overrides.get(Block.getId(java)));
                state.put("shape", java.getRenderShape().name());
                state.put("default", java == block.defaultBlockState());
                state.put("class", block.getClass().getSimpleName());
                state.put("light", java.getLightEmission());
                state.put("entity", java.hasBlockEntity());
                try {
                    state.put("outline", boxes(java.getShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO)));
                    state.put("collision", boxes(java.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO)));
                } catch (Throwable ignored) { }
                states.put(BlockStateParser.serialize(java), state);
            }
        }
        root.put("states", states);
        root.put("items", items());
        Map<String, Object> order = new LinkedHashMap<>();
        for (var registry : BuiltInRegistries.REGISTRY) {
            java.util.List<String> keys = new java.util.ArrayList<>();
            for (int i = 0; i < registry.size(); i++) keys.add(String.valueOf(key(registry, i)));
            order.put(registry.key().identifier().toString(), keys);
        }
        root.put("order", order);
        root.put("entities", entities());
        Gson gson = new GsonBuilder().disableHtmlEscaping().create();
        try (Writer writer = Files.newBufferedWriter(Path.of("audit.json"))) { gson.toJson(root, writer); }
    }

    /** How much block data a player is sent when joining, in bytes of network NBT. */
    private static Map<String, Object> network() throws Exception {
        var versions = BlockRegistries.BLOCKS.get();
        var mappings = versions.values().stream().skip(versions.size() - 1).findFirst().orElseThrow();
        Map<String, long[]> parts = new TreeMap<>();
        long[] total = new long[1];
        long[] deflated = new long[1];
        var counter = new java.util.zip.DeflaterOutputStream(new java.io.OutputStream() {
            public void write(int b) { deflated[0]++; }
            public void write(byte[] b, int o, int l) { deflated[0] += l; }
        }, new java.util.zip.Deflater(6), 65536);
        Map<String, Long> perBlock = new HashMap<>();
        for (var data : mappings.getBlockProperties()) {
            var bytes = new java.io.ByteArrayOutputStream();
            write(new java.io.DataOutputStream(bytes), data.getProperties(), "", parts);
            total[0] += bytes.size(); perBlock.put(data.getName(), (long) bytes.size());
            bytes.writeTo(counter);
        }
        counter.finish();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("versions", versions.size()); out.put("bytes", total[0]); out.put("deflated", deflated[0]);
        Map<String, Object> by = new LinkedHashMap<>();
        parts.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue()[0], a.getValue()[0])).limit(14).forEach(e -> by.put(e.getKey(), e.getValue()));
        out.put("parts", by);
        Map<String, Object> largest = new LinkedHashMap<>();
        perBlock.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue(), a.getValue())).limit(12).forEach(e -> largest.put(e.getKey(), e.getValue()));
        out.put("largest", largest);
        System.out.println("AUDIT network " + new Gson().toJson(out));
        return out;
    }

    private static void write(java.io.DataOutputStream out, Object value, String key, Map<String, long[]> parts) throws Exception {
        int before = out.size();
        switch (value) {
            case Map<?, ?> map -> {
                for (var entry : map.entrySet()) {
                    String name = String.valueOf(entry.getKey());
                    out.writeByte(1); out.writeByte(name.length()); out.writeBytes(name);
                    write(out, entry.getValue(), name, parts);
                }
                out.writeByte(0);
            }
            case List<?> list -> { out.writeByte(1); out.writeByte(list.size()); for (Object child : list) write(out, child, "", parts); }
            case Float f -> out.writeFloat(f);
            case Integer i -> { int z = (i << 1) ^ (i >> 31); do { out.writeByte(z); z >>>= 7; } while (z != 0); }
            case Byte b -> out.writeByte(b);
            case Boolean b -> out.writeByte(1);
            default -> { String text = String.valueOf(value); out.writeByte(text.length()); out.writeBytes(text); }
        }
        if (key.startsWith("minecraft:") || key.equals("condition")) { long[] n = parts.computeIfAbsent(key, k -> new long[2]); n[0] += out.size() - before; n[1]++; }
    }

    private static Map<String, Object> entities() {
        Map<String, Object> entities = new LinkedHashMap<>();
        for (var type : BuiltInRegistries.ENTITY_TYPE) {
            var id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (id.getNamespace().equals("minecraft")) continue;
            Map<String, Object> entity = new LinkedHashMap<>();
            entity.put("category", type.getCategory().getName());
            entity.put("width", type.getWidth());
            entity.put("height", type.getHeight());
            var definition = org.geysermc.geyser.registry.Registries.BEDROCK_ENTITY_DEFINITIONS.get(org.geysermc.geyser.api.util.Identifier.of(id.toString()));
            entity.put("bedrock", definition != null);
            entities.put(id.toString(), entity);
        }
        return entities;
    }

    private static Map<String, Object> items() {
        Map<String, Object> bedrock = new HashMap<>();
        var mappings = org.geysermc.geyser.registry.Registries.ITEMS.get().values().stream().skip(org.geysermc.geyser.registry.Registries.ITEMS.get().size() - 1).findFirst().orElseThrow();
        for (var definition : mappings.getItemDefinitions().values()) {
            if (definition != null && definition.getComponentData() != null) bedrock.put(definition.getIdentifier(), nbt(definition.getComponentData()));
        }
        Map<String, Object> items = new LinkedHashMap<>();
        for (net.minecraft.world.item.Item java : BuiltInRegistries.ITEM) {
            var id = BuiltInRegistries.ITEM.getKey(java);
            if (id.getNamespace().equals("minecraft")) continue;
            Map<String, Object> item = new LinkedHashMap<>();
            var model = java.components().get(net.minecraft.core.component.DataComponents.ITEM_MODEL);
            item.put("model", model == null ? null : model.toString());
            item.put("class", java.getClass().getSimpleName());
            if (java instanceof net.minecraft.world.item.BlockItem block) item.put("block", BuiltInRegistries.BLOCK.getKey(block.getBlock()).toString());
            List<String> components = new ArrayList<>();
            java.components().keySet().forEach(type -> components.add(String.valueOf(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type))));
            item.put("components", components);
            item.put("bedrock", bedrock.get(id.toString()));
            items.put(id.toString(), item);
        }
        return items;
    }

    private static Object nbt(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            map.forEach((k, v) -> out.put(String.valueOf(k), nbt(v)));
            return out;
        }
        if (value instanceof List<?> list) return list.stream().map(AuditMod::nbt).toList();
        return value;
    }

    private static List<double[]> boxes(VoxelShape shape) {
        return shape.toAabbs().stream().map(b -> new double[] { b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ }).toList();
    }

    private static Map<String, Object> components(CustomBlockComponents c) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (c.geometry() != null) {
            Map<String, Object> geometry = new LinkedHashMap<>();
            geometry.put("id", c.geometry().identifier());
            if (c.geometry().culling() != null) geometry.put("culling", c.geometry().culling());
            if (c.geometry().boneVisibility() != null && !c.geometry().boneVisibility().isEmpty()) geometry.put("bones", c.geometry().boneVisibility());
            out.put("geometry", geometry);
        }
        if (c.transformation() != null) out.put("rotation", new int[] { c.transformation().rx(), c.transformation().ry(), c.transformation().rz() });
        if (!c.materialInstances().isEmpty()) {
            Map<String, Object> materials = new LinkedHashMap<>();
            c.materialInstances().forEach((slot, m) -> materials.put(slot, Arrays.asList(m.texture(), m.renderMethod(), m.tintMethod(), m.faceDimming(), m.ambientOcclusionExponent(), m.textureVariation())));
            out.put("materials", materials);
        }
        if (c.selectionBox() != null) out.put("selection", box(c.selectionBox()));
        if (!c.collisionBoxes().isEmpty()) out.put("collision", c.collisionBoxes().stream().map(AuditMod::box).toList());
        if (c.lightEmission() != null) out.put("light", c.lightEmission());
        if (c.lightDampening() != null) out.put("dampening", c.lightDampening());
        return out;
    }

    private static float[] box(BoxComponent b) {
        return new float[] { b.originX(), b.originY(), b.originZ(), b.sizeX(), b.sizeY(), b.sizeZ() };
    }

    private static <T> Object key(net.minecraft.core.Registry<T> registry, int id) {
        T value = registry.byId(id);
        return value == null ? null : registry.getKey(value);
    }
}
