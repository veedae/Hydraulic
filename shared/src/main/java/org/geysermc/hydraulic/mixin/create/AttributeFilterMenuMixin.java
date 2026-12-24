package org.geysermc.hydraulic.mixin.create;

import com.mojang.serialization.DynamicOps;
import io.netty.buffer.Unpooled;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.geysermc.hydraulic.api.Setting;
import org.geysermc.hydraulic.api.SettingsMenu;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * What the items of an attribute filter have in common.
 */
@Pseudo
@Mixin(targets = "com.zurrtum.create.content.logistics.filter.AttributeFilterMenu", remap = false)
public abstract class AttributeFilterMenuMixin implements SettingsMenu {
    @Unique
    private static final Identifier MODE = Identifier.fromNamespaceAndPath("create", "attribute_filter_whitelist_mode");
    // The slot for an item to choose attributes of, after those of the inventory
    @Unique
    private static final int REFERENCE_SLOT = 36;
    // The options of Create's packet that add an attribute or its opposite, after those for the mode
    @Unique
    private static final int ADD_OPTION = 6;
    @Unique
    private static final int ADD_OPPOSITE_OPTION = 7;

    @Shadow
    public List<?> selectedAttributes;

    @Shadow
    protected abstract void saveData(ItemStack filter);

    @Override
    @NotNull
    public List<Setting> settings(@NotNull ServerPlayer player) {
        List<Component> modes = Stream.of("allow_list_disjunctive", "allow_list_conjunctive", "deny_list")
                .<Component>map(mode -> Component.translatable("create.gui.attribute_filter." + mode))
                .toList();
        List<Setting> settings = new ArrayList<>();
        settings.add(Setting.choice(Component.literal("List"), modes, this.hydraulic$mode(), mode -> hydraulic$configure(player, mode, new CompoundTag())));

        if (!this.selectedAttributes.isEmpty()) {
            List<Component> selected = new ArrayList<>(List.of(Component.literal("Keep all")));
            this.selectedAttributes.forEach(attribute -> selected.add(Component.literal("Remove: ").append(hydraulic$name(player, attribute))));
            settings.add(Setting.choice(
                    Component.translatable("create.gui.attribute_filter.selected_attributes"), selected, 0, index -> this.selectedAttributes.remove(index - 1)
            ));
        }

        ItemStack reference = ((AbstractContainerMenu) (Object) this).getSlot(REFERENCE_SLOT).getItem();
        if (!reference.isEmpty()) {
            List<ItemAttributeInvoker> attributes = ItemAttributeInvoker.hydraulic$getAllAttributes(reference, player.level());
            settings.add(hydraulic$add(player, "add_attribute", ADD_OPTION, attributes));
            settings.add(hydraulic$add(player, "add_inverted_attribute", ADD_OPPOSITE_OPTION, attributes));
        }
        return settings;
    }

    @Unique
    private int hydraulic$mode() {
        ItemStack saved = new ItemStack(Items.PAPER);
        this.saveData(saved);
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.getValue(MODE);
        return saved.get(type) instanceof Enum<?> mode ? mode.ordinal() : 0;
    }

    @Unique
    private static Component hydraulic$name(ServerPlayer player, Object selected) {
        DynamicOps<Tag> ops = player.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        CompoundTag saved = (CompoundTag) ItemAttributeEntryAccessor.hydraulic$getCodec().encodeStart(ops, selected).getOrThrow();
        return ItemAttributeInvoker.hydraulic$getCodec().parse(ops, saved.get("attribute")).getOrThrow()
                .hydraulic$format(saved.getBooleanOr("inverted", false));
    }

    @Unique
    private static Setting hydraulic$add(ServerPlayer player, String name, int option, List<ItemAttributeInvoker> attributes) {
        List<Component> names = new ArrayList<>(List.of(CommonComponents.OPTION_OFF));
        attributes.forEach(attribute -> names.add(attribute.hydraulic$format(option == ADD_OPPOSITE_OPTION)));
        return Setting.choice(Component.translatable("create.gui.attribute_filter." + name), names, 0, index -> {
            DynamicOps<Tag> ops = player.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            CompoundTag data = new CompoundTag();
            data.put("attribute", ItemAttributeInvoker.hydraulic$getCodec().encodeStart(ops, attributes.get(index - 1)).getOrThrow());
            hydraulic$configure(player, option, data);
        });
    }

    @Unique
    private static void hydraulic$configure(ServerPlayer player, int option, CompoundTag data) {
        RegistryFriendlyByteBuf packet = new RegistryFriendlyByteBuf(Unpooled.buffer(), player.registryAccess());
        packet.writeVarInt(option);
        packet.writeBoolean(true);
        packet.writeNbt(data);
        FilterScreenPacketAccessor.hydraulic$getCodec().decode(packet).handle(player.connection);
    }
}
