package cn.dancingsnow.nekoshop.registry;

import cn.dancingsnow.nekoshop.NekoShop;
import cn.dancingsnow.nekoshop.item.PhysicalCoinItem;
import cn.dancingsnow.nekoshop.item.ShopTerminalItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, NekoShop.MOD_ID);

    public static final RegistryObject<Item> SHOP_TERMINAL = ITEMS.register(
            "shop_terminal",
            () -> new ShopTerminalItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON))
    );

    public static final RegistryObject<Item> COPPER_COIN = ITEMS.register(
            "copper_coin",
            () -> new PhysicalCoinItem(new Item.Properties().stacksTo(64), 1L)
    );

    public static final RegistryObject<Item> SILVER_COIN = ITEMS.register(
            "silver_coin",
            () -> new PhysicalCoinItem(new Item.Properties().stacksTo(64), 10L)
    );

    public static final RegistryObject<Item> GOLD_COIN = ITEMS.register(
            "gold_coin",
            () -> new PhysicalCoinItem(new Item.Properties().stacksTo(64).rarity(Rarity.UNCOMMON), 100L)
    );

    public static final RegistryObject<Item> PLATINUM_COIN = ITEMS.register(
            "platinum_coin",
            () -> new PhysicalCoinItem(new Item.Properties().stacksTo(64).rarity(Rarity.RARE), 1000L)
    );

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }

    private ModItems() {
    }
}
