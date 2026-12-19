package cn.dancingsnow.nekoshop.registry;

import cn.dancingsnow.nekoshop.NekoShop;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, NekoShop.MOD_ID);

    public static final RegistryObject<CreativeModeTab> NEKOSHOP_TAB = TABS.register(
            "nekoshop",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.nekoshop"))
                    .icon(() -> new ItemStack(ModItems.SHOP_TERMINAL.get()))
                    .displayItems((params, output) -> {
                        output.accept(ModItems.SHOP_TERMINAL.get());
                        output.accept(ModItems.COPPER_COIN.get());
                        output.accept(ModItems.SILVER_COIN.get());
                        output.accept(ModItems.GOLD_COIN.get());
                        output.accept(ModItems.PLATINUM_COIN.get());
                    })
                    .build()
    );

    public static void register(IEventBus modBus) {
        TABS.register(modBus);
    }

    private ModCreativeTabs() {
    }
}
