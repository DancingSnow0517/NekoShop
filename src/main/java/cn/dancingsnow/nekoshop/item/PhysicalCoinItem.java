package cn.dancingsnow.nekoshop.item;

import cn.dancingsnow.nekoshop.config.NekoShopConfig;
import cn.dancingsnow.nekoshop.data.PhysicalCoinEntry;
import cn.dancingsnow.nekoshop.data.ShopDataManager;
import cn.dancingsnow.nekoshop.economy.AccountType;
import cn.dancingsnow.nekoshop.economy.ShopService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Base item class for built-in or addon physical coins.
 * Any registered Item extending PhysicalCoinItem is automatically recognized as physical currency
 * without needing a datapack JSON entry.
 */
public class PhysicalCoinItem extends Item {
    private final long coinValue;
    private final boolean allowWithdraw;
    private final boolean allowDeposit;

    public PhysicalCoinItem(Properties properties, long coinValue) {
        this(properties, coinValue, true, true);
    }

    public PhysicalCoinItem(Properties properties, long coinValue, boolean allowWithdraw, boolean allowDeposit) {
        super(properties);
        this.coinValue = Math.max(1L, coinValue);
        this.allowWithdraw = allowWithdraw;
        this.allowDeposit = allowDeposit;
    }

    public long getCoinValue() {
        return coinValue;
    }

    public boolean isAllowWithdraw() {
        return allowWithdraw;
    }

    public boolean isAllowDeposit() {
        return allowDeposit;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand usedHand) {
        ItemStack stack = player.getItemInHand(usedHand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            if (!NekoShopConfig.ENABLE_RIGHT_CLICK_DEPOSIT.get()) {
                return InteractionResultHolder.pass(stack);
            }
            AccountType targetAccount = ShopService.resolvePreferredAccount(serverPlayer);
            if (player.isShiftKeyDown()) {
                ShopService.ActionResult result = ShopService.depositSingleStack(serverPlayer, targetAccount, stack);
                serverPlayer.displayClientMessage(result.message(), true);
                return result.success()
                        ? InteractionResultHolder.consume(stack)
                        : InteractionResultHolder.fail(stack);
            } else {
                ItemStack single = stack.copyWithCount(1);
                ShopService.ActionResult result = ShopService.depositSingleStack(serverPlayer, targetAccount, single);
                if (result.success()) {
                    stack.shrink(1);
                    serverPlayer.displayClientMessage(result.message(), true);
                    return InteractionResultHolder.consume(stack);
                } else {
                    serverPlayer.displayClientMessage(result.message(), true);
                    return InteractionResultHolder.fail(stack);
                }
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        PhysicalCoinEntry match = ShopDataManager.get().findPhysicalCoin(stack);
        long unitValue = match != null ? match.value() : getCoinValue();
        tooltip.add(Component.translatable("item.nekoshop.coin.value", NekoShopConfig.formatCurrency(unitValue))
                .withStyle(ChatFormatting.GOLD));
        if (stack.getCount() > 1) {
            tooltip.add(Component.translatable("item.nekoshop.coin.stack_value", NekoShopConfig.formatCurrency(unitValue * stack.getCount()))
                    .withStyle(ChatFormatting.YELLOW));
        }
        tooltip.add(Component.translatable("item.nekoshop.coin.deposit_hint").withStyle(ChatFormatting.GRAY));
        boolean preferTeam = NekoShopConfig.getClientPreferredAccount() == AccountType.TEAM;
        tooltip.add(Component.translatable(preferTeam
                        ? "item.nekoshop.coin.deposit_target_team"
                        : "item.nekoshop.coin.deposit_target_personal")
                .withStyle(preferTeam ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY));
    }
}
