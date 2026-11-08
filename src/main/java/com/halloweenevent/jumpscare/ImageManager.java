package com.halloweenevent.jumpscare;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.halloweenevent.HalloweenEventMod;
import com.halloweenevent.network.JumpscareNet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.PacketDistributor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;

public class ImageManager {

    private static final Logger LOGGER = LoggerFactory.getLogger("dimension-jumpscare");
    public static final Path DIR = FMLPaths.CONFIGDIR.get().resolve(HalloweenEventMod.MODID).resolve("jumpscare").toAbsolutePath().normalize();
    public static final int MAX_SIZE = 2 * 1024 * 1024;
    private static final int CHUNK = 30000;

    public record ServerImage(String id, String hash, byte[] data, List<ResourceLocation> sounds, int duration) {}

    private static volatile Map<String, ServerImage> images = Map.of();

    public static String sha1(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(data));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static int reload() {
        Map<String, ServerImage> map = new LinkedHashMap<>();
        try {
            Files.createDirectories(DIR);
            Path cfg = DIR.resolve("images.json");
            if (!Files.exists(cfg)) {
                Files.writeString(cfg, "{\n\t\"images\": []\n}\n");
            }
            JsonObject root = JsonParser.parseString(Files.readString(cfg)).getAsJsonObject();
            for (JsonElement el : root.getAsJsonArray("images")) {
                try {
                    JsonObject o = el.getAsJsonObject();
                    String id = o.get("id").getAsString();
                    Path file = DIR.resolve(o.get("file").getAsString()).normalize();
                    if (!file.startsWith(DIR) || !Files.isRegularFile(file) || Files.size(file) > MAX_SIZE) {
                        LOGGER.warn("Skip image {}: bad path or too large", id);
                        continue;
                    }
                    byte[] data = Files.readAllBytes(file);
                    if (data.length < 8 || data[0] != (byte) 0x89 || data[1] != 'P' || data[2] != 'N' || data[3] != 'G') {
                        LOGGER.warn("Skip image {}: not a PNG", id);
                        continue;
                    }
                    List<ResourceLocation> sounds = new ArrayList<>();
                    if (o.has("sounds")) {
                        for (JsonElement s : o.getAsJsonArray("sounds")) {
                            ResourceLocation rl = ResourceLocation.tryParse(s.getAsString());
                            if (rl != null) sounds.add(rl);
                        }
                    }
                    int duration = o.has("duration") ? o.get("duration").getAsInt() : 2000;
                    map.put(id, new ServerImage(id, sha1(data), data, sounds, duration));
                } catch (Exception e) {
                    LOGGER.warn("Bad image entry in images.json", e);
                }
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load jumpscare config", e);
        }
        images = map;
        return map.size();
    }

    public static ServerImage get(String id) {
        return images.get(id);
    }

    public static Collection<String> ids() {
        return images.keySet();
    }

    public static void sendManifest(ServerPlayer player) {
        List<JumpscareNet.ManifestPacket.Entry> entries = new ArrayList<>();
        for (ServerImage img : images.values()) {
            entries.add(new JumpscareNet.ManifestPacket.Entry(img.id(), img.hash()));
        }
        JumpscareNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new JumpscareNet.ManifestPacket(entries));
    }

    public static void sendImages(ServerPlayer player, List<String> ids) {
        for (String id : ids) {
            ServerImage img = images.get(id);
            if (img == null) continue;
            byte[] data = img.data();
            int total = (data.length + CHUNK - 1) / CHUNK;
            for (int i = 0; i < total; i++) {
                byte[] part = Arrays.copyOfRange(data, i * CHUNK, Math.min(data.length, (i + 1) * CHUNK));
                JumpscareNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new JumpscareNet.ChunkPacket(img.hash(), i, total, part));
            }
        }
    }
}