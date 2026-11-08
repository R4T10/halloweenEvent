package com.halloweenevent;

import com.halloweenevent.jumpscare.ImageManager;
import com.halloweenevent.network.JumpscareNet;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

@Mod.EventBusSubscriber(modid = "halloweenevent", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class JumpscareClient {

    private static final Path CACHE = FMLPaths.GAMEDIR.get().resolve("dimension_cache").resolve("jumpscare");
    private static final int MAX_DIM = 4096;

    private record Loaded(ResourceLocation tex, int w, int h) {}
    private static class Pending {
        final byte[][] parts;
        int received = 0;
        Pending(int total) { parts = new byte[total][]; }
    }

    private static final Map<String, String> idToHash = new HashMap<>();
    private static final Map<String, Loaded> loaded = new HashMap<>();
    private static final Map<String, Pending> pending = new HashMap<>();
    private static final Set<String> requested = new HashSet<>();

    private static Loaded current;
    private static long endTime;

    public static void onManifest(JumpscareNet.ManifestPacket m) {
        idToHash.clear();
        Set<String> keep = new HashSet<>();
        for (JumpscareNet.ManifestPacket.Entry e : m.entries()) {
            idToHash.put(e.id(), e.hash());
            keep.add(e.hash());
        }

        Iterator<Map.Entry<String, Loaded>> it = loaded.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Loaded> en = it.next();
            if (!keep.contains(en.getKey())) {
                Minecraft.getInstance().getTextureManager().release(en.getValue().tex());
                it.remove();
            }
        }

        List<String> need = new ArrayList<>();
        for (JumpscareNet.ManifestPacket.Entry e : m.entries()) {
            if (loaded.containsKey(e.hash()) || requested.contains(e.hash())) continue;
            Path f = CACHE.resolve(e.hash() + ".png");
            if (Files.isRegularFile(f)) {
                try {
                    byte[] data = Files.readAllBytes(f);
                    if (ImageManager.sha1(data).equals(e.hash()) && register(e.hash(), data)) continue;
                } catch (Exception ignored) {}
            }
            requested.add(e.hash());
            need.add(e.id());
        }
        if (!need.isEmpty()) {
            JumpscareNet.CHANNEL.sendToServer(new JumpscareNet.RequestPacket(need));
        }
    }

    public static void onChunk(JumpscareNet.ChunkPacket c) {
        if (!idToHash.containsValue(c.hash()) || c.total() <= 0 || c.total() > 100 || c.index() < 0 || c.index() >= c.total()) return;
        Pending p = pending.computeIfAbsent(c.hash(), h -> new Pending(c.total()));
        if (p.parts.length != c.total() || p.parts[c.index()] != null) return;
        p.parts[c.index()] = c.data();
        p.received++;
        if (p.received < p.parts.length) return;

        pending.remove(c.hash());
        requested.remove(c.hash());
        int size = 0;
        for (byte[] part : p.parts) size += part.length;
        byte[] all = new byte[size];
        int pos = 0;
        for (byte[] part : p.parts) {
            System.arraycopy(part, 0, all, pos, part.length);
            pos += part.length;
        }
        if (size > ImageManager.MAX_SIZE || !ImageManager.sha1(all).equals(c.hash())) return;
        if (register(c.hash(), all)) {
            try {
                Files.createDirectories(CACHE);
                Files.write(CACHE.resolve(c.hash() + ".png"), all);
            } catch (Exception ignored) {}
        }
    }

    private static boolean register(String hash, byte[] data) {
        try {
            NativeImage img = NativeImage.read(new ByteArrayInputStream(data));
            if (img.getWidth() > MAX_DIM || img.getHeight() > MAX_DIM) {
                img.close();
                return false;
            }
            ResourceLocation loc = ResourceLocation.fromNamespaceAndPath(HalloweenEventMod.MODID, "jumpscare/" + hash);
            Minecraft.getInstance().getTextureManager().register(loc, new DynamicTexture(img));
            loaded.put(hash, new Loaded(loc, img.getWidth(), img.getHeight()));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static void show(String id, int duration) {
        String hash = idToHash.get(id);
        Loaded l = hash == null ? null : loaded.get(hash);
        if (l == null) return;
        current = l;
        endTime = Util.getMillis() + duration;
    }

    private static void render(GuiGraphics g) {
        if (current == null) return;
        if (Util.getMillis() > endTime) {
            current = null;
            return;
        }
        RenderSystem.enableBlend();
        g.blit(current.tex(), 0, 0, g.guiWidth(), g.guiHeight(), 0.0F, 0.0F, current.w(), current.h(), current.w(), current.h());
        RenderSystem.disableBlend();
    }

    @SubscribeEvent
    public static void onOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("jumpscare", (gui, g, partialTick, w, h) -> render(g));
    }
}