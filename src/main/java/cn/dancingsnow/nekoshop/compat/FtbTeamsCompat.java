package cn.dancingsnow.nekoshop.compat;

import cn.dancingsnow.nekoshop.NekoShop;
import com.mojang.logging.LogUtils;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import dev.ftb.mods.ftbteams.api.TeamRank;
import dev.ftb.mods.ftbteams.api.event.TeamEvent;
import dev.ftb.mods.ftbteams.api.property.BooleanProperty;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class FtbTeamsCompat implements TeamBridge.Provider {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final BooleanProperty ALLOW_MEMBER_WITHDRAW = new BooleanProperty(
            ResourceLocation.fromNamespaceAndPath(NekoShop.MOD_ID, "allow_member_withdraw"),
            true
    );

    private FtbTeamsCompat() {
    }

    public static TeamBridge.Provider createAndRegister() {
        TeamEvent.COLLECT_PROPERTIES.register(event -> event.add(ALLOW_MEMBER_WITHDRAW));
        LOGGER.info("NekoShop registered FTB Teams integration and team property {}", ALLOW_MEMBER_WITHDRAW.getId());
        return new FtbTeamsCompat();
    }

    @Override
    public Optional<TeamBridge.TeamInfo> getTeamInfo(ServerPlayer player) {
        try {
            if (!FTBTeamsAPI.api().isManagerLoaded()) {
                return Optional.empty();
            }
            Optional<Team> optTeam = FTBTeamsAPI.api().getManager().getTeamForPlayer(player);
            if (optTeam.isEmpty()) {
                return Optional.empty();
            }
            Team team = optTeam.get();
            // Only enable team account when the player has created or joined an actual Party Team.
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
            return Optional.of(new TeamBridge.TeamInfo(team.getTeamId(), name, canWithdraw, isOfficerOrOwner));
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
}
