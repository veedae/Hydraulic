import io.netty.bootstrap.Bootstrap;
import io.netty.channel.Channel;
import io.netty.channel.nio.NioEventLoopGroup;
import org.cloudburstmc.math.vector.*;
import org.cloudburstmc.netty.channel.nethernet.*;
import org.cloudburstmc.netty.channel.nethernet.config.*;
import org.cloudburstmc.netty.channel.nethernet.signaling.*;
import org.cloudburstmc.netty.util.nethernet.OperatorIdentity;
import org.cloudburstmc.protocol.bedrock.netty.BedrockBatchWrapper;
import org.cloudburstmc.protocol.bedrock.netty.codec.compression.*;
import org.cloudburstmc.protocol.bedrock.netty.codec.packet.*;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToMessageCodec;
import org.cloudburstmc.protocol.bedrock.*;
import org.cloudburstmc.protocol.bedrock.codec.BedrockCodec;
import org.cloudburstmc.protocol.bedrock.codec.v2259.Bedrock_v2259;
import org.cloudburstmc.protocol.bedrock.data.*;
import org.cloudburstmc.protocol.bedrock.data.auth.*;
import org.cloudburstmc.protocol.bedrock.netty.initializer.BedrockClientInitializer;
import org.cloudburstmc.protocol.bedrock.packet.*;
import org.cloudburstmc.protocol.bedrock.util.EncryptionUtils;
import org.cloudburstmc.protocol.common.PacketSignal;
import org.jose4j.json.JsonUtil;
import org.jose4j.jws.JsonWebSignature;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.security.KeyPair;
import java.util.*;
import java.util.concurrent.*;

/** A headless Bedrock client that joins a local test server and writes down what it is sent. Bot <port> <log file> <control file> */
public class Bot {
    static final BedrockCodec CODEC = Bedrock_v2259.CODEC;
    static PrintWriter log;
    static BedrockClientSession session;
    static final KeyPair KEYS = EncryptionUtils.createKeyPair();
    static volatile Vector3f position = Vector3f.ZERO;
    static volatile Vector2f motion = Vector2f.ZERO;
    static volatile boolean spawned;
    static long runtimeId, tick;
    static final Map<String, Integer> counts = new TreeMap<>();
    static final Map<Long, String> entities = new ConcurrentHashMap<>();

    static synchronized void log(String what, Object data) { log.println(System.currentTimeMillis() % 10000000 + " " + what + " " + compact(String.valueOf(data))); log.flush(); }

    /** Leaves out the flags that are off and the values nobody set. */
    static String compact(String text) { return text.replaceAll("[A-Z_0-9]+=false(, )?", "").replaceAll("[a-zA-Z]+=(null|\\[\\]|\\{\\}|0|0\\.0|\\(0\\.0, 0\\.0, 0\\.0\\))(, |(?=\\)))", "").replaceAll("\\s*\\n\\s*", " "); }

    static String jwt(Map<String, Object> claims) throws Exception {
        String key = Base64.getEncoder().encodeToString(KEYS.getPublic().getEncoded());
        JsonWebSignature jws = new JsonWebSignature();
        jws.setAlgorithmHeaderValue("ES384"); jws.setHeader("x5u", key); jws.setKey(KEYS.getPrivate());
        jws.setPayload(JsonUtil.toJson(claims));
        return jws.getCompactSerialization();
    }

    static LoginPacket login() throws Exception {
        String key = Base64.getEncoder().encodeToString(KEYS.getPublic().getEncoded());
        String name = "BedrockBot"; long now = System.currentTimeMillis() / 1000;
        Map<String, Object> claims = new HashMap<>(Map.of("nbf", now - 60, "exp", now + 86400, "iat", now, "iss", "self", "certificateAuthority", true, "identityPublicKey", key,
            "extraData", new HashMap<>(Map.of("displayName", name, "identity", UUID.nameUUIDFromBytes(name.getBytes()).toString(), "XUID", "2535400000000000", "titleId", "896928775"))));
        byte[] skin = new byte[64 * 64 * 4]; Arrays.fill(skin, (byte) 255);
        Map<String, Object> data = new HashMap<>();
        String[] strings = {"CapeData", "", "CapeId", "", "CapeOnClassicSkin", null, "DeviceModel", "test", "DeviceId", UUID.randomUUID().toString(), "GameVersion", "26.70", "LanguageCode", "en_US",
            "PlatformOfflineId", "", "PlatformOnlineId", "", "PlayFabId", "0", "SelfSignedId", UUID.randomUUID().toString(), "ServerAddress", "127.0.0.1:19132", "SkinAnimationData", "",
            "SkinColor", "#0", "SkinGeometryDataEngineVersion", "", "SkinId", "test.skin", "ThirdPartyName", name, "ArmSize", "wide"};
        for (int i = 0; i < strings.length; i += 2) if (strings[i + 1] != null) data.put(strings[i], strings[i + 1]);
        data.put("SkinData", Base64.getEncoder().encodeToString(skin)); data.put("SkinImageWidth", 64); data.put("SkinImageHeight", 64); data.put("CapeImageWidth", 0); data.put("CapeImageHeight", 0);
        data.put("SkinResourcePatch", Base64.getEncoder().encodeToString("{\"geometry\":{\"default\":\"geometry.humanoid.custom\"}}".getBytes())); data.put("SkinGeometryData", Base64.getEncoder().encodeToString("{}".getBytes()));
        data.put("AnimatedImageData", List.of()); data.put("PersonaPieces", List.of()); data.put("PieceTintColors", List.of());
        data.put("ClientRandomId", 1234567L); data.put("CurrentInputMode", 1); data.put("DefaultInputMode", 1); data.put("DeviceOS", 7); data.put("GuiScale", 0); data.put("UIProfile", 0);
        data.put("PersonaSkin", false); data.put("PremiumSkin", false); data.put("CapeOnClassicSkin", false); data.put("ThirdPartyNameOnly", false); data.put("TrustedSkin", true); data.put("OverrideSkin", true);
        data.put("CompatibleWithClientSideChunkGen", false); data.put("MaxViewDistance", 8); data.put("MemoryTier", 2); data.put("PlatformType", 0); data.put("IsEditorMode", false); data.put("GraphicsMode", 1);
        LoginPacket packet = new LoginPacket();
        packet.setProtocolVersion(CODEC.getProtocolVersion());
        packet.setAuthPayload(new CertificateChainPayload(List.of(jwt(claims)), AuthType.SELF_SIGNED));
        packet.setClientJwt(jwt(data));
        return packet;
    }

    /** One message is one batch, as in Geyser's NetherNetFrameCodec. */
    static class Frames extends MessageToMessageCodec<ByteBuf, BedrockBatchWrapper> {
        protected void encode(ChannelHandlerContext ctx, BedrockBatchWrapper msg, List<Object> out) { out.add(msg.getCompressed().retainedSlice()); }
        protected void decode(ChannelHandlerContext ctx, ByteBuf msg, List<Object> out) { if (msg.isReadable()) out.add(BedrockBatchWrapper.newInstance(msg.readRetainedSlice(msg.readableBytes()), null)); }
    }

    static class Handler implements BedrockPacketHandler {
        public PacketSignal handlePacket(BedrockPacket packet) {
            String name = packet.getClass().getSimpleName();
            synchronized (counts) { counts.merge(name, 1, Integer::sum); }
            try {
                on(packet, name);
            } catch (Throwable e) { e.printStackTrace(); log("ERROR", name + " " + e); }
            return PacketSignal.HANDLED;
        }

        public void onDisconnect(CharSequence reason) { log("DISCONNECT", reason); System.exit(2); }
    }

    static void on(BedrockPacket packet, String name) throws Exception {
        switch (packet) {
            case NetworkSettingsPacket settings -> { session.setCompression(settings.getCompressionAlgorithm()); session.sendPacketImmediately(login()); }
            case ServerToClientHandshakePacket handshake -> {
                JsonWebSignature jws = new JsonWebSignature(); jws.setCompactSerialization(handshake.getJwt());
                var serverKey = EncryptionUtils.parseKey(jws.getHeader("x5u"));
                byte[] salt = Base64.getDecoder().decode((String) JsonUtil.parseJson(jws.getUnverifiedPayload()).get("salt"));
                session.enableEncryption(EncryptionUtils.getSecretKey(KEYS.getPrivate(), serverKey, salt));
                session.sendPacketImmediately(new ClientToServerHandshakePacket());
            }
            case ResourcePacksInfoPacket info -> { log("PACKS", info.getResourcePackInfos().size()); info.getResourcePackInfos().forEach(p -> log("PACK", p.getPackId() + " " + p.getSubPackName() + " " + p.getPackSize())); respond(ResourcePackClientResponsePacket.Status.HAVE_ALL_PACKS); }
            case ResourcePackStackPacket stack -> { log("STACK", stack.getResourcePacks().size() + " experiments " + stack.getExperiments()); respond(ResourcePackClientResponsePacket.Status.COMPLETED); }
            case StartGamePacket start -> {
                runtimeId = start.getRuntimeEntityId(); position = start.getPlayerPosition();
                sizes(start.getBlockProperties());
                log("STARTGAME", "blocks " + start.getBlockProperties().size() + " experiments " + start.getExperiments() + " position " + position);
                try (PrintWriter w = new PrintWriter(logPath + ".blocks")) { start.getBlockProperties().forEach(b -> w.println(b.getName() + " " + b.getProperties())); }
                RequestChunkRadiusPacket radius = new RequestChunkRadiusPacket(); radius.setRadius(4); radius.setMaxRadius(4); session.sendPacket(radius);
            }
            case ItemComponentPacket items -> { try (PrintWriter w = new PrintWriter(logPath + ".items")) { items.getItems().forEach(w::println); } log("ITEMS", items.getItems().size()); }
            case AvailableEntityIdentifiersPacket ids -> { try (PrintWriter w = new PrintWriter(logPath + ".identifiers")) { w.println(ids.getIdentifiers()); } }
            case SyncEntityPropertyPacket properties -> { try (PrintWriter w = new PrintWriter(new FileWriter(logPath + ".properties", true))) { w.println(properties.getData()); } }
            case PlayStatusPacket status -> {
                log("STATUS", status.getStatus());
                if (status.getStatus() == PlayStatusPacket.Status.PLAYER_SPAWN) {
                    SetLocalPlayerAsInitializedPacket ready = new SetLocalPlayerAsInitializedPacket(); ready.setRuntimeEntityId(runtimeId); session.sendPacket(ready); spawned = true;
                }
            }
            case MovePlayerPacket move -> { if (move.getRuntimeEntityId() == runtimeId) { position = move.getPosition(); log(name, packet); } }
            case AddEntityPacket add -> { entities.put(add.getRuntimeEntityId(), add.getIdentifier()); log("ADD", add); }
            case SetEntityDataPacket data -> log(data.getRuntimeEntityId() == runtimeId ? "DATA player" : "DATA " + entities.get(data.getRuntimeEntityId()), data);
            case SetEntityLinkPacket link -> log("LINK", link);
            case MoveEntityAbsolutePacket move -> log("MOVE " + entities.get(move.getRuntimeEntityId()), move);
            case MoveEntityDeltaPacket move -> log("DELTA " + entities.get(move.getRuntimeEntityId()), move);
            case SpawnParticleEffectPacket particle -> log("PARTICLE " + particle.getIdentifier(), particle.getPosition() + " " + particle.getMolangVariablesJson().orElse(""));
            case NetworkStackLatencyPacket latency -> { NetworkStackLatencyPacket back = new NetworkStackLatencyPacket(); back.setTimestamp(latency.getTimestamp()); back.setFromServer(false); session.sendPacket(back); }
            case ContainerOpenPacket open -> { container = open.getId(); shown = true; log("OPEN", open); }
            case ContainerClosePacket close -> { log("CLOSE", close); if (shown && close.isServerInitiated()) { shown = false; close(true); } }
            case ModalFormRequestPacket form -> log("FORM", form.getFormData());
            case ItemStackResponsePacket response -> log("RESPONSE", response);
            case BlockEntityDataPacket data -> log("BLOCKENTITY", data);
            case TextPacket text -> log("TEXT", text.getMessage());
            case DisconnectPacket disconnect -> { log("KICK", disconnect.getKickMessage() + " " + disconnect.getReason()); System.exit(3); }
            case UpdateBlockPacket block -> log("BLOCK", block);
            case InventoryContentPacket content -> { if (content.getContainerId() == 0 && !content.getContents().isEmpty()) held = content.getContents().get(0); log("INVENTORY", String.valueOf(content).replaceAll("ItemData\\([^)]*definition=null[^)]*\\)", "_")); }
            case InventorySlotPacket slot -> { if (slot.getContainerId() == 0 && slot.getSlot() == 0) held = slot.getItem(); log("SLOT", slot); }
            default -> { }
        }
    }

    static byte container; static int request = -1;

    static volatile org.cloudburstmc.protocol.bedrock.data.inventory.ItemData held = org.cloudburstmc.protocol.bedrock.data.inventory.ItemData.AIR;
    static void use(int x, int y, int z) { use(0, x, y, z); }
    static void use(int action, int x, int y, int z) {
        InventoryTransactionPacket use = new InventoryTransactionPacket(); use.setTransactionType(org.cloudburstmc.protocol.bedrock.data.inventory.transaction.InventoryTransactionType.ITEM_USE);
        use.setActionType(action); use.setBlockPosition(Vector3i.from(x, y, z)); use.setBlockFace(1); use.setHotbarSlot(0); use.setItemInHand(held);
        use.setPlayerPosition(position); use.setHeadPosition(position); use.setClickPosition(Vector3f.from(0.5, 1, 0.5)); use.setBlockDefinition(new Definitions.Blocks().getDefinition(0));
        use.setTriggerType(org.cloudburstmc.protocol.bedrock.data.inventory.transaction.ItemUseTransaction.TriggerType.PLAYER_INPUT); use.setClientInteractPrediction(org.cloudburstmc.protocol.bedrock.data.inventory.transaction.ItemUseTransaction.PredictedResult.SUCCESS);
        use.setHand(org.cloudburstmc.protocol.bedrock.data.inventory.HandSlot.values()[0]);
        session.sendPacket(use);
    }

    static org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.ItemStackRequestSlotData slot(String type, String slot) {
        var container = org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType.valueOf(type);
        return new org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.ItemStackRequestSlotData(container, Integer.parseInt(slot), -1, new org.cloudburstmc.protocol.bedrock.data.inventory.FullContainerName(container, null));
    }

    // Moves items like a player clicking a slot, then another
    static void move(String[] w) {
        int count = Integer.parseInt(w[5]);
        var take = new org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.TakeAction(count, slot(w[1], w[2]), slot("CURSOR", "0"));
        var place = new org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.PlaceAction(count, slot("CURSOR", "0"), slot(w[3], w[4]));
        for (var action : List.of(take, place)) {
            ItemStackRequestPacket packet = new ItemStackRequestPacket();
            packet.getRequests().add(new org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.ItemStackRequest(request -= 2, new org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.ItemStackRequestAction[] {action}, new String[0]));
            session.sendPacket(packet);
        }
    }

    static void respond(ResourcePackClientResponsePacket.Status status) {
        ResourcePackClientResponsePacket response = new ResourcePackClientResponsePacket(); response.setStatus(status); session.sendPacketImmediately(response);
    }

    static void tick() {
        if (!spawned) return;
        PlayerAuthInputPacket input = new PlayerAuthInputPacket();
        input.setPosition(position); input.setRotation(Vector3f.ZERO); input.setMotion(motion); input.setRawMoveVector(motion); input.setAnalogMoveVector(motion);
        input.setInputMode(InputMode.MOUSE); input.setPlayMode(ClientPlayMode.NORMAL); input.setInputInteractionModel(InputInteractionModel.CROSSHAIR);
        input.setInteractRotation(Vector2f.ZERO); input.setCameraOrientation(Vector3f.UNIT_Z); input.setDelta(Vector3f.ZERO); input.setTick(tick++);
        if (motion.getY() > 0) input.getInputData().add(PlayerAuthInputData.UP);
        session.sendPacket(input);
    }

    static String logPath;

    public static void main(String[] args) throws Exception {
        logPath = args[1]; log = new PrintWriter(new FileWriter(logPath)); Path control = Path.of(args[2]);
        for (String s : new String[] {".properties"}) Files.deleteIfExists(Path.of(logPath + s));
        OperatorIdentity identity = new OperatorIdentity(KEYS.getPrivate(), KEYS.getPublic(), null, "self").forPlayer("2535400000000000", "BedrockBot");
        Channel channel = new Bootstrap().channelFactory(NetherNetChannelFactory.client(new NetherNetHTTPClientSignaling(HttpSignalingSettings.DEFAULT.withScheme(HttpSignalingSettings.Scheme.HTTP))))
            .group(new NioEventLoopGroup()).option(NetherChannelOption.NETHER_CLIENT_IDENTITY, identity)
            .handler(new BedrockClientInitializer() {
                protected void preInitChannel(Channel channel) {
                    channel.attr(PacketDirection.ATTRIBUTE).set(PacketDirection.SERVER_BOUND);
                    channel.pipeline().addLast("frame", new Frames());
                    channel.pipeline().addLast(CompressionCodec.NAME, new CompressionCodec(new SimpleCompressionStrategy(new NoopCompression()), false));
                }
                protected void initPacketCodec(Channel channel) { channel.pipeline().addLast(BedrockPacketCodec.NAME, new BedrockPacketCodec_v3()); }
                protected BedrockPeer createPeer(Channel channel) {
                    return new BedrockPeer(channel, this::createSession) { public int getRakVersion() { return 11; } };
                }
                protected void initSession(BedrockClientSession s) {
                    session = s; s.setCodec(CODEC); s.setPacketHandler(new Handler());
                    s.getPeer().getCodecHelper().setEncodingSettings(org.cloudburstmc.protocol.bedrock.data.EncodingSettings.UNLIMITED); s.getPeer().getCodecHelper().setBlockDefinitions(new Definitions.Blocks()); s.getPeer().getCodecHelper().setItemDefinitions(new Definitions.Items());
                }
            }).connect(new InetSocketAddress("127.0.0.1", Integer.parseInt(args[0]))).sync().channel();
        RequestNetworkSettingsPacket request = new RequestNetworkSettingsPacket(); request.setProtocolVersion(CODEC.getProtocolVersion());
        channel.eventLoop().execute(() -> session.sendPacketImmediately(request));
        ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
        timer.scheduleAtFixedRate(() -> { try { tick(); } catch (Throwable e) { e.printStackTrace(); } }, 50, 50, TimeUnit.MILLISECONDS);
        long start = System.currentTimeMillis();
        while (System.currentTimeMillis() - start < 1800_000) {
            Thread.sleep(200);
            if (!Files.exists(control)) continue;
            String line = Files.readString(control).trim(); Files.delete(control);
            log("CONTROL", line);
            String[] words = line.split(" ");
            switch (words[0]) {
                case "motion" -> motion = Vector2f.from(Float.parseFloat(words[1]), Float.parseFloat(words[2]));
                case "use" -> use(Integer.parseInt(words[1]), Integer.parseInt(words[2]), Integer.parseInt(words[3]));
                case "useair" -> use(1, 0, 0, 0);
                case "move" -> move(words);
                case "close" -> { shown = false; close(false); }
                case "counts" -> { synchronized (counts) { log("COUNTS", counts); } }
                case "quit" -> { session.disconnect(); Thread.sleep(300); System.exit(0); }
                default -> log("ERROR", "unknown control");
            }
        }
    }

    private static boolean shown;

    private static void close(boolean confirm) {
        ContainerClosePacket close = new ContainerClosePacket();
        close.setId(container);
        close.setServerInitiated(confirm);
        close.setType(org.cloudburstmc.protocol.bedrock.data.inventory.ContainerType.NONE);
        session.sendPacket(close);
    }

    static int nbt(Object v) throws Exception {
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        org.cloudburstmc.nbt.NbtUtils.createNetworkWriter(o).writeTag(v); return o.size();
    }
    // Which parts of the block definitions take how many bytes
    static void sizes(java.util.List<org.cloudburstmc.protocol.bedrock.data.BlockPropertyData> blocks) {
        try {
            java.util.Map<String, long[]> by = new java.util.TreeMap<>(); long total = 0, perms = 0; java.util.List<String> big = new java.util.ArrayList<>();
            for (var b : blocks) {
                int n = nbt(b.getProperties()); total += n; big.add(String.format("%09d %s", n, b.getName()));
                var list = b.getProperties().getList("permutations", org.cloudburstmc.nbt.NbtType.COMPOUND); perms += list.size();
                for (var p : list) { var c = p.getCompound("components"); by.computeIfAbsent("condition", k -> new long[2])[0] += p.getString("condition").length();
                    for (var e : c.entrySet()) { long[] l = by.computeIfAbsent(e.getKey(), k -> new long[2]); l[0] += nbt(e.getValue() instanceof org.cloudburstmc.nbt.NbtMap ? e.getValue() : org.cloudburstmc.nbt.NbtMap.builder().putString("v", String.valueOf(e.getValue())).build()); l[1]++; } }
            }
            java.util.Map<String, long[]> red = new java.util.TreeMap<>(), base = new java.util.TreeMap<>(); long allSame = 0;
            for (var b : blocks) { var bc = b.getProperties().getCompound("components");
                for (var e : bc.entrySet()) { long[] l = base.computeIfAbsent(e.getKey(), k -> new long[2]); l[0] += e.getValue() instanceof org.cloudburstmc.nbt.NbtMap ? nbt(e.getValue()) : 8; l[1]++; }
                for (var e : b.getProperties().entrySet()) if (!e.getKey().equals("components") && !e.getKey().equals("permutations")) { long[] l = base.computeIfAbsent("top:" + e.getKey(), k -> new long[2]); l[0] += String.valueOf(e.getValue()).length(); l[1]++; }
                java.util.Map<String, java.util.Set<Object>> vals = new java.util.HashMap<>(); var list = b.getProperties().getList("permutations", org.cloudburstmc.nbt.NbtType.COMPOUND);
                for (var p : list) for (var e : p.getCompound("components").entrySet()) { vals.computeIfAbsent(e.getKey(), k -> new java.util.HashSet<>()).add(e.getValue()); if (e.getValue().equals(bc.get(e.getKey()))) { long[] l = red.computeIfAbsent("REDUND same as base " + e.getKey(), k -> new long[2]); l[0] += nbt(e.getValue()); l[1]++; } }
                for (var e : vals.entrySet()) { long[] l = red.computeIfAbsent("REDUND distinct " + e.getKey(), k -> new long[2]); l[0] += e.getValue().size(); if (e.getValue().size() == 1) l[1]++; }
            }
            red.forEach((k, v) -> log("SIZES", k + " " + v[0] + " / " + v[1])); base.forEach((k, v) -> log("SIZES", "base " + k + " " + v[0] + " in " + v[1]));
            log("SIZES", "blocks " + blocks.size() + " bytes " + total + " permutations " + perms);
            by.entrySet().stream().sorted((x, y) -> Long.compare(y.getValue()[0], x.getValue()[0])).forEach(e -> log("SIZES", e.getKey() + " " + e.getValue()[0] + " in " + e.getValue()[1]));
            big.sort(java.util.Comparator.reverseOrder()); for (int i = 0; i < Math.min(12, big.size()); i++) log("SIZES", big.get(i));
        } catch (Exception e) { log("SIZES", e.toString()); }
    }
}
