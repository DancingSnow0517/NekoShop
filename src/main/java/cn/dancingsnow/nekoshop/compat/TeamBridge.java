package cn.dancingsnow.nekoshop.compat;

import cn.dancingsnow.nekoshop.NekoShopConfig;
import cn.dancingsnow.nekoshop.compat.ftbteams.FtbTeamsCompat;
import cn.dancingsnow.nekoshop.economy.LimitRecord;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class TeamBridge {
    public static final String FTB_TEAMS_MOD_ID = "ftbteams";

    private static volatile Provider provider = EmptyProvider.INSTANCE;

    public record TeamInfo(
            UUID teamId,
            String teamName,
            boolean canWithdraw,
            boolean isOfficerOrOwner
    ) {
    }

    public interface Provider {
        Optional<TeamInfo> getTeamInfo(ServerPlayer player);

        Set<UUID> getTeamMemberIds(ServerPlayer player);

        long getTeamBalance(UUID teamId);

        long addTeamBalance(UUID teamId, long delta);

        boolean subtractTeamBalance(UUID teamId, long amount);

        @Nullable
        LimitRecord getTeamLimitRecord(UUID teamId, String key);

        void saveTeamLimitRecord(UUID teamId, String key, LimitRecord record);
    }

    private enum EmptyProvider implements Provider {
        INSTANCE;

        @Override
        public Optional<TeamInfo> getTeamInfo(ServerPlayer player) {
            return Optional.empty();
        }

        @Override
        public Set<UUID> getTeamMemberIds(ServerPlayer player) {
            return player != null ? Set.of(player.getUUID()) : Set.of();
        }

        @Override
        public long getTeamBalance(UUID teamId) {
            return 0L;
        }

        @Override
        public long addTeamBalance(UUID teamId, long delta) {
            return 0L;
        }

        @Override
        public boolean subtractTeamBalance(UUID teamId, long amount) {
            return amount == 0L;
        }

        @Nullable
        @Override
        public LimitRecord getTeamLimitRecord(UUID teamId, String key) {
            return null;
        }

        @Override
        public void saveTeamLimitRecord(UUID teamId, String key, LimitRecord record) {
        }
    }

    public static void init() {
        if (ModList.get().isLoaded(FTB_TEAMS_MOD_ID)) {
            provider = FtbTeamsCompat.createAndRegister();
        }
    }

    public static boolean isTeamFeatureEnabled() {
        return ModList.get().isLoaded(FTB_TEAMS_MOD_ID)
                && (!NekoShopConfig.SERVER_SPEC.isLoaded() || NekoShopConfig.ENABLE_TEAM_ACCOUNT.get());
    }

    public static Optional<TeamInfo> getTeamInfo(ServerPlayer player) {
        if (!isTeamFeatureEnabled() || player == null) {
            return Optional.empty();
        }
        return provider.getTeamInfo(player);
    }

    public static Set<UUID> getTeamMemberIds(ServerPlayer player) {
        if (player == null) {
            return Set.of();
        }
        if (!ModList.get().isLoaded(FTB_TEAMS_MOD_ID)) {
            return Set.of(player.getUUID());
        }
        Set<UUID> members = provider.getTeamMemberIds(player);
        return members.isEmpty() ? Set.of(player.getUUID()) : members;
    }

    public static long getTeamBalance(UUID teamId) {
        if (!isTeamFeatureEnabled() || teamId == null) {
            return 0L;
        }
        return provider.getTeamBalance(teamId);
    }

    public static long addTeamBalance(UUID teamId, long delta) {
        if (!isTeamFeatureEnabled() || teamId == null || delta <= 0L) {
            return 0L;
        }
        return provider.addTeamBalance(teamId, delta);
    }

    public static boolean subtractTeamBalance(UUID teamId, long amount) {
        if (amount == 0L) {
            return true;
        }
        if (!isTeamFeatureEnabled() || teamId == null || amount < 0L) {
            return false;
        }
        return provider.subtractTeamBalance(teamId, amount);
    }

    @Nullable
    public static LimitRecord getTeamLimitRecord(UUID teamId, String key) {
        if (!isTeamFeatureEnabled() || teamId == null || key == null) {
            return null;
        }
        return provider.getTeamLimitRecord(teamId, key);
    }

    public static void saveTeamLimitRecord(UUID teamId, String key, LimitRecord record) {
        if (!isTeamFeatureEnabled() || teamId == null || key == null || record == null) {
            return;
        }
        provider.saveTeamLimitRecord(teamId, key, record);
    }

    private TeamBridge() {
    }
}
