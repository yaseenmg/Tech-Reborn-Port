/*
 * This file is part of RebornCore, licensed under the MIT License (MIT).
 */
package reborncore.common.network;

import io.netty.buffer.Unpooled;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import reborncore.common.util.IdentifierUtil;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Forge-native packet transport for RebornCore and TechReborn.
 *
 * The public IdentifiedPacket abstraction and the payload codecs remain stable,
 * while Fabric's per-identifier networking API is replaced by one Forge
 * SimpleChannel carrying an identifier plus the original packet payload.
 */
public final class NetworkManager {
    private static final String PROTOCOL_VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            IdentifierUtil.of("reborncore", "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static final Map<Identifier, ServerPacketHandler> SERVER_HANDLERS = new ConcurrentHashMap<>();
    private static final Map<Identifier, Consumer<PacketByteBuf>> CLIENT_HANDLERS = new ConcurrentHashMap<>();

    static {
        CHANNEL.registerMessage(0, ForgePayload.class, ForgePayload::encode, ForgePayload::decode,
                NetworkManager::handlePayload);
    }

    private NetworkManager() {
    }

    public static IdentifiedPacket createServerBoundPacket(Identifier identifier, Consumer<ExtendedPacketBuffer> writer) {
        PacketByteBuf buffer = new PacketByteBuf(Unpooled.buffer());
        writer.accept(new ExtendedPacketBuffer(buffer));
        return new IdentifiedPacket(identifier, buffer);
    }

    public static IdentifiedPacket createClientBoundPacket(Identifier identifier, Consumer<ExtendedPacketBuffer> writer) {
        PacketByteBuf buffer = new PacketByteBuf(Unpooled.buffer());
        writer.accept(new ExtendedPacketBuffer(buffer));
        return new IdentifiedPacket(identifier, buffer);
    }

    public static <T> IdentifiedPacket createClientBoundPacket(Identifier identifier,
                                                                 com.mojang.serialization.Codec<T> codec, T value) {
        return createClientBoundPacket(identifier, buffer -> buffer.writeCodec(codec, value));
    }

    public static void registerServerBoundHandler(Identifier identifier, ServerPacketHandler handler) {
        ServerPacketHandler previous = SERVER_HANDLERS.putIfAbsent(identifier, handler);
        if (previous != null) {
            throw new IllegalStateException("Duplicate server packet handler for " + identifier);
        }
    }

    /** Called by the client source set so this common class never links client-only classes. */
    public static void registerClientBoundHandler(Identifier identifier, Consumer<PacketByteBuf> handler) {
        Consumer<PacketByteBuf> previous = CLIENT_HANDLERS.putIfAbsent(identifier, handler);
        if (previous != null) {
            throw new IllegalStateException("Duplicate client packet handler for " + identifier);
        }
    }

    public static void sendToAll(IdentifiedPacket packet, MinecraftServer server) {
        CHANNEL.send(PacketDistributor.ALL.noArg(), payload(packet));
    }

    public static void sendToPlayer(IdentifiedPacket packet, ServerPlayerEntity player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), payload(packet));
    }

    public static void sendToWorld(IdentifiedPacket packet, ServerWorld world) {
        // Iterating players avoids dimension-key mapping differences between Yarn and Mojmap.
        for (ServerPlayerEntity player : world.getPlayers()) {
            sendToPlayer(packet, player);
        }
    }

    public static void sendToTracking(IdentifiedPacket packet, BlockEntity blockEntity) {
        if (!(blockEntity.getWorld() instanceof ServerWorld world)) {
            return;
        }
        CHANNEL.send(PacketDistributor.TRACKING_CHUNK.with(() -> (net.minecraft.world.chunk.WorldChunk) world.getChunk(blockEntity.getPos())), payload(packet));
    }

    public static void send(IdentifiedPacket packet, Collection<ServerPlayerEntity> players) {
        ForgePayload payload = payload(packet);
        for (ServerPlayerEntity player : players) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), payload);
        }
    }

    public static void sendTo(IdentifiedPacket packet, Consumer<IdentifiedPacket> sender) {
        sender.accept(packet);
    }

    public static void sendToServer(IdentifiedPacket packet) {
        CHANNEL.sendToServer(payload(packet));
    }

    private static ForgePayload payload(IdentifiedPacket packet) {
        PacketByteBuf source = packet.packetByteBuf();
        byte[] bytes = new byte[source.readableBytes()];
        source.getBytes(source.readerIndex(), bytes);
        return new ForgePayload(packet.channel(), bytes);
    }

    private static void handlePayload(ForgePayload payload, java.util.function.Supplier<net.minecraftforge.network.NetworkEvent.Context> contextSupplier) {
        net.minecraftforge.network.NetworkEvent.Context context = contextSupplier.get();
        if (context.getDirection() == NetworkDirection.PLAY_TO_SERVER) {
            ServerPlayerEntity player = context.getSender();
            if (player == null || player.getServer() == null) {
                context.setPacketHandled(true);
                return;
            }
            ServerPacketHandler handler = SERVER_HANDLERS.get(payload.channel());
            if (handler != null) {
                // Forge receives SimpleChannel packets on the network thread.
                // Upstream Fabric receivers ran on the game thread, and these
                // handlers mutate worlds, inventories and block entities. Keep
                // that contract by scheduling the complete handler on the
                // logical server thread before touching game state.
                context.enqueueWork(() -> {
                    PacketByteBuf buffer = new PacketByteBuf(Unpooled.wrappedBuffer(payload.bytes()));
                    handler.handle(player.getServer(), player, player.networkHandler, buffer,
                            response -> sendToPlayer(response, player));
                });
            }
        } else if (context.getDirection() == NetworkDirection.PLAY_TO_CLIENT) {
            Consumer<PacketByteBuf> handler = CLIENT_HANDLERS.get(payload.channel());
            if (handler != null) {
                context.enqueueWork(() -> handler.accept(new PacketByteBuf(Unpooled.wrappedBuffer(payload.bytes()))));
            }
        }
        context.setPacketHandled(true);
    }

    public record ForgePayload(Identifier channel, byte[] bytes) {
        private static void encode(ForgePayload payload, PacketByteBuf buffer) {
            buffer.writeIdentifier(payload.channel());
            buffer.writeByteArray(payload.bytes());
        }

        private static ForgePayload decode(PacketByteBuf buffer) {
            return new ForgePayload(buffer.readIdentifier(), buffer.readByteArray());
        }
    }

    @FunctionalInterface
    public interface ServerPacketHandler {
        void handle(MinecraftServer server, ServerPlayerEntity player,
                    net.minecraft.server.network.ServerPlayNetworkHandler handler,
                    PacketByteBuf buffer, Consumer<IdentifiedPacket> responseSender);
    }
}
