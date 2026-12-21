package cn.dancingsnow.nekoshop.command;

import cn.dancingsnow.nekoshop.command.AccountTargetArgument.ResolvedAccount;
import cn.dancingsnow.nekoshop.config.NekoShopConfig;
import cn.dancingsnow.nekoshop.data.OfferGroup;
import cn.dancingsnow.nekoshop.data.OfferRules;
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
import com.mojang.brigadier.exceptions.CommandSyntaxException;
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
import java.util.UUID;

/**
 * Full {@code /nekoshop} command suite with {@link AccountTargetArgument} support for both personal & team accounts:
 * <ul>
 *     <li>{@code /nekoshop open [player]}</li>
 *     <li>{@code /nekoshop balance [account]}</li>
 *     <li>{@code /nekoshop pay <account> <amount>}</li>
 *     <li>{@code /nekoshop give <account> <amount>}</li>
 *     <li>{@code /nekoshop take <account> <amount>}</li>
 *     <li>{@code /nekoshop set <account> <amount>}</li>
 *     <li>{@code /nekoshop unlock <player> <id>}</li>
 *     <li>{@code /nekoshop resetlimit <account> [key]}</li>
 *     <li>{@code /nekoshop resetlimit global [key]}</li>
 * </ul>
 */
public final class NekoShopCommands {
    private static final SuggestionProvider<CommandSourceStack> UNLOCK_TARGET_SUGGESTIONS = (ctx, builder) -> {
        Set<ResourceLocation> alreadyUnlocked = Set.of();
        try {
            ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
            alreadyUnlocked = PlayerShopCapability.get(target).getUnlocks();
        } catch (CommandSyntaxException | IllegalArgumentException ignored) {
        }
        Set<String> candidates = new LinkedHashSet<>();
        for (ShopOffer offer : ShopDataManager.get().getActiveOffers()) {
            OfferRules rules = offer.rules();
            if (!rules.requireUnlock() && rules.unlockKey() == null) {
                continue;
            }
            ResourceLocation resolvedKey = rules.resolveUnlockKey(offer.id());
            if (alreadyUnlocked.contains(resolvedKey)) {
                continue;
            }
            candidates.add(offer.id().toString());
            if (rules.unlockKey() != null) {
                candidates.add(rules.unlockKey().toString());
            }
        }
        return SharedSuggestionProvider.suggest(candidates, builder);
    };

    private static final SuggestionProvider<CommandSourceStack> GLOBAL_LIMIT_KEY_SUGGESTIONS = (ctx, builder) -> {
        Set<String> candidates = new LinkedHashSet<>(
                GlobalShopData.get(ctx.getSource().getServer()).getLimitRecordKeys()
        );
        collectScopedLimitKeys(candidates, OfferRules.LimitScope.GLOBAL, false);
        return SharedSuggestionProvider.suggest(candidates, builder);
    };

    private static final SuggestionProvider<CommandSourceStack> ACCOUNT_LIMIT_KEY_SUGGESTIONS = (ctx, builder) -> {
        Set<String> candidates = new LinkedHashSet<>();
        try {
            ResolvedAccount account = AccountTargetArgument.getAccount(ctx, "account");
            candidates.addAll(account.getLimitRecordKeys());
            if (account instanceof ResolvedAccount.Team) {
                collectScopedLimitKeys(candidates, OfferRules.LimitScope.TEAM, false);
            } else if (account instanceof ResolvedAccount.Personal personal) {
                boolean hasTeam = ModIntegrations.getTeamInfo(personal.player()).isPresent();
                collectScopedLimitKeys(candidates, OfferRules.LimitScope.PLAYER, !hasTeam);
            }
        } catch (CommandSyntaxException | IllegalArgumentException ignored) {
            collectScopedLimitKeys(candidates, OfferRules.LimitScope.PLAYER, true);
        }
        return SharedSuggestionProvider.suggest(candidates, builder);
    };

    private static void collectScopedLimitKeys(Set<String> out,
                                               OfferRules.LimitScope targetScope,
                                               boolean includeTeamFallback) {
        for (ShopOffer offer : ShopDataManager.get().getActiveOffers()) {
            OfferRules rules = offer.rules();
            boolean hasRule = rules.maxUses() > 0 || rules.cooldownSeconds() > 0L;
            if (!hasRule) {
                continue;
            }
            OfferRules.LimitScope scope = rules.limitScope();
            if (matchesLimitScope(scope, targetScope, includeTeamFallback)) {
                out.add(offer.id().toString());
            }
        }
        for (OfferGroup group : ShopDataManager.get().getGroups()) {
            boolean hasRule = group.maxUses() > 0 || group.cooldownSeconds() > 0L;
            if (!hasRule) {
                continue;
            }
            if (matchesLimitScope(group.limitScope(), targetScope, includeTeamFallback)) {
                out.add("group:" + group.id());
            }
        }
    }

    private static boolean matchesLimitScope(OfferRules.LimitScope ruleScope,
                                             OfferRules.LimitScope targetScope,
                                             boolean includeTeamFallback) {
        if (targetScope == OfferRules.LimitScope.GLOBAL) {
            return ruleScope == OfferRules.LimitScope.GLOBAL;
        }
        if (targetScope == OfferRules.LimitScope.TEAM) {
            return ruleScope == OfferRules.LimitScope.TEAM;
        }
        // PLAYER bucket stores PLAYER, NONE (cooldown-only), and TEAM fallback when player has no team
        return ruleScope == OfferRules.LimitScope.PLAYER
                || ruleScope == OfferRules.LimitScope.NONE
                || (includeTeamFallback && ruleScope == OfferRules.LimitScope.TEAM);
    }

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
                        .executes(ctx -> querySelfBalance(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("account", AccountTargetArgument.account())
                                .suggests(AccountTargetArgument::suggestAccounts)
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> queryAccountBalance(
                                        ctx.getSource(),
                                        AccountTargetArgument.getAccount(ctx, "account")
                                ))))
                .then(Commands.literal("pay")
                        .then(Commands.argument("account", AccountTargetArgument.account())
                                .suggests(AccountTargetArgument::suggestAccounts)
                                .then(Commands.argument("amount", LongArgumentType.longArg(1L))
                                        .executes(ctx -> payAccount(
                                                ctx.getSource(),
                                                AccountTargetArgument.getAccount(ctx, "account"),
                                                LongArgumentType.getLong(ctx, "amount")
                                        )))))
                .then(Commands.literal("give")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("account", AccountTargetArgument.account())
                                .suggests(AccountTargetArgument::suggestAccounts)
                                .then(Commands.argument("amount", LongArgumentType.longArg(1L))
                                        .executes(ctx -> giveBalance(
                                                ctx.getSource(),
                                                AccountTargetArgument.getAccount(ctx, "account"),
                                                LongArgumentType.getLong(ctx, "amount")
                                        )))))
                .then(Commands.literal("take")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("account", AccountTargetArgument.account())
                                .suggests(AccountTargetArgument::suggestAccounts)
                                .then(Commands.argument("amount", LongArgumentType.longArg(1L))
                                        .executes(ctx -> takeBalance(
                                                ctx.getSource(),
                                                AccountTargetArgument.getAccount(ctx, "account"),
                                                LongArgumentType.getLong(ctx, "amount")
                                        )))))
                .then(Commands.literal("set")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("account", AccountTargetArgument.account())
                                .suggests(AccountTargetArgument::suggestAccounts)
                                .then(Commands.argument("amount", LongArgumentType.longArg(0L))
                                        .executes(ctx -> setBalance(
                                                ctx.getSource(),
                                                AccountTargetArgument.getAccount(ctx, "account"),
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
                        .then(Commands.literal("global")
                                .executes(ctx -> resetAllGlobalLimits(ctx.getSource()))
                                .then(Commands.argument("key", StringArgumentType.greedyString())
                                        .suggests(GLOBAL_LIMIT_KEY_SUGGESTIONS)
                                        .executes(ctx -> resetSingleGlobalLimit(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "key")
                                        ))))
                        .then(Commands.argument("account", AccountTargetArgument.account())
                                .suggests(AccountTargetArgument::suggestAccounts)
                                .executes(ctx -> resetAllAccountLimits(
                                        ctx.getSource(),
                                        AccountTargetArgument.getAccount(ctx, "account")
                                ))
                                .then(Commands.argument("key", StringArgumentType.greedyString())
                                        .suggests(ACCOUNT_LIMIT_KEY_SUGGESTIONS)
                                        .executes(ctx -> resetSingleAccountLimit(
                                                ctx.getSource(),
                                                AccountTargetArgument.getAccount(ctx, "account"),
                                                StringArgumentType.getString(ctx, "key")
                                        )))))
        );
    }

    private static int openSelf(CommandSourceStack source) throws CommandSyntaxException {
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

    private static int querySelfBalance(CommandSourceStack source, ServerPlayer target) {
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

    private static int queryAccountBalance(CommandSourceStack source, ResolvedAccount account) {
        String bal = NekoShopConfig.formatCurrency(account.getBalance());
        if (account instanceof ResolvedAccount.Team team) {
            source.sendSuccess(() -> Component.translatable("nekoshop.cmd.balance_team",
                    team.teamName(), bal).withStyle(ChatFormatting.AQUA), false);
        } else if (account instanceof ResolvedAccount.Personal personal) {
            source.sendSuccess(() -> Component.translatable("nekoshop.cmd.balance_personal",
                    personal.player().getDisplayName(), bal).withStyle(ChatFormatting.GOLD), false);
        }
        return 1;
    }

    private static int payAccount(CommandSourceStack source, ResolvedAccount target, long amount)
            throws CommandSyntaxException {
        ServerPlayer sender = source.getPlayerOrException();
        if (!NekoShopConfig.ALLOW_PLAYER_PAY_COMMAND.get()) {
            source.sendFailure(Component.translatable("nekoshop.cmd.pay_disabled"));
            return 0;
        }
        if (target instanceof ResolvedAccount.Personal personal
                && sender.getUUID().equals(personal.player().getUUID())) {
            source.sendFailure(Component.translatable("nekoshop.cmd.pay_self"));
            return 0;
        }
        PlayerShopData senderData = PlayerShopCapability.get(sender);
        senderData.ensureInitialBalance();

        if (senderData.getBalance() < amount) {
            source.sendFailure(Component.translatable("nekoshop.msg.insufficient_balance",
                    NekoShopConfig.formatCurrency(amount)));
            return 0;
        }
        long maxBalance = NekoShopConfig.getMaxBalance();
        long targetBalance = target.getBalance();
        if (targetBalance >= maxBalance || amount > maxBalance - targetBalance) {
            source.sendFailure(Component.translatable("nekoshop.msg.balance_maxed"));
            return 0;
        }

        senderData.subtractBalance(amount);
        target.addBalance(amount);
        String formatted = NekoShopConfig.formatCurrency(amount);
        source.sendSuccess(() -> Component.translatable("nekoshop.cmd.pay_sent",
                formatted, target.displayLabel()).withStyle(ChatFormatting.GREEN), false);

        if (target instanceof ResolvedAccount.Personal personal) {
            personal.player().displayClientMessage(Component.translatable("nekoshop.cmd.pay_received",
                    sender.getDisplayName(), formatted).withStyle(ChatFormatting.GOLD), false);
        } else if (target instanceof ResolvedAccount.Team team) {
            Component notice = Component.translatable("nekoshop.cmd.pay_received_team",
                    team.teamName(), sender.getDisplayName(), formatted).withStyle(ChatFormatting.AQUA);
            for (UUID memberId : ModIntegrations.getTeamMemberIds(team.teamId())) {
                if (memberId.equals(sender.getUUID())) {
                    continue;
                }
                ServerPlayer member = source.getServer().getPlayerList().getPlayer(memberId);
                if (member != null) {
                    member.displayClientMessage(notice, false);
                }
            }
        }
        return 1;
    }

    private static int giveBalance(CommandSourceStack source, ResolvedAccount account, long amount) {
        long added = account.addBalance(amount);
        String formatted = NekoShopConfig.formatCurrency(added);
        String total = NekoShopConfig.formatCurrency(account.getBalance());
        source.sendSuccess(() -> Component.translatable("nekoshop.cmd.give_success",
                account.displayLabel(), formatted, total).withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int takeBalance(CommandSourceStack source, ResolvedAccount account, long amount) {
        long taken = account.takeBalance(amount);
        String formatted = NekoShopConfig.formatCurrency(taken);
        String total = NekoShopConfig.formatCurrency(account.getBalance());
        source.sendSuccess(() -> Component.translatable("nekoshop.cmd.take_success",
                account.displayLabel(), formatted, total).withStyle(ChatFormatting.YELLOW), true);
        return 1;
    }

    private static int setBalance(CommandSourceStack source, ResolvedAccount account, long amount) {
        long updated = account.setBalance(amount);
        String total = NekoShopConfig.formatCurrency(updated);
        source.sendSuccess(() -> Component.translatable("nekoshop.cmd.set_success",
                account.displayLabel(), total).withStyle(ChatFormatting.AQUA), true);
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

    private static int resetAllAccountLimits(CommandSourceStack source, ResolvedAccount account) {
        int cleared = account.clearAllLimitRecords();
        source.sendSuccess(() -> Component.translatable("nekoshop.cmd.resetlimit_all",
                account.displayLabel(), cleared).withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int resetSingleAccountLimit(CommandSourceStack source, ResolvedAccount account, String key) {
        String trimmed = key == null ? "" : key.trim();
        boolean cleared = account.clearLimitRecord(trimmed);
        if (cleared) {
            source.sendSuccess(() -> Component.translatable("nekoshop.cmd.resetlimit_single",
                    account.displayLabel(), trimmed).withStyle(ChatFormatting.GREEN), true);
        } else {
            source.sendSuccess(() -> Component.translatable("nekoshop.cmd.resetlimit_none",
                    account.displayLabel(), trimmed).withStyle(ChatFormatting.GRAY), false);
        }
        return 1;
    }

    private static int resetAllGlobalLimits(CommandSourceStack source) {
        int cleared = GlobalShopData.get(source.getServer()).clearAllLimitRecords();
        source.sendSuccess(() -> Component.translatable("nekoshop.cmd.resetlimit_global_all", cleared)
                .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int resetSingleGlobalLimit(CommandSourceStack source, String key) {
        String trimmed = key == null ? "" : key.trim();
        boolean cleared = GlobalShopData.get(source.getServer()).clearLimitRecord(trimmed);
        if (cleared) {
            source.sendSuccess(() -> Component.translatable("nekoshop.cmd.resetlimit_global_single", trimmed)
                    .withStyle(ChatFormatting.GREEN), true);
        } else {
            source.sendSuccess(() -> Component.translatable("nekoshop.cmd.resetlimit_global_none", trimmed)
                    .withStyle(ChatFormatting.GRAY), false);
        }
        return 1;
    }
}
