package org.geysermc.hydraulic.testclient;

import io.netty.bootstrap.Bootstrap;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.nio.NioDatagramChannel;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.netty.channel.raknet.RakChannelFactory;
import org.cloudburstmc.netty.channel.raknet.config.RakChannelOption;
import org.cloudburstmc.protocol.bedrock.BedrockClientSession;
import org.cloudburstmc.protocol.bedrock.codec.BedrockCodec;
import org.cloudburstmc.protocol.bedrock.codec.v2259.Bedrock_v2259;
import org.cloudburstmc.protocol.bedrock.data.EncodingSettings;
import org.cloudburstmc.protocol.bedrock.data.auth.AuthType;
import org.cloudburstmc.protocol.bedrock.data.auth.CertificateChainPayload;
import org.cloudburstmc.protocol.bedrock.data.command.CommandOriginData;
import org.cloudburstmc.protocol.bedrock.data.command.CommandOriginType;
import org.cloudburstmc.protocol.bedrock.data.definitions.BlockDefinition;
import org.cloudburstmc.protocol.bedrock.data.definitions.ItemDefinition;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerId;
import org.cloudburstmc.protocol.bedrock.data.inventory.ItemData;
import org.cloudburstmc.protocol.bedrock.data.inventory.transaction.InventoryTransactionType;
import org.cloudburstmc.protocol.bedrock.data.inventory.transaction.ItemUseTransaction;
import org.cloudburstmc.protocol.bedrock.netty.initializer.BedrockClientInitializer;
import org.cloudburstmc.protocol.bedrock.packet.*;
import org.cloudburstmc.protocol.bedrock.util.EncryptionUtils;
import org.cloudburstmc.protocol.bedrock.util.JsonUtils;
import org.cloudburstmc.protocol.common.DefinitionRegistry;
import org.cloudburstmc.protocol.common.PacketSignal;
import org.cloudburstmc.protocol.common.SimpleDefinitionRegistry;
import org.jose4j.json.JsonUtil;
import org.jose4j.jws.JsonWebSignature;
import org.jose4j.jwx.HeaderParameterNames;
import org.jose4j.lang.JoseException;

import java.net.InetSocketAddress;
import java.security.KeyPair;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * A Bedrock client without a screen, for checking what a player on a modded server would receive.
 * Only works on servers that have {@code validate-bedrock-login} turned off.
 */
public final class BedrockTestClient implements AutoCloseable {
    private static final BedrockCodec CODEC = Bedrock_v2259.CODEC;
    private static final int RAKNET_VERSION = 11;
    private static final long TIMEOUT_MILLIS = 10_000;
    private static final int FACE_UP = 1;

    private final String name;
    private final KeyPair keys = EncryptionUtils.createKeyPair();
    private final EventLoopGroup group = new MultiThreadIoEventLoopGroup(1, NioIoHandler.newFactory());
    private final List<BedrockPacket> received = new ArrayList<>();

    private BedrockClientSession session;
    private volatile long runtimeEntityId;
    private volatile Vector3f eyePosition;
    private int selectedSlot;

    public BedrockTestClient(String name) {
        this.name = name;
    }

    /**
     * Joins a server and waits until the player has spawned.
     */
    public void join(InetSocketAddress address) throws InterruptedException {
        new Bootstrap()
                .group(this.group)
                .channelFactory(RakChannelFactory.client(NioDatagramChannel.class))
                .option(RakChannelOption.RAK_PROTOCOL_VERSION, RAKNET_VERSION)
                .handler(new BedrockClientInitializer() {
                    @Override
                    protected void initSession(BedrockClientSession session) {
                        BedrockTestClient.this.session = session;
                        session.setCodec(CODEC);
                        session.getPeer().getCodecHelper().setEncodingSettings(EncodingSettings.UNLIMITED);
                        session.setPacketHandler(new Handler());
                    }
                })
                .connect(address)
                .sync();

        RequestNetworkSettingsPacket request = new RequestNetworkSettingsPacket();
        request.setProtocolVersion(CODEC.getProtocolVersion());
        this.session.sendPacketImmediately(request);

        this.await(PlayStatusPacket.class, status -> status.getStatus() == PlayStatusPacket.Status.PLAYER_SPAWN);
    }

    public void send(BedrockPacket packet) {
        this.session.sendPacket(packet);
    }

    public void runCommand(String command) {
        CommandRequestPacket packet = new CommandRequestPacket();
        packet.setCommand(command);
        packet.setCommandOriginData(new CommandOriginData(CommandOriginType.PLAYER, UUID.randomUUID(), "", 0));
        this.send(packet);
    }

    /**
     * Gets the block the player is standing in.
     */
    public Vector3i blockPosition() {
        return this.eyePosition.toInt().down();
    }

    /**
     * Selects a slot of the hotbar.
     */
    public void selectSlot(int slot) {
        MobEquipmentPacket packet = new MobEquipmentPacket();
        packet.setRuntimeEntityId(this.runtimeEntityId);
        packet.setItem(ItemData.AIR);
        packet.setInventorySlot(slot);
        packet.setHotbarSlot(slot);
        packet.setContainerId(ContainerId.INVENTORY);
        this.send(packet);
        this.selectedSlot = slot;
    }

    /**
     * Clicks the top of a block.
     *
     * @param block the position of the block
     * @param item the item in the player's hand
     */
    public void useItemOn(Vector3i block, ItemData item) {
        InventoryTransactionPacket packet = new InventoryTransactionPacket();
        packet.setTransactionType(InventoryTransactionType.ITEM_USE);
        packet.setTriggerType(ItemUseTransaction.TriggerType.PLAYER_INPUT);
        packet.setClientInteractPrediction(ItemUseTransaction.PredictedResult.SUCCESS);
        packet.setBlockPosition(block);
        packet.setBlockFace(FACE_UP);
        packet.setBlockDefinition(() -> 0);
        packet.setHotbarSlot(this.selectedSlot);
        packet.setItemInHand(item);
        packet.setPlayerPosition(this.eyePosition);
        packet.setClickPosition(Vector3f.from(0.5f, 1, 0.5f));
        this.send(packet);
    }

    /**
     * Forgets the packets of a type received so far, so {@link #await} only sees new ones.
     */
    public void forget(Class<? extends BedrockPacket> type) {
        synchronized (this.received) {
            this.received.removeIf(type::isInstance);
        }
    }

    /**
     * Waits until the server has sent a packet.
     *
     * @return the last matching packet
     * @throws IllegalStateException if it doesn't come in time
     */
    public <T extends BedrockPacket> T await(Class<T> type, Predicate<T> matches) throws InterruptedException {
        long deadline = System.currentTimeMillis() + TIMEOUT_MILLIS;
        synchronized (this.received) {
            while (System.currentTimeMillis() < deadline) {
                for (BedrockPacket packet : this.received.reversed()) {
                    if (type.isInstance(packet) && matches.test(type.cast(packet))) {
                        return type.cast(packet);
                    }
                    if (packet instanceof DisconnectPacket disconnect) {
                        throw new IllegalStateException("Disconnected: " + disconnect.getKickMessage());
                    }
                }
                this.received.wait(100);
            }
        }
        throw new IllegalStateException("No matching " + type.getSimpleName() + " in time, the last packets were " + this.lastPackets());
    }

    private List<String> lastPackets() {
        synchronized (this.received) {
            return this.received.reversed().stream().map(packet -> packet.getClass().getSimpleName()).distinct().limit(10).toList();
        }
    }

    @Override
    public void close() {
        if (this.session != null) {
            this.session.disconnect();
        }
        this.group.shutdownGracefully();
    }

    private String sign(String json) throws JoseException {
        JsonWebSignature signature = new JsonWebSignature();
        signature.setAlgorithmHeaderValue(EncryptionUtils.ALGORITHM_TYPE);
        signature.setHeader(HeaderParameterNames.X509_URL, this.publicKey());
        signature.setKey(this.keys.getPrivate());
        signature.setPayload(json);
        return signature.getCompactSerialization();
    }

    private String publicKey() {
        return Base64.getEncoder().encodeToString(this.keys.getPublic().getEncoded());
    }

    private LoginPacket login() throws JoseException {
        String identity = JsonUtil.toJson(Map.of(
                "identityPublicKey", this.publicKey(),
                "extraData", Map.of("displayName", this.name, "identity", UUID.randomUUID().toString(), "XUID", "")
        ));

        byte[] skin = new byte[64 * 64 * 4];
        String clientData = JsonUtil.toJson(Map.ofEntries(
                Map.entry("GameVersion", CODEC.getMinecraftVersion()),
                Map.entry("ServerAddress", "127.0.0.1:19132"),
                Map.entry("ThirdPartyName", this.name),
                Map.entry("LanguageCode", "en_US"),
                Map.entry("SkinId", "test"),
                Map.entry("SkinData", Base64.getEncoder().encodeToString(skin)),
                Map.entry("SkinImageWidth", 64),
                Map.entry("SkinImageHeight", 64),
                Map.entry("SkinResourcePatch", Base64.getEncoder().encodeToString("{\"geometry\":{\"default\":\"geometry.humanoid.custom\"}}".getBytes())),
                Map.entry("SkinGeometryData", ""),
                Map.entry("CapeId", ""),
                Map.entry("CapeData", ""),
                Map.entry("DeviceId", "test"),
                Map.entry("DeviceModel", "test"),
                Map.entry("DeviceOS", 7),
                Map.entry("UIProfile", 0),
                Map.entry("CurrentInputMode", 1),
                Map.entry("DefaultInputMode", 1)
        ));

        LoginPacket packet = new LoginPacket();
        packet.setProtocolVersion(CODEC.getProtocolVersion());
        packet.setAuthPayload(new CertificateChainPayload(List.of(this.sign(identity)), AuthType.SELF_SIGNED));
        packet.setClientJwt(this.sign(clientData));
        return packet;
    }

    /**
     * Answers what the server needs an answer to, and keeps every packet for {@link #await}.
     */
    private final class Handler implements BedrockPacketHandler {

        @Override
        public PacketSignal handlePacket(BedrockPacket packet) {
            try {
                this.answer(packet);
            } catch (Exception e) {
                e.printStackTrace();
            }

            synchronized (received) {
                received.add(packet);
                received.notifyAll();
            }
            return PacketSignal.HANDLED;
        }

        private void answer(BedrockPacket packet) throws Exception {
            switch (packet) {
                case NetworkSettingsPacket settings -> {
                    session.setCompression(settings.getCompressionAlgorithm());
                    session.sendPacketImmediately(login());
                }
                case ServerToClientHandshakePacket handshake -> {
                    JsonWebSignature signature = new JsonWebSignature();
                    signature.setCompactSerialization(handshake.getJwt());
                    byte[] salt = Base64.getDecoder().decode(JsonUtils.childAsType(JsonUtil.parseJson(signature.getUnverifiedPayload()), "salt", String.class));
                    session.enableEncryption(EncryptionUtils.getSecretKey(
                            keys.getPrivate(), EncryptionUtils.parseKey(signature.getHeader(HeaderParameterNames.X509_URL)), salt));
                    session.sendPacketImmediately(new ClientToServerHandshakePacket());
                }
                // Claiming to have every pack saves downloading them
                case ResourcePacksInfoPacket ignored -> this.answerPacks(ResourcePackClientResponsePacket.Status.HAVE_ALL_PACKS);
                case ResourcePackStackPacket ignored -> this.answerPacks(ResourcePackClientResponsePacket.Status.COMPLETED);
                case StartGamePacket start -> {
                    session.getPeer().getCodecHelper().setBlockDefinitions(new AnyBlock());

                    RequestChunkRadiusPacket radius = new RequestChunkRadiusPacket();
                    radius.setRadius(2);
                    radius.setMaxRadius(2);
                    session.sendPacket(radius);
                    runtimeEntityId = start.getRuntimeEntityId();
                }
                case MovePlayerPacket move when move.getRuntimeEntityId() == runtimeEntityId -> eyePosition = move.getPosition();
                case PlayStatusPacket status when status.getStatus() == PlayStatusPacket.Status.PLAYER_SPAWN -> {
                    SetLocalPlayerAsInitializedPacket initialized = new SetLocalPlayerAsInitializedPacket();
                    initialized.setRuntimeEntityId(runtimeEntityId);
                    session.sendPacket(initialized);
                }
                // The server sends no chunks or entities to dead players
                case UpdateAttributesPacket update when update.getRuntimeEntityId() == runtimeEntityId && this.isDead(update) -> {
                    RespawnPacket respawn = new RespawnPacket();
                    respawn.setRuntimeEntityId(runtimeEntityId);
                    respawn.setPosition(Vector3f.ZERO);
                    respawn.setState(RespawnPacket.State.CLIENT_READY);
                    session.sendPacket(respawn);
                }
                case ItemComponentPacket items -> session.getPeer().getCodecHelper().setItemDefinitions(
                        SimpleDefinitionRegistry.<ItemDefinition>builder().addAll(items.getItems()).build());
                case NetworkStackLatencyPacket latency when latency.isFromServer() -> {
                    NetworkStackLatencyPacket answer = new NetworkStackLatencyPacket();
                    answer.setTimestamp(latency.getTimestamp());
                    session.sendPacket(answer);
                }
                case ContainerClosePacket close when close.isServerInitiated() -> {
                    ContainerClosePacket answer = new ContainerClosePacket();
                    answer.setId(close.getId());
                    answer.setType(close.getType());
                    session.sendPacket(answer);
                }
                default -> {
                }
            }
        }

        private boolean isDead(UpdateAttributesPacket update) {
            return update.getAttributes().stream().anyMatch(attribute -> attribute.getName().equals("minecraft:health") && attribute.getValue() <= 0);
        }

        private void answerPacks(ResourcePackClientResponsePacket.Status status) {
            ResourcePackClientResponsePacket response = new ResourcePackClientResponsePacket();
            response.setStatus(status);
            session.sendPacketImmediately(response);
        }
    }

    /**
     * Accepts every block, as the client never looks at one.
     */
    private static final class AnyBlock implements DefinitionRegistry<BlockDefinition> {
        @Override
        public BlockDefinition getDefinition(int runtimeId) {
            return () -> runtimeId;
        }

        @Override
        public boolean isRegistered(BlockDefinition definition) {
            return true;
        }
    }
}
