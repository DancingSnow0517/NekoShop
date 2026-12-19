package cn.dancingsnow.nekoshop.compat;

import cn.dancingsnow.nekoshop.NekoShopConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;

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

    private TeamBridge() {
    }
}
