package org.geysermc.hydraulic.block;

import org.cloudburstmc.nbt.NBTOutputStream;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.nbt.NbtUtils;
import org.cloudburstmc.protocol.bedrock.data.BlockPropertyData;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.zip.DeflaterOutputStream;

/**
 * The definitions of all blocks. Players get them in a single packet when they join, so they have to fit in it.
 */
public final class BlockDefinitions {
    private static final Logger LOGGER = LoggerFactory.getLogger(BlockDefinitions.class);
    // Geyser can split a packet into 2048 parts of up to 1400 bytes. This leaves some space for the rest of the packet
    private static final int MAX_SIZE = 2_700_000;
    private static final int MODS_IN_WARNING = 5;

    /**
     * Puts blocks with the same permutations next to each other, which halves the size of the compressed packet.
     *
     * @param blocks the blocks
     * @return the sorted blocks
     */
    @NotNull
    public static List<BlockPropertyData> sort(@NotNull List<BlockPropertyData> blocks) {
        Map<BlockPropertyData, String> conditions = blocks.stream()
                .collect(Collectors.toMap(block -> block, BlockDefinitions::conditions, (a, b) -> a));
        return blocks.stream()
                .sorted(Comparator.<BlockPropertyData, String>comparing(conditions::get).thenComparing(BlockPropertyData::getName))
                .toList();
    }

    private static String conditions(BlockPropertyData block) {
        return block.getProperties().getList("permutations", NbtType.COMPOUND).stream()
                .map(permutation -> permutation.getString("condition"))
                .collect(Collectors.joining());
    }

    /**
     * Tells the server's owner if there are so many blocks that Bedrock players can't join.
     *
     * @param blocks the sorted blocks
     */
    public static void checkSize(@NotNull List<BlockPropertyData> blocks) {
        int size = compressedSize(blocks);
        LOGGER.debug("The definitions of {} blocks take {} KB", blocks.size(), size / 1000);
        if (size <= MAX_SIZE) {
            return;
        }

        Map<String, List<BlockPropertyData>> mods = blocks.stream()
                .collect(Collectors.groupingBy(block -> block.getName().substring(0, block.getName().indexOf(':'))));
        String largest = mods.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> compressedSize(entry.getValue())))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(MODS_IN_WARNING)
                .map(entry -> entry.getKey() + " (" + entry.getValue() / 1000 + " KB)")
                .collect(Collectors.joining(", "));
        LOGGER.warn("Bedrock players can't join, as the definitions of {} blocks take {} KB and only {} KB fit. Most of it is from {}",
                blocks.size(), size / 1000, MAX_SIZE / 1000, largest);
    }

    static int compressedSize(@NotNull List<BlockPropertyData> blocks) {
        ByteArrayOutputStream compressed = new ByteArrayOutputStream();
        try (NBTOutputStream output = NbtUtils.createNetworkWriter(new DeflaterOutputStream(compressed))) {
            for (BlockPropertyData block : blocks) {
                output.writeTag(block.getProperties());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return compressed.size();
    }
}
