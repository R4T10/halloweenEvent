package com.halloweenevent.server;

import com.halloweenevent.jumpscare.ImageManager;
import com.halloweenevent.network.JumpscareNet;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class Jumpscare {

    private static final Random RANDOM = new Random();

    public Jumpscare(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("jumpscare").requires(src -> src.hasPermission(2))
                .then(Commands.literal("reload").executes(ctx -> reload(ctx)))
                .then(Commands.argument("img", StringArgumentType.word()).suggests((ctx, builder) -> SharedSuggestionProvider.suggest(ImageManager.ids(), builder))
                        .executes(ctx -> show(ctx, Collections.singleton(ctx.getSource().getPlayerOrException()), StringArgumentType.getString(ctx, "img")))
                        .then(Commands.argument("target", EntityArgument.players())
                                .executes(ctx -> show(ctx, EntityArgument.getPlayers(ctx, "target"), StringArgumentType.getString(ctx, "img"))))));
    }

    private static int reload(CommandContext<CommandSourceStack> ctx) {
        int count = ImageManager.reload();
        for (ServerPlayer p : ctx.getSource().getServer().getPlayerList().getPlayers()) {
            ImageManager.sendManifest(p);
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Reloaded " + count + " jumpscare image(s)"), true);
        return count;
    }

    private static int show(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> players, String id) {
        ImageManager.ServerImage img = ImageManager.get(id);
        if (img == null) {
            ctx.getSource().sendFailure(Component.literal("Unknown image: " + id));
            return 0;
        }
        int i = 0;
        for (ServerPlayer p : players) {
            JumpscareNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new JumpscareNet.ShowPacket(img.id(), img.duration()));
            List<ResourceLocation> sounds = img.sounds();
            if (!sounds.isEmpty()) {
                SoundEvent sound = ForgeRegistries.SOUND_EVENTS.getValue(sounds.get(RANDOM.nextInt(sounds.size())));
                if (sound != null) p.playNotifySound(sound, SoundSource.MASTER, 5.0F, 1.0f);
            }
            i++;
        }
        return i;
    }
}