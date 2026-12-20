package cn.dancingsnow.nekoshop.compat;

import cn.dancingsnow.nekoshop.compat.ftbquests.FtbQuestsCompat;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;

import javax.annotation.Nullable;

public final class QuestBridge {
    public static final String FTB_QUESTS_MOD_ID = "ftbquests";

    private static volatile Provider provider = EmptyProvider.INSTANCE;

    public interface Provider {
        boolean isQuestCompleted(ServerPlayer player, String questHexId);
    }

    private enum EmptyProvider implements Provider {
        INSTANCE;

        @Override
        public boolean isQuestCompleted(ServerPlayer player, String questHexId) {
            return false;
        }
    }

    public static void init() {
        if (ModList.get().isLoaded(FTB_QUESTS_MOD_ID)) {
            provider = FtbQuestsCompat.createAndRegister();
        }
    }

    public static boolean isFtbQuestsLoaded() {
        return ModList.get().isLoaded(FTB_QUESTS_MOD_ID);
    }

    public static boolean isQuestCompleted(ServerPlayer player, @Nullable String questHexId) {
        if (player == null || questHexId == null || questHexId.isBlank()) {
            return true;
        }
        if (!isFtbQuestsLoaded()) {
            return false;
        }
        return provider.isQuestCompleted(player, questHexId.trim());
    }

    private QuestBridge() {
    }
}
