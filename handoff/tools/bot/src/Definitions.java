import org.cloudburstmc.protocol.bedrock.data.definitions.*;
import org.cloudburstmc.protocol.common.*;

class Definitions {
    record Block(int getRuntimeId) implements BlockDefinition { }
    static class Blocks implements DefinitionRegistry<BlockDefinition> {
        public BlockDefinition getDefinition(int id) { return new Block(id); }
        public boolean isRegistered(BlockDefinition definition) { return true; }
    }
    static class Items implements DefinitionRegistry<ItemDefinition> {
        public ItemDefinition getDefinition(int id) { return new SimpleItemDefinition("item:" + id, id, false); }
        public boolean isRegistered(ItemDefinition definition) { return true; }
        public ItemDefinition getDefinition(String name) { return new SimpleItemDefinition(name, 0, false); }
    }
}
