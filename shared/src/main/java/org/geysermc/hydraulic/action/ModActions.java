package org.geysermc.hydraulic.action;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import io.netty.buffer.Unpooled;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import org.geysermc.cumulus.form.SimpleForm;
import org.geysermc.event.subscribe.Subscribe;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.geyser.api.event.bedrock.ClientEmoteEvent;
import org.geysermc.hydraulic.Constants;
import org.geysermc.hydraulic.HydraulicImpl;
import org.geysermc.hydraulic.compat.ActionCompat;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Lets Bedrock players use what is bound to a key on Java, by choosing it from a list.
 * <p>
 * Mods tell the server about a key press with a payload of their own. The ones without any content always mean the
 * same, so they can be sent for the player. The others need an {@link ActionCompat} to say what to send.
 */
public class ModActions {
    private final HydraulicImpl hydraulic;
    private List<ModAction> actions;

    public ModActions(@NotNull HydraulicImpl hydraulic) {
        this.hydraulic = hydraulic;
    }

    /**
     * Shows the list to players who emote while sneaking, as every device has a button for it.
     */
    @Subscribe
    public void onEmote(ClientEmoteEvent event) {
        ServerPlayer player = this.hydraulic.server().getPlayerList().getPlayer(event.connection().playerUuid());
        if (player != null && player.isShiftKeyDown() && !this.actions().isEmpty()) {
            event.setCancelled(true);
            this.show(player);
        }
    }

    /**
     * Adds a command that shows the list.
     *
     * @param dispatcher the server's commands
     */
    public void registerCommand(@NotNull CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal(Constants.MOD_ID).then(Commands.literal("actions")
                .requires(source -> source.isPlayer() && GeyserApi.api().isBedrockPlayer(source.getPlayer().getUUID()))
                .executes(context -> {
                    this.show(context.getSource().getPlayerOrException());
                    return Command.SINGLE_SUCCESS;
                })));
    }

    private void show(@NotNull ServerPlayer player) {
        SimpleForm.Builder form = SimpleForm.builder().title("Mod actions");
        for (ModAction action : this.actions()) {
            form.button(action.name() + "\n" + action.mod());
        }
        form.validResultHandler(response -> {
            ModAction action = this.actions().get(response.clickedButtonId());
            this.hydraulic.server().execute(() -> player.connection.handleCustomPayload(new ServerboundCustomPayloadPacket(action.payload())));
        });
        GeyserApi.api().sendForm(player.getUUID(), form);
    }

    @NotNull
    private synchronized List<ModAction> actions() {
        if (this.actions == null) {
            this.actions = this.find();
        }
        return this.actions;
    }

    @NotNull
    private List<ModAction> find() {
        Map<Identifier, StreamCodec<? super RegistryFriendlyByteBuf, ? extends CustomPacketPayload>> payloads = this.hydraulic.serverboundPayloads();

        List<ModAction> found = new ArrayList<>();
        for (ModInfo mod : this.hydraulic.mods()) {
            List<ActionCompat> described = this.hydraulic.compat().actions(mod.id());
            if (described.isEmpty()) {
                described = payloads.keySet().stream()
                        .filter(id -> id.getNamespace().equals(mod.namespace()))
                        .map(id -> new ActionCompat(readableName(id), id, new byte[0]))
                        .toList();
            }

            for (ActionCompat action : described) {
                CustomPacketPayload payload = this.read(payloads.get(action.payload()), action.data());
                if (payload != null) {
                    found.add(new ModAction(mod.name(), action.name(), payload));
                }
            }
        }
        found.sort(Comparator.comparing(ModAction::mod).thenComparing(ModAction::name));
        return found;
    }

    /**
     * Reads a payload the way it would be if the player's game had sent it.
     *
     * @return the payload, or {@code null} if it needs other content than this
     */
    @Nullable
    private CustomPacketPayload read(@Nullable StreamCodec<? super RegistryFriendlyByteBuf, ? extends CustomPacketPayload> codec, byte @NotNull [] data) {
        if (codec == null) {
            return null;
        }

        try {
            return codec.decode(new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(data), this.hydraulic.server().registryAccess()));
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * Turns {@code open_backpack} into {@code Open backpack}.
     */
    @NotNull
    private static String readableName(@NotNull Identifier id) {
        String path = id.getPath();
        return Character.toUpperCase(path.charAt(0)) + path.substring(1).replaceAll("[_/.-]", " ");
    }
}
