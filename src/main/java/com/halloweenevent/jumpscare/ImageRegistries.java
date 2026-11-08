package com.halloweenevent.jumpscare;

import com.halloweenevent.HalloweenEventMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ImageRegistries {

    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, HalloweenEventMod.MODID);

    public static final RegistryObject<SoundEvent> LV1_PICTURE1 = registerSound("lv1_picture1");
    public static final RegistryObject<SoundEvent> LV2_PICTURE1 = registerSound("lv2_picture1");
    public static final RegistryObject<SoundEvent> VINE_BOOM = registerSound("vine_boom");

    private static RegistryObject<SoundEvent> registerSound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HalloweenEventMod.MODID, name)));
    }
}