package cn.dancingsnow.nekoshop.integration.kubejs.builder;

import cn.dancingsnow.nekoshop.item.PhysicalCoinItem;
import dev.latvian.mods.kubejs.item.ItemBuilder;
import lombok.Setter;
import lombok.experimental.Accessors;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * KubeJS ItemBuilder for registering custom NekoShop physical currency coins:
 * <pre>
 * StartupEvents.registry('item', event => {
 *     event.create('diamond_coin', 'nekoshop:coin')
 *         .value(100000)
 *         .allowWithdraw(true)
 *         .allowDeposit(true)
 *         .displayName('Diamond Coin')
 * })
 * </pre>
 */
@Setter
@Accessors(chain = true, fluent = true)
public class CoinItemBuilder extends ItemBuilder {
    public transient long coinValue = 1L;
    public transient boolean allowWithdraw = true;
    public transient boolean allowDeposit = true;

    public CoinItemBuilder(ResourceLocation id) {
        super(id);
    }

    public CoinItemBuilder value(long value) {
        this.coinValue = Math.max(1L, value);
        return this;
    }

    public CoinItemBuilder coinValue(long value) {
        return value(value);
    }

    @Override
    public Item createObject() {
        return new KubeJSCoinItem(this);
    }

    public static class KubeJSCoinItem extends PhysicalCoinItem {
        private final CoinItemBuilder builder;

        public KubeJSCoinItem(CoinItemBuilder builder) {
            super(builder.createItemProperties(), builder.coinValue, builder.allowWithdraw, builder.allowDeposit);
            this.builder = builder;
        }

        @Override
        public boolean isFoil(ItemStack stack) {
            return builder.glow || super.isFoil(stack);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            super.appendHoverText(stack, level, tooltip, flag);
            if (!builder.tooltip.isEmpty()) {
                tooltip.addAll(builder.tooltip);
            }
        }
    }
}
