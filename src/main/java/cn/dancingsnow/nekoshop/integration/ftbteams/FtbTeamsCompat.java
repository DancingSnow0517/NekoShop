package cn.dancingsnow.nekoshop.integration.ftbteams;

import cn.dancingsnow.nekoshop.NekoShop;
import cn.dancingsnow.nekoshop.config.NekoShopConfig;
import cn.dancingsnow.nekoshop.integration.ModIntegrations;
import cn.dancingsnow.nekoshop.economy.GlobalShopData;
import cn.dancingsnow.nekoshop.economy.LimitRecord;
import cn.dancingsnow.nekoshop.economy.PlayerShopCapability;
import cn.dancingsnow.nekoshop.economy.PlayerShopData;
import com.mojang.logging.LogUtils;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import dev.ftb.mods.ftbteams.api.TeamRank;
import dev.ftb.mods.ftbteams.api.event.TeamEvent;
import dev.ftb.mods.ftbteams.api.property.BooleanProperty;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class FtbTeamsCompat implements ModIntegrations.TeamProvider {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String EXTRA_ROOT_KEY = NekoShop.MOD_ID;
    private static final String KEY_BALANCE = "Balance";
    private static final String KEY_LIMITS = "Limits";

    public static final BooleanProperty ALLOW_MEMBER_WITHDRAW = new BooleanProperty(
            ResourceLocation.fromNamespaceAndPath(NekoShop.MOD_ID, "allow_member_withdraw"),
            true
    );

    private FtbTeamsCompat() {
    }

    public static ModIntegrations.TeamProvider createAndRegister() {
        TeamEvent.COLLECT_PROPERTIES.register(event -> event.add(ALLOW_MEMBER_WITHDRAW));
        TeamEvent.PLAYER_LEFT_PARTY.register(event -> {
            if (event.getTeamDeleted()) {
                refundTeamBalanceOnDisband(event.getTeam(), event.getPlayerId());
            }
        });
        TeamEvent.DELETED.register(event -> refundTeamBalanceOnDisband(event.getTeam(), null));
        LOGGER.info("NekoShop registered FTB Teams integration (extraData storage, disband refund, property {})",
                ALLOW_MEMBER_WITHDRAW.getId());
        return new FtbTeamsCompat();
    }

    @Nullable
    private static Team findPartyTeam(UUID teamId) {
        if (!FTBTeamsAPI.api().isManagerLoaded()) {
            return null;
        }
        Optional<Team> opt = FTBTeamsAPI.api().getManager().getTeamByID(teamId);
        if (opt.isEmpty() || !opt.get().isPartyTeam()) {
            return null;
        }
        return opt.get();
    }

    private static CompoundTag getOrCreateShopTag(Team team) {
        CompoundTag extra = team.getExtraData();
        CompoundTag shopTag;
        if (extra.contains(EXTRA_ROOT_KEY, Tag.TAG_COMPOUND)) {
            shopTag = extra.getCompound(EXTRA_ROOT_KEY);
        } else {
            shopTag = new CompoundTag();
            extra.put(EXTRA_ROOT_KEY, shopTag);
        }
        return shopTag;
    }

    private static void refundTeamBalanceOnDisband(@Nullable Team team, @Nullable UUID preferredOwnerId) {
        try {
            if (team == null || !team.isPartyTeam()) {
                return;
            }
            CompoundTag extra = team.getExtraData();
            if (!extra.contains(EXTRA_ROOT_KEY, Tag.TAG_COMPOUND)) {
                return;
            }
            CompoundTag shopTag = extra.getCompound(EXTRA_ROOT_KEY);
            long balance = Math.max(0L, shopTag.getLong(KEY_BALANCE));
            if (balance <= 0L) {
                return;
            }
            // Atomically clear balance first so repeated delete events can never double-refund
            shopTag.putLong(KEY_BALANCE, 0L);
            team.markDirty();

            UUID ownerId = preferredOwnerId != null ? preferredOwnerId : team.getOwner();
            if (ownerId == null || !FTBTeamsAPI.api().isManagerLoaded()) {
                return;
            }
            MinecraftServer server = FTBTeamsAPI.api().getManager().getServer();
            if (server == null) {
                return;
            }
            ServerPlayer owner = server.getPlayerList().getPlayer(ownerId);
            if (owner != null) {
                PlayerShopData playerData = PlayerShopCapability.get(owner);
                playerData.ensureInitialBalance();
                long added = playerData.addBalance(balance);
                if (added > 0L) {
                    owner.displayClientMessage(
                            Component.translatable("nekoshop.msg.team_disband_refund",
                                            NekoShopConfig.formatCurrency(added))
                                    .withStyle(ChatFormatting.GOLD),
                            false
                    );
                }
            } else {
                GlobalShopData.get(server).addPendingBalance(ownerId, balance);
            }
        } catch (Throwable t) {
            LOGGER.error("Error refunding disbanded FTB party team balance", t);
        }
    }

    @Override
    public Optional<ModIntegrations.TeamInfo> getTeamInfo(ServerPlayer player) {
        try {
            if (!FTBTeamsAPI.api().isManagerLoaded()) {
                return Optional.empty();
            }
            Optional<Team> optTeam = FTBTeamsAPI.api().getManager().getTeamForPlayer(player);
            if (optTeam.isEmpty()) {
                return Optional.empty();
            }
            Team team = optTeam.get();
            if (!team.isPartyTeam()) {
                return Optional.empty();
            }
            TeamRank rank = team.getRankForPlayer(player.getUUID());
            boolean isOfficerOrOwner = rank.isOfficerOrBetter();
            boolean allowMemberWithdraw = Boolean.TRUE.equals(team.getProperty(ALLOW_MEMBER_WITHDRAW));
            boolean canWithdraw = isOfficerOrOwner || (rank.isMemberOrBetter() && allowMemberWithdraw);
            String name = team.getName().getString();
            if (name == null || name.isBlank()) {
                name = team.getShortName();
            }
            return Optional.of(new ModIntegrations.TeamInfo(team.getTeamId(), name, canWithdraw, isOfficerOrOwner));
        } catch (Throwable t) {
            LOGGER.error("Error querying FTB Teams for player {}", player.getGameProfile().getName(), t);
            return Optional.empty();
        }
    }

    @Override
    public Set<UUID> getTeamMemberIds(ServerPlayer player) {
        try {
            if (!FTBTeamsAPI.api().isManagerLoaded()) {
                return Set.of(player.getUUID());
            }
            Optional<Team> optTeam = FTBTeamsAPI.api().getManager().getTeamForPlayer(player);
            if (optTeam.isEmpty()) {
                return Set.of(player.getUUID());
            }
            Set<UUID> members = optTeam.get().getMembers();
            return members == null || members.isEmpty() ? Set.of(player.getUUID()) : Set.copyOf(members);
        } catch (Throwable t) {
            LOGGER.error("Error querying FTB Teams members for player {}", player.getGameProfile().getName(), t);
            return Set.of(player.getUUID());
        }
    }

    @Override
    public Set<UUID> getTeamMemberIds(UUID teamId) {
        try {
            Team team = findPartyTeam(teamId);
            if (team == null) {
                return Set.of();
            }
            Set<UUID> members = team.getMembers();
            return members == null || members.isEmpty() ? Set.of() : Set.copyOf(members);
        } catch (Throwable t) {
            LOGGER.error("Error querying FTB Teams members for team {}", teamId, t);
            return Set.of();
        }
    }

    @Override
    public List<ModIntegrations.TeamEntry> getAllPartyTeams() {
        try {
            if (!FTBTeamsAPI.api().isManagerLoaded()) {
                return List.of();
            }
            List<ModIntegrations.TeamEntry> result = new ArrayList<>();
            for (Team team : FTBTeamsAPI.api().getManager().getTeams()) {
                if (team != null && team.isPartyTeam()) {
                    result.add(toTeamEntry(team));
                }
            }
            return result;
        } catch (Throwable t) {
            LOGGER.error("Error listing FTB Teams party teams", t);
            return List.of();
        }
    }

    @Override
    public List<ModIntegrations.TeamEntry> findPartyTeams(String query) {
        try {
            if (!FTBTeamsAPI.api().isManagerLoaded() || query == null || query.isBlank()) {
                return List.of();
            }
            String trimmed = query.trim();
            try {
                UUID uuid = UUID.fromString(trimmed);
                Team byId = findPartyTeam(uuid);
                if (byId != null) {
                    return List.of(toTeamEntry(byId));
                }
            } catch (IllegalArgumentException ignored) {
            }

            List<ModIntegrations.TeamEntry> displayMatches = new ArrayList<>();
            for (Team team : FTBTeamsAPI.api().getManager().getTeams()) {
                if (team == null || !team.isPartyTeam()) {
                    continue;
                }
                ModIntegrations.TeamEntry entry = toTeamEntry(team);
                if (entry.shortName().equalsIgnoreCase(trimmed)) {
                    return List.of(entry);
                }
                if (entry.displayName().equalsIgnoreCase(trimmed)) {
                    displayMatches.add(entry);
                }
            }
            return displayMatches;
        } catch (Throwable t) {
            LOGGER.error("Error finding FTB Teams party team for query '{}'", query, t);
            return List.of();
        }
    }

    private static ModIntegrations.TeamEntry toTeamEntry(Team team) {
        String shortName = team.getShortName();
        String displayName = team.getName().getString();
        if (displayName == null || displayName.isBlank()) {
            displayName = shortName;
        }
        return new ModIntegrations.TeamEntry(team.getTeamId(), shortName, displayName);
    }

    @Override
    public long getTeamBalance(UUID teamId) {
        Team team = findPartyTeam(teamId);
        if (team == null) {
            return 0L;
        }
        CompoundTag extra = team.getExtraData();
        if (!extra.contains(EXTRA_ROOT_KEY, Tag.TAG_COMPOUND)) {
            return 0L;
        }
        return Math.max(0L, extra.getCompound(EXTRA_ROOT_KEY).getLong(KEY_BALANCE));
    }

    @Override
    public long addTeamBalance(UUID teamId, long delta) {
        if (delta <= 0L) {
            return 0L;
        }
        Team team = findPartyTeam(teamId);
        if (team == null) {
            return 0L;
        }
        CompoundTag shopTag = getOrCreateShopTag(team);
        long current = Math.max(0L, shopTag.getLong(KEY_BALANCE));
        long max = NekoShopConfig.getMaxBalance();
        long space = Math.max(0L, max - current);
        long added = Math.min(space, delta);
        if (added > 0L) {
            shopTag.putLong(KEY_BALANCE, current + added);
            team.markDirty();
        }
        return added;
    }

    @Override
    public boolean subtractTeamBalance(UUID teamId, long amount) {
        if (amount < 0L) {
            return false;
        }
        if (amount == 0L) {
            return true;
        }
        Team team = findPartyTeam(teamId);
        if (team == null) {
            return false;
        }
        CompoundTag shopTag = getOrCreateShopTag(team);
        long current = Math.max(0L, shopTag.getLong(KEY_BALANCE));
        if (current < amount) {
            return false;
        }
        shopTag.putLong(KEY_BALANCE, current - amount);
        team.markDirty();
        return true;
    }

    @Override
    public boolean setTeamBalance(UUID teamId, long amount) {
        if (amount < 0L) {
            return false;
        }
        Team team = findPartyTeam(teamId);
        if (team == null) {
            return false;
        }
        CompoundTag shopTag = getOrCreateShopTag(team);
        long clamped = Math.min(amount, NekoShopConfig.getMaxBalance());
        shopTag.putLong(KEY_BALANCE, clamped);
        team.markDirty();
        return true;
    }

    @Nullable
    @Override
    public LimitRecord getTeamLimitRecord(UUID teamId, String key) {
        Team team = findPartyTeam(teamId);
        if (team == null) {
            return null;
        }
        CompoundTag extra = team.getExtraData();
        if (!extra.contains(EXTRA_ROOT_KEY, Tag.TAG_COMPOUND)) {
            return null;
        }
        CompoundTag limitsTag = extra.getCompound(EXTRA_ROOT_KEY).getCompound(KEY_LIMITS);
        if (!limitsTag.contains(key, Tag.TAG_COMPOUND)) {
            return null;
        }
        return LimitRecord.load(limitsTag.getCompound(key));
    }

    @Override
    public void saveTeamLimitRecord(UUID teamId, String key, LimitRecord record) {
        Team team = findPartyTeam(teamId);
        if (team == null) {
            return;
        }
        CompoundTag shopTag = getOrCreateShopTag(team);
        CompoundTag limitsTag;
        if (shopTag.contains(KEY_LIMITS, Tag.TAG_COMPOUND)) {
            limitsTag = shopTag.getCompound(KEY_LIMITS);
        } else {
            limitsTag = new CompoundTag();
            shopTag.put(KEY_LIMITS, limitsTag);
        }
        limitsTag.put(key, record.save());
        team.markDirty();
    }

    @Override
    public boolean clearTeamLimitRecord(UUID teamId, String key) {
        Team team = findPartyTeam(teamId);
        if (team == null) {
            return false;
        }
        CompoundTag extra = team.getExtraData();
        if (!extra.contains(EXTRA_ROOT_KEY, Tag.TAG_COMPOUND)) {
            return false;
        }
        CompoundTag shopTag = extra.getCompound(EXTRA_ROOT_KEY);
        if (!shopTag.contains(KEY_LIMITS, Tag.TAG_COMPOUND)) {
            return false;
        }
        CompoundTag limitsTag = shopTag.getCompound(KEY_LIMITS);
        if (!limitsTag.contains(key)) {
            return false;
        }
        limitsTag.remove(key);
        team.markDirty();
        return true;
    }

    @Override
    public int clearAllTeamLimitRecords(UUID teamId) {
        Team team = findPartyTeam(teamId);
        if (team == null) {
            return 0;
        }
        CompoundTag extra = team.getExtraData();
        if (!extra.contains(EXTRA_ROOT_KEY, Tag.TAG_COMPOUND)) {
            return 0;
        }
        CompoundTag shopTag = extra.getCompound(EXTRA_ROOT_KEY);
        if (!shopTag.contains(KEY_LIMITS, Tag.TAG_COMPOUND)) {
            return 0;
        }
        CompoundTag limitsTag = shopTag.getCompound(KEY_LIMITS);
        int count = limitsTag.getAllKeys().size();
        if (count > 0) {
            shopTag.put(KEY_LIMITS, new CompoundTag());
            team.markDirty();
        }
        return count;
    }

    @Override
    public Set<String> getTeamLimitKeys(UUID teamId) {
        Team team = findPartyTeam(teamId);
        if (team == null) {
            return Set.of();
        }
        CompoundTag extra = team.getExtraData();
        if (!extra.contains(EXTRA_ROOT_KEY, Tag.TAG_COMPOUND)) {
            return Set.of();
        }
        CompoundTag shopTag = extra.getCompound(EXTRA_ROOT_KEY);
        if (!shopTag.contains(KEY_LIMITS, Tag.TAG_COMPOUND)) {
            return Set.of();
        }
        return Set.copyOf(shopTag.getCompound(KEY_LIMITS).getAllKeys());
    }
}
