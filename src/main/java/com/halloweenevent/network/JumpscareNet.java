package com.halloweenevent.network;

import com.halloweenevent.HalloweenEventMod;
import com.halloweenevent.JumpscareClient;
import com.halloweenevent.jumpscare.ImageManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

public class JumpscareNet {

    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(ResourceLocation.fromNamespaceAndPath(HalloweenEventMod.MODID, "jumpscare"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    public static void register() {
        int i = 0;
        CHANNEL.registerMessage(i++, ManifestPacket.class, ManifestPacket::encode, ManifestPacket::decode, ManifestPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(i++, RequestPacket.class, RequestPacket::encode, RequestPacket::decode, RequestPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(i++, ChunkPacket.class, ChunkPacket::encode, ChunkPacket::decode, ChunkPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(i++, ShowPacket.class, ShowPacket::encode, ShowPacket::decode, ShowPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public record ManifestPacket(List<Entry> entries) {
        public record Entry(String id, String hash) {}

        public static void encode(ManifestPacket m, FriendlyByteBuf b) {
            b.writeCollection(m.entries, (buf, e) -> {
                buf.writeUtf(e.id());
                buf.writeUtf(e.hash());
            });
        }

        public static ManifestPacket decode(FriendlyByteBuf b) {
            return new ManifestPacket(b.readList(buf -> new Entry(buf.readUtf(), buf.readUtf())));
        }

        public static void handle(ManifestPacket m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> JumpscareClient.onManifest(m)));
            ctx.get().setPacketHandled(true);
        }
    }

    public record RequestPacket(List<String> ids) {
        public static void encode(RequestPacket m, FriendlyByteBuf b) {
            b.writeCollection(m.ids, FriendlyByteBuf::writeUtf);
        }

        public static RequestPacket decode(FriendlyByteBuf b) {
            return new RequestPacket(b.readList(FriendlyByteBuf::readUtf));
        }

        public static void handle(RequestPacket m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer sender = ctx.get().getSender();
            ctx.get().enqueueWork(() -> {
                if (sender != null && m.ids().size() <= 64) ImageManager.sendImages(sender, m.ids());
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public record ChunkPacket(String hash, int index, int total, byte[] data) {
        public static void encode(ChunkPacket m, FriendlyByteBuf b) {
            b.writeUtf(m.hash);
            b.writeVarInt(m.index);
            b.writeVarInt(m.total);
            b.writeByteArray(m.data);
        }

        public static ChunkPacket decode(FriendlyByteBuf b) {
            return new ChunkPacket(b.readUtf(), b.readVarInt(), b.readVarInt(), b.readByteArray());
        }

        public static void handle(ChunkPacket m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> JumpscareClient.onChunk(m)));
            ctx.get().setPacketHandled(true);
        }
    }

    public record ShowPacket(String id, int duration) {
        public static void encode(ShowPacket m, FriendlyByteBuf b) {
            b.writeUtf(m.id);
            b.writeVarInt(m.duration);
        }

        public static ShowPacket decode(FriendlyByteBuf b) {
            return new ShowPacket(b.readUtf(), b.readVarInt());
        }

        public static void handle(ShowPacket m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> JumpscareClient.show(m.id(), m.duration())));
            ctx.get().setPacketHandled(true);
        }
    }
}