package cn.dancingsnow.nekoshop.command;

import cn.dancingsnow.nekoshop.config.NekoShopConfig;
import cn.dancingsnow.nekoshop.data.OfferGroup;
import cn.dancingsnow.nekoshop.data.ShopDataManager;
import cn.dancingsnow.nekoshop.data.ShopOffer;
import cn.dancingsnow.nekoshop.economy.GlobalShopData;
import cn.dancingsnow.nekoshop.economy.PlayerShopCapability;
import cn.dancingsnow.nekoshop.economy.PlayerShopData;
import cn.dancingsnow.nekoshop.integration.ModIntegrations;
import cn.dancingsnow.nekoshop.ui.ShopUIFactory;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Full {@code /nekoshop} command suite (SDM-inspired):
 * <ul>
 *     <li>{@code /nekoshop open [player]}</li>
 *     <li>{@code /nekoshop balance [player]}</li>
 *     <li>{@code /nekoshop pay <player> <amount>}</li>
 *     <li>{@code /nekoshop give <player> <amount>}</li>
 *     <li>{@code /nekoshop take <player> <amount>}</li>
 *     <li>{@code /nekoshop set <player> <amount>}</li>
 *     <li>{@code /nekoshop unlock <player> <id>}</li>
 *     <li>{@code /nekoshop resetlimit <player> [key]}</li>
 * </ul>
 */
public final class NekoShopCommands {
    private static final SuggestionProvider<CommandSourceStack> UNLOCK_TARGET_SUGGESTIONS = (ctx, builder) -> {
        Set<String> candidates = new LinkedHashSet<>();
        for (ShopOffer offer : ShopDataManager.get().getActiveOffers()) {
            candidates.add(offer.id().toString());
            if (offer.rules().unlockKey() != null) {
                candidates.add(offer.rules().unlockKey().toString());
            }
        }
        return SharedSuggestionProvider.suggest(candidates, builder);
    };

    private static final SuggestionProvider<CommandSourceStack> LIMIT_KEY_SUGGESTIONS = (ctx, builder) -> {
        Set<String> candidates = new LinkedHashSet<>();
        for (ShopOffer offer : ShopDataManager.get().getActiveOffers()) {
            candidates.add(offer.id().toString());
        }
        for (OfferGroup group : ShopDataManager.get().getGroups()) {
            candidates.add("group:" + group.id());
        }
        return SharedSuggestionProvider.suggest(candidates, builder);
    };

    private NekoShopCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("nekoshop")
                .executes(ctx -> openSelf(ctx.getSource()))
                .then(Commands.literal("open")
                        .executes(ctx -> openSelf(ctx.getSource()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> openTarget(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("balance")
                        .executes(ctx -> queryBalance(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> queryBalance(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("pay")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("amount", LongArgumentType.longArg(1L))
                                        .executes(ctx -> payPlayer(
                                                ctx.getSource(),
                                                EntityArgument.getPlayer(ctx, "player"),
                                                LongArgumentType.getLong(ctx, "amount")
                                        )))))
                .then(Commands.literal("give")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("amount", LongArgumentType.longArg(1L))
                                        .executes(ctx -> giveBalance(
                                                ctx.getSource(),
                                                EntityArgument.getPlayer(ctx, "player"),
                                                LongArgumentType.getLong(ctx, "amount")
                                        )))))
                .then(Commands.literal("take")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("amount", LongArgumentType.longArg(1L))
                                        .executes(ctx -> takeBalance(
                                                ctx.getSource(),
                                                EntityArgument.getPlayer(ctx, "player"),
                                                LongArgumentType.getLong(ctx, "amount")
                                        )))))
                .then(Commands.literal("set")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("amount", LongArgumentType.longArg(0L))
                                        .executes(ctx -> setBalance(
                                                ctx.getSource(),
                                                EntityArgument.getPlayer(ctx, "player"),
                                                LongArgumentType.getLong(ctx, "amount")
                                        )))))
                .then(Commands.literal("unlock")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("id", ResourceLocationArgument.id())
                                        .suggests(UNLOCK_TARGET_SUGGESTIONS)
                                        .executes(ctx -> unlockOffer(
                                                ctx.getSource(),
                                                EntityArgument.getPlayer(ctx, "player"),
                                                ResourceLocationArgument.getId(ctx, "id")
                                        )))))
                .then(Commands.literal("resetlimit")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> resetAllLimits(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))
                                .then(Commands.argument("key", StringArgumentType.greedyString())
                                        .suggests(LIMIT_KEY_SUGGESTIONS)
                                        .executes(ctx -> resetSingleLimit(
                                                ctx.getSource(),
                                                EntityArgument.getPlayer(ctx, "player"),
                                                StringArgumentType.getString(ctx, "key")
                                        )))))
        );
    }

    private static int openSelf(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!source.hasPermission(2) && !NekoShopConfig.ALLOW_PLAYER_OPEN_COMMAND.get()) {
            source.sendFailure(Component.translatable("nekoshop.cmd.open_disabled"));
            return 0;
        }
        ShopUIFactory.openFor(player);
        return 1;
    }

    private static int openTarget(CommandSourceStack source, ServerPlayer target) {
        ShopUIFactory.openFor(target);
        source.sendSuccess(() -> Component.translatable("nekoshop.cmd.opened_for", target.getDisplayName()), true);
        return 1;
    }

    private static int queryBalance(CommandSourceStack source, ServerPlayer target) {
        PlayerShopData data = PlayerShopCapability.get(target);
        data.ensureInitialBalance();
        String personal = NekoShopConfig.formatCurrency(data.getBalance());
        source.sendSuccess(() -> Component.translatable("nekoshop.cmd.balance_personal",
                target.getDisplayName(), personal).withStyle(ChatFormatting.GOLD), false);

        Optional<ModIntegrations.TeamInfo> optTeam = ModIntegrations.getTeamInfo(target);
        if (optTeam.isPresent()) {
            ModIntegrations.TeamInfo team = optTeam.get();
            String teamBal = NekoShopConfig.formatCurrency(ModIntegrations.getTeamBalance(team.teamId()));
            source.sendSuccess(() -> Component.translatable("nekoshop.cmd.balance_team",
                    team.teamName(), teamBal).withStyle(ChatFormatting.AQUA), false);
        }
        return 1;
    }

    private static int payPlayer(CommandSourceStack source, ServerPlayer target, long amount)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer sender = source.getPlayerOrException();
        if (!NekoShopConfig.ALLOW_PLAYER_PAY_COMMAND.get()) {
            source.sendFailure(Component.translatable("nekoshop.cmd.pay_disabled"));
            return 0;
        }
        if (sender.getUUID().equals(target.getUUID())) {
            source.sendFailure(Component.translatable("nekoshop.cmd.pay_self"));
            return 0;
        }
        PlayerShopData senderData = PlayerShopCapability.get(sender);
        PlayerShopData targetData = PlayerShopCapability.get(target);
        senderData.ensureInitialBalance();
        targetData.ensureInitialBalance();

        if (senderData.getBalance() < amount) {
            source.sendFailure(Component.translatable("nekoshop.msg.insufficient_balance",
                    NekoShopConfig.formatCurrency(amount)));
            return 0;
        }
        if (targetData.getBalance() > NekoShopConfig.getMaxBalance() - amount) {
            source.sendFailure(Component.translatable("nekoshop.msg.balance_maxed"));
            return 0;
        }

        senderData.subtractBalance(amount);
        targetData.addBalance(amount);
        String formatted = NekoShopConfig.formatCurrency(amount);
        source.sendSuccess(() -> Component.translatable("nekoshop.cmd.pay_sent",
                formatted, target.getDisplayName()).withStyle(ChatFormatting.GREEN), false);
        target.displayClientMessage(Component.translatable("nekoshop.cmd.pay_received",
                sender.getDisplayName(), formatted).withStyle(ChatFormatting.GOLD), false);
        return 1;
    }

    private static int giveBalance(CommandSourceStack source, ServerPlayer target, long amount) {
        PlayerShopData data = PlayerShopCapability.get(target);
        data.ensureInitialBalance();
        long added = data.addBalance(amount);
        String formatted = NekoShopConfig.formatCurrency(added);
        String total = NekoShopConfig.formatCurrency(data.getBalance());
        source.sendSuccess(() -> Component.translatable("nekoshop.cmd.give_success",
                target.getDisplayName(), formatted, total).withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int takeBalance(CommandSourceStack source, ServerPlayer target, long amount) {
        PlayerShopData data = PlayerShopCapability.get(target);
        data.ensureInitialBalance();
        long taken = Math.min(data.getBalance(), amount);
        data.subtractBalance(taken);
        String formatted = NekoShopConfig.formatCurrency(taken);
        String total = NekoShopConfig.formatCurrency(data.getBalance());
        source.sendSuccess(() -> Component.translatable("nekoshop.cmd.take_success",
                target.getDisplayName(), formatted, total).withStyle(ChatFormatting.YELLOW), true);
        return 1;
    }

    private static int setBalance(CommandSourceStack source, ServerPlayer target, long amount) {
        PlayerShopData data = PlayerShopCapability.get(target);
        data.ensureInitialBalance();
        data.setBalance(amount);
        String total = NekoShopConfig.formatCurrency(data.getBalance());
        source.sendSuccess(() -> Component.translatable("nekoshop.cmd.set_success",
                target.getDisplayName(), total).withStyle(ChatFormatting.AQUA), true);
        return 1;
    }

    private static int unlockOffer(CommandSourceStack source, ServerPlayer target, ResourceLocation rawId) {
        ShopOffer offer = ShopDataManager.get().getOffer(rawId);
        ResourceLocation unlockKey = offer != null ? offer.rules().resolveUnlockKey(offer.id()) : rawId;
        PlayerShopData data = PlayerShopCapability.get(target);
        boolean newly = data.unlock(unlockKey);
        if (newly) {
            source.sendSuccess(() -> Component.translatable("nekoshop.cmd.unlock_success",
                    target.getDisplayName(), unlockKey.toString()).withStyle(ChatFormatting.AQUA), true);
            Component label = offer != null ? offer.getResolvedTitleComponent() : Component.literal(unlockKey.toString());
            target.displayClientMessage(Component.translatable("nekoshop.msg.quest_unlocked_offer", label)
                    .withStyle(ChatFormatting.AQUA), false);
        } else {
            source.sendSuccess(() -> Component.translatable("nekoshop.cmd.unlock_already",
                    target.getDisplayName(), unlockKey.toString()).withStyle(ChatFormatting.GRAY), false);
        }
        return 1;
    }

    private static int resetAllLimits(CommandSourceStack source, ServerPlayer target) {
        int cleared = PlayerShopCapability.get(target).clearAllLimitRecords();
        source.sendSuccess(() -> Component.translatable("nekoshop.cmd.resetlimit_all",
                target.getDisplayName(), cleared).withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int resetSingleLimit(CommandSourceStack source, ServerPlayer target, String key) {
        String trimmed = key == null ? "" : key.trim();
        boolean clearedPlayer = PlayerShopCapability.get(target).clearLimitRecord(trimmed);
        boolean clearedGlobal = GlobalShopData.get(target.server).clearLimitRecord(trimmed);
        if (clearedPlayer || clearedGlobal) {
            source.sendSuccess(() -> Component.translatable("nekoshop.cmd.resetlimit_single",
                    target.getDisplayName(), trimmed).withStyle(ChatFormatting.GREEN), true);
        } else {
            source.sendSuccess(() -> Component.translatable("nekoshop.cmd.resetlimit_none",
                    target.getDisplayName(), trimmed).withStyle(ChatFormatting.GRAY), false);
        }
        return 1;
    }
}
