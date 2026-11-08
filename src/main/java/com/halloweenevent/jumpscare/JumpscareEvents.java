package com.halloweenevent.jumpscare;

import com.halloweenevent.server.Jumpscare;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "halloweenevent")
public class JumpscareEvents {

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        ImageManager.reload();
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        new Jumpscare(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) ImageManager.sendManifest(sp);
    }
}