package cn.dancingsnow.nekoshop.registry;

import cn.dancingsnow.nekoshop.NekoShop;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, NekoShop.MOD_ID);

    public static final RegistryObject<SoundEvent> SHOP_BGM = SOUND_EVENTS.register(
            "music.shop_bgm",
            () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(NekoShop.MOD_ID, "music.shop_bgm")
            )
    );

    public static void register(IEventBus modBus) {
        SOUND_EVENTS.register(modBus);
    }

    private ModSounds() {
    }
}
