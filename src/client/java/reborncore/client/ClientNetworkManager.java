/*
 * This file is part of RebornCore, licensed under the MIT License (MIT).
 */
package reborncore.client;

import com.mojang.serialization.Codec;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;
import reborncore.common.network.ExtendedPacketBuffer;
import reborncore.common.network.IdentifiedPacket;
import reborncore.common.network.NetworkManager;

import java.util.function.Consumer;

/** Client-side registration facade backed by RebornCore's Forge SimpleChannel. */
public final class ClientNetworkManager {
    private ClientNetworkManager() {
    }

    public static void registerClientBoundHandler(Identifier identifier, ClientPacketHandler handler) {
        NetworkManager.registerClientBoundHandler(identifier, buffer -> handler.receive(
                MinecraftClient.getInstance(), MinecraftClient.getInstance().getNetworkHandler(), buffer));
    }

    public static <T> void registerClientBoundHandler(Identifier identifier, Codec<T> codec, Consumer<T> consumer) {
        registerClientBoundHandler(identifier, (client, handler, buffer) -> {
            T value = new ExtendedPacketBuffer(buffer).readCodec(codec);
            consumer.accept(value);
        });
    }

    public static void sendToServer(IdentifiedPacket packet) {
        NetworkManager.sendToServer(packet);
    }

    @FunctionalInterface
    public interface ClientPacketHandler {
        void receive(MinecraftClient client, ClientPlayNetworkHandler handler, PacketByteBuf buffer);
    }
}
