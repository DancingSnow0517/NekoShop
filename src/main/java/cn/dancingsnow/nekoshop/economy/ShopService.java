package cn.dancingsnow.nekoshop.economy;

import cn.dancingsnow.nekoshop.config.NekoShopConfig;
import cn.dancingsnow.nekoshop.integration.ModIntegrations;
import com.google.common.math.LongMath;
import cn.dancingsnow.nekoshop.data.ItemRequirement;
import cn.dancingsnow.nekoshop.data.OfferGroup;
import cn.dancingsnow.nekoshop.data.OfferRules;
import cn.dancingsnow.nekoshop.data.PhysicalCoinEntry;
import cn.dancingsnow.nekoshop.data.ShopCategory;
import cn.dancingsnow.nekoshop.data.ShopDataManager;
import cn.dancingsnow.nekoshop.data.ShopOffer;
import cn.dancingsnow.nekoshop.data.ShopTextUtil;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class ShopService {

    public record ActionResult(boolean success, Component message) {
        public static ActionResult ok(Component msg) {
            return new ActionResult(true, msg);
        }

        public static ActionResult fail(Component msg) {
            return new ActionResult(false, msg);
        }
    }

    public record OfferRuntimeState(
            boolean unlocked,
            String lockReasonKey,
            int usedCount,
            int maxUses,
            long secondsUntilReset,
            long cooldownRemainingSec,
            boolean effectiveTeamScope,
            boolean hasGroupLimit,
            int groupUsedCount,
            int groupMaxUses,
            long groupSecondsUntilReset,
            long groupCooldownRemainingSec,
            boolean groupEffectiveTeamScope,
            boolean accountAllowed,
            long nextCurrencyCost
    ) {
        public boolean hasOfferLimit() {
            return maxUses > 0;
        }

        public boolean hasLimit() {
            return hasOfferLimit() || (hasGroupLimit && groupMaxUses > 0);
        }

        public int offerRemainingUses() {
            return hasOfferLimit() ? Math.max(0, maxUses - usedCount) : Integer.MAX_VALUE;
        }

        public int groupRemainingUses() {
            return hasGroupLimit && groupMaxUses > 0 ? Math.max(0, groupMaxUses - groupUsedCount) : Integer.MAX_VALUE;
        }

        public int remainingUses() {
            return hasLimit() ? Math.min(offerRemainingUses(), groupRemainingUses()) : Integer.MAX_VALUE;
        }

        public long effectiveCooldownRemainingSec() {
            return Math.max(cooldownRemainingSec, groupCooldownRemainingSec);
        }

        public boolean isSoldOut() {
            return hasLimit() && remainingUses() <= 0;
        }
    }

    private ShopService() {
    }

    public static long getAccountBalance(ServerPlayer player, AccountType accountType, @Nullable ModIntegrations.TeamInfo teamInfo) {
        if (accountType == AccountType.TEAM && teamInfo != null) {
            return ModIntegrations.getTeamBalance(teamInfo.teamId());
        }
        return PlayerShopCapability.get(player).getBalance();
    }

    public static long addAccountBalance(ServerPlayer player, AccountType accountType, @Nullable ModIntegrations.TeamInfo teamInfo, long amount) {
        if (accountType == AccountType.TEAM && teamInfo != null) {
            return ModIntegrations.addTeamBalance(teamInfo.teamId(), amount);
        }
        return PlayerShopCapability.get(player).addBalance(amount);
    }

    public static boolean subtractAccountBalance(ServerPlayer player, AccountType accountType, @Nullable ModIntegrations.TeamInfo teamInfo, long amount) {
        if (accountType == AccountType.TEAM && teamInfo != null) {
            return ModIntegrations.subtractTeamBalance(teamInfo.teamId(), amount);
        }
        return PlayerShopCapability.get(player).subtractBalance(amount);
    }

    private static String offerLimitKey(ShopOffer offer) {
        return offer.id().toString();
    }

    private static String groupLimitKey(OfferGroup group) {
        return "group:" + group.id();
    }

    @Nullable
    private static LimitRecord readLimitRecord(OfferRules.LimitScope scope,
                                               String entryKey,
                                               ServerPlayer player,
                                               @Nullable ModIntegrations.TeamInfo teamInfo) {
        return switch (scope) {
            case GLOBAL -> GlobalShopData.get(player.server).getLimitRecord(entryKey);
            case TEAM -> teamInfo != null
                    ? ModIntegrations.getTeamLimitRecord(teamInfo.teamId(), entryKey)
                    : PlayerShopCapability.get(player).getLimitRecord(entryKey);
            case PLAYER, NONE -> PlayerShopCapability.get(player).getLimitRecord(entryKey);
        };
    }

    private static void updateLimitRecord(OfferRules.LimitScope scope,
                                          String entryKey,
                                          OfferRules.ResetPolicy resetPolicy,
                                          long resetIntervalSeconds,
                                          boolean alignFixedResetWindow,
                                          int mcDayInterval,
                                          boolean hasUsageLimit,
                                          int quantity,
                                          long nowSec,
                                          long worldDayTime,
                                          ServerPlayer player,
                                          @Nullable ModIntegrations.TeamInfo teamInfo) {
        switch (scope) {
            case GLOBAL -> {
                GlobalShopData globalData = GlobalShopData.get(player.server);
                LimitRecord rec = globalData.getOrCreateLimitRecord(entryKey);
                refreshRecordWindowForWrite(resetPolicy, resetIntervalSeconds, alignFixedResetWindow,
                        mcDayInterval, rec, nowSec, worldDayTime);
                if (hasUsageLimit) {
                    rec.setUsedCount(rec.getUsedCount() + quantity);
                }
                rec.setLastUsedEpochSec(nowSec);
                globalData.touch();
            }
            case TEAM -> {
                if (teamInfo != null) {
                    LimitRecord rec = ModIntegrations.getTeamLimitRecord(teamInfo.teamId(), entryKey);
                    if (rec == null) {
                        rec = new LimitRecord();
                    }
                    refreshRecordWindowForWrite(resetPolicy, resetIntervalSeconds, alignFixedResetWindow,
                            mcDayInterval, rec, nowSec, worldDayTime);
                    if (hasUsageLimit) {
                        rec.setUsedCount(rec.getUsedCount() + quantity);
                    }
                    rec.setLastUsedEpochSec(nowSec);
                    ModIntegrations.saveTeamLimitRecord(teamInfo.teamId(), entryKey, rec);
                } else {
                    LimitRecord rec = PlayerShopCapability.get(player).getOrCreateLimitRecord(entryKey);
                    refreshRecordWindowForWrite(resetPolicy, resetIntervalSeconds, alignFixedResetWindow,
                            mcDayInterval, rec, nowSec, worldDayTime);
                    if (hasUsageLimit) {
                        rec.setUsedCount(rec.getUsedCount() + quantity);
                    }
                    rec.setLastUsedEpochSec(nowSec);
                }
            }
            case PLAYER, NONE -> {
                LimitRecord rec = PlayerShopCapability.get(player).getOrCreateLimitRecord(entryKey);
                refreshRecordWindowForWrite(resetPolicy, resetIntervalSeconds, alignFixedResetWindow,
                        mcDayInterval, rec, nowSec, worldDayTime);
                if (hasUsageLimit) {
                    rec.setUsedCount(rec.getUsedCount() + quantity);
                }
                rec.setLastUsedEpochSec(nowSec);
            }
        }
    }

    public static OfferRuntimeState evaluateOfferState(ServerPlayer player,
                                                       ShopOffer offer,
                                                       AccountType activeAccount,
                                                       @Nullable ModIntegrations.TeamInfo teamInfo) {
        MinecraftServer server = player.server;
        PlayerShopData playerData = PlayerShopCapability.get(player);
        OfferRules rules = offer.rules();

        ShopCategory cat = ShopDataManager.get().getCategory(offer.categoryId());
        String lockKey = "";
        if (cat != null) {
            lockKey = checkUnlock(player, cat.requiredAdvancement(), cat.minPermissionLevel(), List.of());
        }
        if (lockKey.isEmpty()) {
            lockKey = checkUnlock(player, rules.requiredAdvancement(), rules.minPermissionLevel(), rules.allowedDimensions());
        }
        if (lockKey.isEmpty() && rules.requireUnlock()) {
            ResourceLocation unlockKey = rules.resolveUnlockKey(offer.id());
            if (!playerData.isUnlocked(unlockKey)) {
                lockKey = "nekoshop.lock.require_unlock";
            }
        }
        if (lockKey.isEmpty() && rules.requiredFtbQuest() != null) {
            if (!ModIntegrations.isQuestCompleted(player, rules.requiredFtbQuest())) {
                lockKey = "nekoshop.lock.ftb_quest";
            }
        }
        boolean unlocked = lockKey.isEmpty();

        boolean accountAllowed = switch (rules.accountPolicy()) {
            case ANY -> activeAccount == AccountType.PERSONAL || teamInfo != null;
            case PERSONAL_ONLY -> activeAccount == AccountType.PERSONAL;
            case TEAM_ONLY -> activeAccount == AccountType.TEAM && teamInfo != null;
        };

        long nowSec = Instant.now().getEpochSecond();
        long worldDayTime = server.overworld().getDayTime();

        // Offer-level limit & cooldown
        LimitRecord record = (rules.hasUsageLimit() || rules.cooldownSeconds() > 0L)
                ? readLimitRecord(rules.limitScope(), offerLimitKey(offer), player, teamInfo)
                : null;
        int used = 0;
        long secUntilReset = -1L;
        long cooldownRem = 0L;

        if (record != null) {
            used = isResetExpired(rules.resetPolicy(), rules.resetIntervalSeconds(), rules.alignFixedResetWindow(),
                    rules.mcDayInterval(), record, nowSec, worldDayTime) ? 0 : record.getUsedCount();
            if (rules.cooldownSeconds() > 0L && record.getLastUsedEpochSec() > 0L) {
                long elapsed = nowSec - record.getLastUsedEpochSec();
                if (elapsed < rules.cooldownSeconds()) {
                    cooldownRem = rules.cooldownSeconds() - elapsed;
                }
            }
        }
        if (rules.hasUsageLimit()) {
            secUntilReset = computeSecondsUntilReset(rules.resetPolicy(), rules.resetIntervalSeconds(),
                    rules.alignFixedResetWindow(), rules.mcDayInterval(), record, used, nowSec, worldDayTime);
        }
        boolean effectiveTeamScope = rules.limitScope() == OfferRules.LimitScope.TEAM && teamInfo != null;

        // Group-level shared limit & cooldown
        boolean hasGroupLimit = false;
        int groupUsed = 0;
        int groupMaxUses = 0;
        long groupSecUntilReset = -1L;
        long groupCooldownRem = 0L;
        boolean groupEffectiveTeamScope = false;

        OfferGroup group = offer.groupId() != null ? ShopDataManager.get().getGroup(offer.groupId()) : null;
        if (group != null && (group.hasUsageLimit() || group.cooldownSeconds() > 0L)) {
            LimitRecord groupRec = readLimitRecord(group.limitScope(), groupLimitKey(group), player, teamInfo);
            if (groupRec != null) {
                groupUsed = isResetExpired(group.resetPolicy(), group.resetIntervalSeconds(), group.alignFixedResetWindow(),
                        group.mcDayInterval(), groupRec, nowSec, worldDayTime) ? 0 : groupRec.getUsedCount();
                if (group.cooldownSeconds() > 0L && groupRec.getLastUsedEpochSec() > 0L) {
                    long elapsed = nowSec - groupRec.getLastUsedEpochSec();
                    if (elapsed < group.cooldownSeconds()) {
                        groupCooldownRem = group.cooldownSeconds() - elapsed;
                    }
                }
            }
            if (group.hasUsageLimit()) {
                hasGroupLimit = true;
                groupMaxUses = group.maxUses();
                groupSecUntilReset = computeSecondsUntilReset(group.resetPolicy(), group.resetIntervalSeconds(),
                        group.alignFixedResetWindow(), group.mcDayInterval(), groupRec, groupUsed, nowSec, worldDayTime);
            }
            groupEffectiveTeamScope = group.limitScope() == OfferRules.LimitScope.TEAM && teamInfo != null;
        }

        int scalingUsed = rules.hasUsageLimit() ? used : (hasGroupLimit ? groupUsed : used);
        long nextCost = offer.currencyInput() > 0L
                ? rules.priceScaling().computeSingleCost(offer.currencyInput(), scalingUsed)
                : 0L;

        return new OfferRuntimeState(
                unlocked,
                lockKey,
                used,
                rules.hasUsageLimit() ? rules.maxUses() : 0,
                secUntilReset,
                cooldownRem,
                effectiveTeamScope,
                hasGroupLimit,
                groupUsed,
                groupMaxUses,
                groupSecUntilReset,
                groupCooldownRem,
                groupEffectiveTeamScope,
                accountAllowed,
                nextCost
        );
    }

    private static String checkUnlock(ServerPlayer player,
                                      @Nullable ResourceLocation reqAdv,
                                      int minPerm,
                                      List<ResourceLocation> allowedDims) {
        if (minPerm > 0 && !player.hasPermissions(minPerm)) {
            return "nekoshop.lock.permission";
        }
        if (reqAdv != null) {
            Advancement adv = player.server.getAdvancements().getAdvancement(reqAdv);
            if (adv == null || !player.getAdvancements().getOrStartProgress(adv).isDone()) {
                return "nekoshop.lock.advancement";
            }
        }
        if (!allowedDims.isEmpty()) {
            ResourceLocation dim = player.level().dimension().location();
            if (!allowedDims.contains(dim)) {
                return "nekoshop.lock.dimension";
            }
        }
        return "";
    }

    private static long rollingIntervalSeconds(OfferRules.ResetPolicy resetPolicy, long resetIntervalSeconds) {
        return switch (resetPolicy) {
            case INTERVAL -> Math.max(1L, resetIntervalSeconds);
            case DAILY -> 86_400L;
            case WEEKLY -> 7L * 86_400L;
            case MONTHLY -> 30L * 86_400L;
            case NEVER, MC_DAY -> 0L;
        };
    }

    private static boolean isResetExpired(OfferRules.ResetPolicy resetPolicy,
                                          long resetIntervalSeconds,
                                          boolean alignFixedResetWindow,
                                          int mcDayInterval,
                                          LimitRecord rec,
                                          long nowSec,
                                          long worldDayTime) {
        if (rec.getUsedCount() <= 0) {
            return false;
        }
        if (resetPolicy == OfferRules.ResetPolicy.NEVER) {
            return false;
        }
        if (resetPolicy == OfferRules.ResetPolicy.MC_DAY) {
            int step = Math.max(1, mcDayInterval);
            if (alignFixedResetWindow) {
                long currentMcDay = worldDayTime / 24000L;
                long bucketStart = (currentMcDay / step) * step;
                return rec.getWindowStartMcDay() != bucketStart;
            } else {
                long startTick = rec.getWindowStartMcDay();
                return startTick < 0L || worldDayTime < startTick || worldDayTime >= startTick + step * 24000L;
            }
        }
        if (!alignFixedResetWindow) {
            long interval = rollingIntervalSeconds(resetPolicy, resetIntervalSeconds);
            return nowSec >= rec.getWindowStartEpochSec() + interval;
        }
        return switch (resetPolicy) {
            case INTERVAL -> {
                long interval = Math.max(1L, resetIntervalSeconds);
                long currentBucketStart = (nowSec / interval) * interval;
                yield rec.getWindowStartEpochSec() != currentBucketStart;
            }
            case DAILY -> rec.getWindowStartEpochSec() != startOfTodayEpochSec();
            case WEEKLY -> rec.getWindowStartEpochSec() != startOfWeekEpochSec();
            case MONTHLY -> rec.getWindowStartEpochSec() != startOfMonthEpochSec();
            default -> false;
        };
    }

    private static long computeSecondsUntilReset(OfferRules.ResetPolicy resetPolicy,
                                                 long resetIntervalSeconds,
                                                 boolean alignFixedResetWindow,
                                                 int mcDayInterval,
                                                 @Nullable LimitRecord rec,
                                                 int effectiveUsed,
                                                 long nowSec,
                                                 long worldDayTime) {
        if (resetPolicy == OfferRules.ResetPolicy.NEVER) {
            return -1L;
        }
        if (resetPolicy == OfferRules.ResetPolicy.MC_DAY) {
            int step = Math.max(1, mcDayInterval);
            if (alignFixedResetWindow) {
                long currentMcDay = worldDayTime / 24000L;
                long nextResetDay = ((currentMcDay / step) + 1L) * step;
                long remainingTicks = Math.max(0L, nextResetDay * 24000L - worldDayTime);
                return remainingTicks / 20L;
            } else if (rec != null && effectiveUsed > 0 && rec.getWindowStartMcDay() >= 0L) {
                long remainingTicks = Math.max(0L, (rec.getWindowStartMcDay() + step * 24000L) - worldDayTime);
                return remainingTicks / 20L;
            } else {
                return (step * 24000L) / 20L;
            }
        }
        if (!alignFixedResetWindow) {
            long interval = rollingIntervalSeconds(resetPolicy, resetIntervalSeconds);
            if (rec != null && effectiveUsed > 0) {
                return Math.max(0L, (rec.getWindowStartEpochSec() + interval) - nowSec);
            }
            return interval;
        }
        return switch (resetPolicy) {
            case INTERVAL -> {
                long interval = Math.max(1L, resetIntervalSeconds);
                long nextWindow = ((nowSec / interval) + 1L) * interval;
                yield Math.max(0L, nextWindow - nowSec);
            }
            case DAILY -> Math.max(0L, startOfTomorrowEpochSec() - nowSec);
            case WEEKLY -> Math.max(0L, startOfNextWeekEpochSec() - nowSec);
            case MONTHLY -> Math.max(0L, startOfNextMonthEpochSec() - nowSec);
            default -> -1L;
        };
    }

    private static long startOfTodayEpochSec() {
        ZoneId zone = ZoneId.systemDefault();
        return LocalDate.now(zone).atStartOfDay(zone).toEpochSecond();
    }

    private static long startOfTomorrowEpochSec() {
        ZoneId zone = ZoneId.systemDefault();
        return LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toEpochSecond();
    }

    private static long startOfWeekEpochSec() {
        ZoneId zone = ZoneId.systemDefault();
        return LocalDate.now(zone).with(DayOfWeek.MONDAY).atStartOfDay(zone).toEpochSecond();
    }

    private static long startOfNextWeekEpochSec() {
        ZoneId zone = ZoneId.systemDefault();
        return LocalDate.now(zone).with(DayOfWeek.MONDAY).plusWeeks(1).atStartOfDay(zone).toEpochSecond();
    }

    private static long startOfMonthEpochSec() {
        ZoneId zone = ZoneId.systemDefault();
        return LocalDate.now(zone).withDayOfMonth(1).atStartOfDay(zone).toEpochSecond();
    }

    private static long startOfNextMonthEpochSec() {
        ZoneId zone = ZoneId.systemDefault();
        return LocalDate.now(zone).withDayOfMonth(1).plusMonths(1).atStartOfDay(zone).toEpochSecond();
    }

    private static void refreshRecordWindowForWrite(OfferRules.ResetPolicy resetPolicy,
                                                    long resetIntervalSeconds,
                                                    boolean alignFixedResetWindow,
                                                    int mcDayInterval,
                                                    LimitRecord rec,
                                                    long nowSec,
                                                    long worldDayTime) {
        if (isResetExpired(resetPolicy, resetIntervalSeconds, alignFixedResetWindow, mcDayInterval, rec, nowSec, worldDayTime)) {
            rec.setUsedCount(0);
        }
        if (resetPolicy == OfferRules.ResetPolicy.NEVER) {
            return;
        }
        if (resetPolicy == OfferRules.ResetPolicy.MC_DAY) {
            if (alignFixedResetWindow) {
                long currentMcDay = worldDayTime / 24000L;
                int step = Math.max(1, mcDayInterval);
                rec.setWindowStartMcDay((currentMcDay / step) * step);
            } else if (rec.getUsedCount() == 0) {
                rec.setWindowStartMcDay(worldDayTime);
            }
            return;
        }
        if (!alignFixedResetWindow) {
            if (rec.getUsedCount() == 0) {
                rec.setWindowStartEpochSec(nowSec);
            }
            return;
        }
        switch (resetPolicy) {
            case INTERVAL -> {
                long interval = Math.max(1L, resetIntervalSeconds);
                rec.setWindowStartEpochSec((nowSec / interval) * interval);
            }
            case DAILY -> rec.setWindowStartEpochSec(startOfTodayEpochSec());
            case WEEKLY -> rec.setWindowStartEpochSec(startOfWeekEpochSec());
            case MONTHLY -> rec.setWindowStartEpochSec(startOfMonthEpochSec());
            default -> {
            }
        }
    }

    public static ActionResult executeOffer(ServerPlayer player,
                                            ResourceLocation offerId,
                                            AccountType accountType,
                                            int requestedQuantity) {
        ShopOffer offer = ShopDataManager.get().getOffer(offerId);
        if (offer == null || !offer.enabled()) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.offer_not_found"));
        }

        OfferRules rules = offer.rules();
        int quantity = rules.allowBulk()
                ? Math.max(1, Math.min(requestedQuantity, rules.maxPerTransaction()))
                : 1;

        MinecraftServer server = player.server;
        PlayerShopCapability.get(player).ensureInitialBalance();

        Optional<ModIntegrations.TeamInfo> optTeam = ModIntegrations.getTeamInfo(player);
        ModIntegrations.TeamInfo teamInfo = optTeam.orElse(null);

        OfferRuntimeState state = evaluateOfferState(player, offer, accountType, teamInfo);
        if (!state.unlocked()) {
            Component lockMsg = !ShopTextUtil.isEmpty(rules.lockHint())
                    ? rules.lockHint()
                    : Component.translatable(state.lockReasonKey());
            return ActionResult.fail(lockMsg);
        }
        if (!state.accountAllowed()) {
            if (rules.accountPolicy() == OfferRules.AccountPolicy.TEAM_ONLY) {
                return ActionResult.fail(Component.translatable("nekoshop.msg.team_account_required"));
            }
            if (rules.accountPolicy() == OfferRules.AccountPolicy.PERSONAL_ONLY) {
                return ActionResult.fail(Component.translatable("nekoshop.msg.personal_account_required"));
            }
            return ActionResult.fail(Component.translatable("nekoshop.msg.no_team"));
        }
        if (accountType == AccountType.TEAM && teamInfo == null) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.no_team"));
        }
        if (state.effectiveCooldownRemainingSec() > 0L) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.cooldown", state.effectiveCooldownRemainingSec()));
        }
        if (state.hasLimit() && state.remainingUses() < quantity) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.limit_reached", state.remainingUses()));
        }

        // 1. Validate currency input (with price scaling)
        long totalCurrencyCost = 0L;
        if (offer.currencyInput() > 0L) {
            int scalingUsed = state.hasOfferLimit() ? state.usedCount()
                    : (state.hasGroupLimit() ? state.groupUsedCount() : state.usedCount());
            try {
                totalCurrencyCost = rules.priceScaling().computeTotalCost(offer.currencyInput(), scalingUsed, quantity);
            } catch (ArithmeticException overflow) {
                return ActionResult.fail(Component.translatable("nekoshop.msg.amount_overflow"));
            }
            if (getAccountBalance(player, accountType, teamInfo) < totalCurrencyCost) {
                return ActionResult.fail(Component.translatable("nekoshop.msg.insufficient_balance",
                        NekoShopConfig.formatCurrency(totalCurrencyCost)));
            }
        }

        // 2. Plan item input deductions atomically
        Inventory inv = player.getInventory();
        int[] reserved = new int[36];
        for (ItemRequirement req : offer.itemInputs()) {
            long neededLong = (long) req.count() * quantity;
            if (neededLong > Integer.MAX_VALUE) {
                return ActionResult.fail(Component.translatable("nekoshop.msg.insufficient_items", req.getShortLabel()));
            }
            int needed = (int) neededLong;
            for (int slot = 0; slot < 36 && needed > 0; slot++) {
                ItemStack stack = inv.getItem(slot);
                int available = stack.getCount() - reserved[slot];
                if (available > 0 && req.matches(stack)) {
                    int take = Math.min(available, needed);
                    reserved[slot] += take;
                    needed -= take;
                }
            }
            if (needed > 0) {
                return ActionResult.fail(Component.translatable("nekoshop.msg.insufficient_items", req.getShortLabel()));
            }
        }

        // 3. Build output item stacks and verify inventory space
        List<ItemStack> rewardStacks = new ArrayList<>();
        for (ShopOffer.ItemReward reward : offer.itemOutputs()) {
            rewardStacks.addAll(reward.createStacks(quantity));
        }
        if (!rules.dropOverflow() && !rewardStacks.isEmpty()) {
            if (!canFitAllStacksAfterRemoval(inv, reserved, rewardStacks)) {
                return ActionResult.fail(Component.translatable("nekoshop.msg.inventory_full"));
            }
        }

        // 4. Commit atomically
        if (totalCurrencyCost > 0L) {
            subtractAccountBalance(player, accountType, teamInfo, totalCurrencyCost);
        }
        for (int slot = 0; slot < 36; slot++) {
            if (reserved[slot] > 0) {
                inv.getItem(slot).shrink(reserved[slot]);
                if (inv.getItem(slot).isEmpty()) {
                    inv.setItem(slot, ItemStack.EMPTY);
                }
            }
        }
        if (offer.currencyOutput() > 0L) {
            long rewardAmount = Math.min(
                    NekoShopConfig.getMaxBalance(),
                    LongMath.saturatedMultiply(offer.currencyOutput(), quantity)
            );
            addAccountBalance(player, accountType, teamInfo, rewardAmount);
        }
        for (ItemStack rewardStack : rewardStacks) {
            giveOrDrop(player, rewardStack);
        }

        // 5. Update offer & group limit / cooldown records in their respective scoped storage
        OfferGroup group = offer.groupId() != null ? ShopDataManager.get().getGroup(offer.groupId()) : null;
        boolean needOfferRecord = rules.hasUsageLimit() || rules.cooldownSeconds() > 0L;
        boolean needGroupRecord = group != null && (group.hasUsageLimit() || group.cooldownSeconds() > 0L);
        if (needOfferRecord || needGroupRecord) {
            long nowSec = Instant.now().getEpochSecond();
            long worldDayTime = server.overworld().getDayTime();
            if (needOfferRecord) {
                updateLimitRecord(rules.limitScope(), offerLimitKey(offer),
                        rules.resetPolicy(), rules.resetIntervalSeconds(),
                        rules.alignFixedResetWindow(), rules.mcDayInterval(),
                        rules.hasUsageLimit(), quantity, nowSec, worldDayTime, player, teamInfo);
            }
            if (needGroupRecord) {
                updateLimitRecord(group.limitScope(), groupLimitKey(group),
                        group.resetPolicy(), group.resetIntervalSeconds(),
                        group.alignFixedResetWindow(), group.mcDayInterval(),
                        group.hasUsageLimit(), quantity, nowSec, worldDayTime, player, teamInfo);
            }
        }

        player.inventoryMenu.broadcastChanges();
        return ActionResult.ok(Component.translatable("nekoshop.msg.trade_success", offer.getResolvedTitleComponent(), quantity));
    }

    public static ActionResult withdrawCoin(ServerPlayer player,
                                            AccountType accountType,
                                            int coinIndex,
                                            int count) {
        if (count <= 0) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.invalid_amount"));
        }
        List<PhysicalCoinEntry> coins = ShopDataManager.get().getPhysicalCoins();
        if (coinIndex < 0 || coinIndex >= coins.size()) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.invalid_coin_item"));
        }
        PhysicalCoinEntry coin = coins.get(coinIndex);
        if (!coin.allowWithdraw()) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.withdraw_disabled"));
        }

        ModIntegrations.TeamInfo teamInfo = null;
        if (accountType == AccountType.TEAM) {
            Optional<ModIntegrations.TeamInfo> optTeam = ModIntegrations.getTeamInfo(player);
            if (optTeam.isEmpty()) {
                return ActionResult.fail(Component.translatable("nekoshop.msg.no_team"));
            }
            if (!optTeam.get().canWithdraw()) {
                return ActionResult.fail(Component.translatable("nekoshop.msg.team_withdraw_denied"));
            }
            teamInfo = optTeam.get();
        }

        int clampedCount = Math.min(count, 2304);
        long baseCost;
        try {
            baseCost = Math.multiplyExact(coin.value(), (long) clampedCount);
        } catch (ArithmeticException ex) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.amount_overflow"));
        }
        long tax = (long) Math.ceil(baseCost * NekoShopConfig.getWithdrawTaxRate());
        long totalCost = baseCost + tax;

        PlayerShopCapability.get(player).ensureInitialBalance();
        if (getAccountBalance(player, accountType, teamInfo) < totalCost) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.insufficient_balance",
                    NekoShopConfig.formatCurrency(totalCost)));
        }

        List<ItemStack> stacks = buildStacksForCoin(coin, clampedCount);
        if (stacks.isEmpty()) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.invalid_coin_item"));
        }
        if (!canFitAllStacksAfterRemoval(player.getInventory(), new int[36], stacks)) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.inventory_full"));
        }

        subtractAccountBalance(player, accountType, teamInfo, totalCost);
        for (ItemStack s : stacks) {
            giveOrDrop(player, s);
        }
        player.inventoryMenu.broadcastChanges();
        return ActionResult.ok(Component.translatable("nekoshop.msg.withdraw_success",
                NekoShopConfig.formatCurrency(baseCost)));
    }

    public static ActionResult withdrawSmartAmount(ServerPlayer player,
                                                   AccountType accountType,
                                                   long desiredAmount) {
        if (desiredAmount <= 0L) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.invalid_amount"));
        }
        List<PhysicalCoinEntry> coins = ShopDataManager.get().getWithdrawableCoinsDescending();
        if (coins.isEmpty()) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.withdraw_disabled"));
        }

        ModIntegrations.TeamInfo teamInfo = null;
        if (accountType == AccountType.TEAM) {
            Optional<ModIntegrations.TeamInfo> optTeam = ModIntegrations.getTeamInfo(player);
            if (optTeam.isEmpty()) {
                return ActionResult.fail(Component.translatable("nekoshop.msg.no_team"));
            }
            if (!optTeam.get().canWithdraw()) {
                return ActionResult.fail(Component.translatable("nekoshop.msg.team_withdraw_denied"));
            }
            teamInfo = optTeam.get();
        }

        long remaining = desiredAmount;
        long actualValue = 0L;
        List<ItemStack> stacks = new ArrayList<>();
        for (PhysicalCoinEntry coin : coins) {
            if (remaining >= coin.value()) {
                long num = Math.min(remaining / coin.value(), 2304L);
                if (num > 0L) {
                    stacks.addAll(buildStacksForCoin(coin, (int) num));
                    long val = num * coin.value();
                    actualValue += val;
                    remaining -= val;
                }
            }
        }
        if (actualValue <= 0L || stacks.isEmpty()) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.amount_too_small"));
        }

        long tax = (long) Math.ceil(actualValue * NekoShopConfig.getWithdrawTaxRate());
        long totalCost = actualValue + tax;

        PlayerShopCapability.get(player).ensureInitialBalance();
        if (getAccountBalance(player, accountType, teamInfo) < totalCost) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.insufficient_balance",
                    NekoShopConfig.formatCurrency(totalCost)));
        }
        if (!canFitAllStacksAfterRemoval(player.getInventory(), new int[36], stacks)) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.inventory_full"));
        }

        subtractAccountBalance(player, accountType, teamInfo, totalCost);
        for (ItemStack s : stacks) {
            giveOrDrop(player, s);
        }
        player.inventoryMenu.broadcastChanges();
        return ActionResult.ok(Component.translatable("nekoshop.msg.withdraw_success",
                NekoShopConfig.formatCurrency(actualValue)));
    }

    public static AccountType resolvePreferredAccount(ServerPlayer player) {
        AccountType preferred = PlayerShopCapability.get(player).getPreferredAccount();
        if (preferred == AccountType.TEAM
                && NekoShopConfig.ENABLE_TEAM_ACCOUNT.get()
                && ModIntegrations.getTeamInfo(player).isPresent()) {
            return AccountType.TEAM;
        }
        return AccountType.PERSONAL;
    }

    public static ActionResult depositSingleStack(ServerPlayer player, AccountType accountType, ItemStack stack) {
        if (stack.isEmpty()) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.no_coin_in_slot"));
        }
        PhysicalCoinEntry match = ShopDataManager.get().findPhysicalCoin(stack);
        if (match == null || !match.allowDeposit()) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.not_a_coin"));
        }

        ModIntegrations.TeamInfo teamInfo = null;
        if (accountType == AccountType.TEAM) {
            Optional<ModIntegrations.TeamInfo> optTeam = ModIntegrations.getTeamInfo(player);
            if (optTeam.isEmpty()) {
                return ActionResult.fail(Component.translatable("nekoshop.msg.no_team"));
            }
            teamInfo = optTeam.get();
        }

        long gross = match.value() * stack.getCount();
        long tax = (long) Math.floor(gross * NekoShopConfig.getDepositTaxRate());
        long net = Math.max(1L, gross - tax);

        PlayerShopCapability.get(player).ensureInitialBalance();
        long added = addAccountBalance(player, accountType, teamInfo, net);
        if (added <= 0L) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.balance_maxed"));
        }
        stack.setCount(0);
        String msgKey = accountType == AccountType.TEAM
                ? "nekoshop.msg.deposit_success_team"
                : "nekoshop.msg.deposit_success_personal";
        return ActionResult.ok(Component.translatable(msgKey,
                NekoShopConfig.formatCurrency(added)));
    }

    public static ActionResult depositAllFromInventory(ServerPlayer player, AccountType accountType) {
        ModIntegrations.TeamInfo teamInfo = null;
        if (accountType == AccountType.TEAM) {
            Optional<ModIntegrations.TeamInfo> optTeam = ModIntegrations.getTeamInfo(player);
            if (optTeam.isEmpty()) {
                return ActionResult.fail(Component.translatable("nekoshop.msg.no_team"));
            }
            teamInfo = optTeam.get();
        }

        PlayerShopCapability.get(player).ensureInitialBalance();

        Inventory inv = player.getInventory();
        long totalAdded = 0L;

        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inv.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            PhysicalCoinEntry match = ShopDataManager.get().findPhysicalCoin(stack);
            if (match == null || !match.allowDeposit()) {
                continue;
            }
            long gross = match.value() * stack.getCount();
            long tax = (long) Math.floor(gross * NekoShopConfig.getDepositTaxRate());
            long net = Math.max(1L, gross - tax);
            long added = addAccountBalance(player, accountType, teamInfo, net);
            if (added > 0L) {
                inv.setItem(slot, ItemStack.EMPTY);
                totalAdded += added;
            }
        }

        if (totalAdded <= 0L) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.no_coins_in_inventory"));
        }
        player.inventoryMenu.broadcastChanges();
        String msgKey = accountType == AccountType.TEAM
                ? "nekoshop.msg.deposit_success_team"
                : "nekoshop.msg.deposit_success_personal";
        return ActionResult.ok(Component.translatable(msgKey,
                NekoShopConfig.formatCurrency(totalAdded)));
    }

    public static ActionResult transferBetweenAccounts(ServerPlayer player,
                                                       boolean personalToTeam,
                                                       long amount) {
        if (amount <= 0L) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.invalid_amount"));
        }
        Optional<ModIntegrations.TeamInfo> optTeam = ModIntegrations.getTeamInfo(player);
        if (optTeam.isEmpty()) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.no_team"));
        }
        ModIntegrations.TeamInfo team = optTeam.get();
        if (!personalToTeam && !team.canWithdraw()) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.team_withdraw_denied"));
        }

        PlayerShopData playerData = PlayerShopCapability.get(player);
        playerData.ensureInitialBalance();

        long fromBalance = personalToTeam ? playerData.getBalance() : ModIntegrations.getTeamBalance(team.teamId());
        long toBalance = personalToTeam ? ModIntegrations.getTeamBalance(team.teamId()) : playerData.getBalance();

        if (fromBalance < amount) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.insufficient_balance",
                    NekoShopConfig.formatCurrency(amount)));
        }
        long maxBalance = NekoShopConfig.getMaxBalance();
        if (toBalance >= maxBalance || amount > maxBalance - toBalance) {
            return ActionResult.fail(Component.translatable("nekoshop.msg.balance_maxed"));
        }

        if (personalToTeam) {
            playerData.subtractBalance(amount);
            ModIntegrations.addTeamBalance(team.teamId(), amount);
        } else {
            ModIntegrations.subtractTeamBalance(team.teamId(), amount);
            playerData.addBalance(amount);
        }
        return ActionResult.ok(Component.translatable(
                personalToTeam ? "nekoshop.msg.transfer_to_team_ok" : "nekoshop.msg.transfer_to_personal_ok",
                NekoShopConfig.formatCurrency(amount)
        ));
    }

    public static int countMatchingItems(Inventory inv, ItemRequirement req) {
        int total = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && req.matches(s)) {
                total += s.getCount();
            }
        }
        return total;
    }

    private static List<ItemStack> buildStacksForCoin(PhysicalCoinEntry coin, int totalCount) {
        ItemStack template = coin.createStack(1);
        if (template.isEmpty()) {
            return List.of();
        }
        int maxStack = Math.max(1, template.getMaxStackSize());
        List<ItemStack> result = new ArrayList<>();
        int rem = totalCount;
        while (rem > 0) {
            int take = Math.min(maxStack, rem);
            ItemStack s = template.copy();
            s.setCount(take);
            result.add(s);
            rem -= take;
        }
        return result;
    }

    private static boolean canFitAllStacksAfterRemoval(Inventory inv, int[] reserved, List<ItemStack> toInsert) {
        NonNullList<ItemStack> sim = NonNullList.withSize(36, ItemStack.EMPTY);
        for (int i = 0; i < 36; i++) {
            ItemStack cur = inv.getItem(i);
            if (!cur.isEmpty()) {
                int left = cur.getCount() - reserved[i];
                if (left > 0) {
                    ItemStack copy = cur.copy();
                    copy.setCount(left);
                    sim.set(i, copy);
                }
            }
        }
        for (ItemStack raw : toInsert) {
            if (raw.isEmpty()) {
                continue;
            }
            ItemStack inserting = raw.copy();
            int maxStack = inserting.getMaxStackSize();
            for (int i = 0; i < 36 && !inserting.isEmpty(); i++) {
                ItemStack slotStack = sim.get(i);
                if (!slotStack.isEmpty() && ItemStack.isSameItemSameTags(slotStack, inserting) && slotStack.getCount() < maxStack) {
                    int add = Math.min(maxStack - slotStack.getCount(), inserting.getCount());
                    slotStack.grow(add);
                    inserting.shrink(add);
                }
            }
            for (int i = 0; i < 36 && !inserting.isEmpty(); i++) {
                if (sim.get(i).isEmpty()) {
                    int add = Math.min(maxStack, inserting.getCount());
                    ItemStack placed = inserting.copy();
                    placed.setCount(add);
                    sim.set(i, placed);
                    inserting.shrink(add);
                }
            }
            if (!inserting.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public static void giveOrDrop(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ItemStack copy = stack.copy();
        if (!player.getInventory().add(copy) && !copy.isEmpty()) {
            player.drop(copy, false);
        }
    }
}
