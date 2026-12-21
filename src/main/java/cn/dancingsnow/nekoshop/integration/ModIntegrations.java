package cn.dancingsnow.nekoshop.integration;

import cn.dancingsnow.nekoshop.config.NekoShopConfig;
import cn.dancingsnow.nekoshop.data.OfferGroup;
import cn.dancingsnow.nekoshop.data.PhysicalCoinEntry;
import cn.dancingsnow.nekoshop.data.ShopCategory;
import cn.dancingsnow.nekoshop.data.ShopOffer;
import cn.dancingsnow.nekoshop.economy.LimitRecord;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Unified soft-dependency integration manager and safe facade for all optional mod integrations.
 * <p>
 * Contains zero compile-time imports of any compat or third-party mod classes.
 * Active compat classes (FTB Teams, FTB Quests, FTB Library) are loaded strictly on demand via
 * {@link Class#forName(String)} only when the corresponding mod is present; plugin-driven mods
 * (JEI, KubeJS) are loaded on demand by their own plugin loaders and register hooks here.
 */
public final class ModIntegrations {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final String FTB_TEAMS_MOD_ID = "ftbteams";
    public static final String FTB_QUESTS_MOD_ID = "ftbquests";
    public static final String FTB_LIBRARY_MOD_ID = "ftblibrary";
    public static final String JEI_MOD_ID = "jei";
    public static final String KUBEJS_MOD_ID = "kubejs";

    private static final String FTB_TEAMS_COMPAT_CLASS =
            "cn.dancingsnow.nekoshop.integration.ftbteams.FtbTeamsCompat";
    private static final String FTB_QUESTS_COMPAT_CLASS =
            "cn.dancingsnow.nekoshop.integration.ftbquests.FtbQuestsCompat";
    private static final String FTB_LIBRARY_CLIENT_COMPAT_CLASS =
            "cn.dancingsnow.nekoshop.integration.ftblibrary.FtbLibraryClientCompat";

    private static volatile TeamProvider teamProvider = EmptyTeamProvider.INSTANCE;
    private static volatile QuestProvider questProvider = EmptyQuestProvider.INSTANCE;
    @Nullable
    private static volatile Runnable jeiClientSyncHook;
    @Nullable
    private static volatile ShopReloadHook kubeJsReloadHook;

    private ModIntegrations() {
    }

    // -------------------------------------------------------------------------
    // Lifecycle & on-demand reflective class loading
    // -------------------------------------------------------------------------

    /**
     * Called during mod construction for integrations that must register early listeners
     * (e.g. FTB Teams team property collection).
     */
    public static void initEarly() {
        TeamProvider loaded = loadProviderIfModLoaded(
                FTB_TEAMS_MOD_ID, FTB_TEAMS_COMPAT_CLASS, "createAndRegister", TeamProvider.class
        );
        if (loaded != null) {
            teamProvider = loaded;
        }
    }

    /**
     * Called during {@code FMLCommonSetupEvent} after mod registries are populated.
     */
    public static void initCommon() {
        QuestProvider loaded = loadProviderIfModLoaded(
                FTB_QUESTS_MOD_ID, FTB_QUESTS_COMPAT_CLASS, "createAndRegister", QuestProvider.class
        );
        if (loaded != null) {
            questProvider = loaded;
        }
    }

    /**
     * Called during {@code FMLClientSetupEvent} on the client distribution.
     */
    public static void initClient() {
        if (FMLEnvironment.dist != Dist.CLIENT) {
            return;
        }
        invokeIfModLoaded(FTB_LIBRARY_MOD_ID, FTB_LIBRARY_CLIENT_COMPAT_CLASS, "init");
    }

    public static boolean isLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    private static void invokeIfModLoaded(String modId, String className, String methodName) {
        if (!isLoaded(modId)) {
            return;
        }
        try {
            Class<?> compatClass = Class.forName(className);
            Method method = compatClass.getMethod(methodName);
            method.invoke(null);
        } catch (Throwable t) {
            LOGGER.error("Failed to initialize {} integration via {}#{}", modId, className, methodName, t);
        }
    }

    @Nullable
    private static <T> T loadProviderIfModLoaded(String modId,
                                                 String className,
                                                 String methodName,
                                                 Class<T> expectedType) {
        if (!isLoaded(modId)) {
            return null;
        }
        try {
            Class<?> compatClass = Class.forName(className);
            Method method = compatClass.getMethod(methodName);
            Object result = method.invoke(null);
            if (expectedType.isInstance(result)) {
                return expectedType.cast(result);
            }
            LOGGER.error("Integration {}#{} returned unexpected type: {}",
                    className, methodName, result == null ? "null" : result.getClass().getName());
        } catch (Throwable t) {
            LOGGER.error("Failed to initialize {} integration via {}#{}", modId, className, methodName, t);
        }
        return null;
    }

    // -------------------------------------------------------------------------
    // FTB Teams integration
    // -------------------------------------------------------------------------

    public record TeamInfo(
            UUID teamId,
            String teamName,
            boolean canWithdraw,
            boolean isOfficerOrOwner
    ) {
    }

    public record TeamEntry(
            UUID teamId,
            String shortName,
            String displayName
    ) {
    }

    public interface TeamProvider {
        Optional<TeamInfo> getTeamInfo(ServerPlayer player);

        Set<UUID> getTeamMemberIds(ServerPlayer player);

        Set<UUID> getTeamMemberIds(UUID teamId);

        List<TeamEntry> getAllPartyTeams();

        List<TeamEntry> findPartyTeams(String query);

        long getTeamBalance(UUID teamId);

        long addTeamBalance(UUID teamId, long delta);

        boolean subtractTeamBalance(UUID teamId, long amount);

        boolean setTeamBalance(UUID teamId, long amount);

        @Nullable
        LimitRecord getTeamLimitRecord(UUID teamId, String key);

        void saveTeamLimitRecord(UUID teamId, String key, LimitRecord record);

        boolean clearTeamLimitRecord(UUID teamId, String key);

        int clearAllTeamLimitRecords(UUID teamId);

        Set<String> getTeamLimitKeys(UUID teamId);
    }

    private enum EmptyTeamProvider implements TeamProvider {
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
        public Set<UUID> getTeamMemberIds(UUID teamId) {
            return Set.of();
        }

        @Override
        public List<TeamEntry> getAllPartyTeams() {
            return List.of();
        }

        @Override
        public List<TeamEntry> findPartyTeams(String query) {
            return List.of();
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

        @Override
        public boolean setTeamBalance(UUID teamId, long amount) {
            return false;
        }

        @Nullable
        @Override
        public LimitRecord getTeamLimitRecord(UUID teamId, String key) {
            return null;
        }

        @Override
        public void saveTeamLimitRecord(UUID teamId, String key, LimitRecord record) {
        }

        @Override
        public boolean clearTeamLimitRecord(UUID teamId, String key) {
            return false;
        }

        @Override
        public int clearAllTeamLimitRecords(UUID teamId) {
            return 0;
        }

        @Override
        public Set<String> getTeamLimitKeys(UUID teamId) {
            return Set.of();
        }
    }

    public static boolean isTeamFeatureEnabled() {
        return isLoaded(FTB_TEAMS_MOD_ID)
                && (!NekoShopConfig.SERVER_SPEC.isLoaded() || NekoShopConfig.ENABLE_TEAM_ACCOUNT.get());
    }

    public static Optional<TeamInfo> getTeamInfo(ServerPlayer player) {
        if (!isTeamFeatureEnabled() || player == null) {
            return Optional.empty();
        }
        return teamProvider.getTeamInfo(player);
    }

    public static Set<UUID> getTeamMemberIds(ServerPlayer player) {
        if (player == null) {
            return Set.of();
        }
        if (!isLoaded(FTB_TEAMS_MOD_ID)) {
            return Set.of(player.getUUID());
        }
        Set<UUID> members = teamProvider.getTeamMemberIds(player);
        return members.isEmpty() ? Set.of(player.getUUID()) : members;
    }

    public static Set<UUID> getTeamMemberIds(UUID teamId) {
        if (!isTeamFeatureEnabled() || teamId == null) {
            return Set.of();
        }
        return teamProvider.getTeamMemberIds(teamId);
    }

    public static List<TeamEntry> getAllPartyTeams() {
        if (!isTeamFeatureEnabled()) {
            return List.of();
        }
        return teamProvider.getAllPartyTeams();
    }

    public static List<TeamEntry> findPartyTeams(String query) {
        if (!isTeamFeatureEnabled() || query == null || query.isBlank()) {
            return List.of();
        }
        return teamProvider.findPartyTeams(query.trim());
    }

    public static long getTeamBalance(UUID teamId) {
        if (!isTeamFeatureEnabled() || teamId == null) {
            return 0L;
        }
        return teamProvider.getTeamBalance(teamId);
    }

    public static long addTeamBalance(UUID teamId, long delta) {
        if (!isTeamFeatureEnabled() || teamId == null || delta <= 0L) {
            return 0L;
        }
        return teamProvider.addTeamBalance(teamId, delta);
    }

    public static boolean subtractTeamBalance(UUID teamId, long amount) {
        if (amount == 0L) {
            return true;
        }
        if (!isTeamFeatureEnabled() || teamId == null || amount < 0L) {
            return false;
        }
        return teamProvider.subtractTeamBalance(teamId, amount);
    }

    public static boolean setTeamBalance(UUID teamId, long amount) {
        if (!isTeamFeatureEnabled() || teamId == null || amount < 0L) {
            return false;
        }
        return teamProvider.setTeamBalance(teamId, amount);
    }

    @Nullable
    public static LimitRecord getTeamLimitRecord(UUID teamId, String key) {
        if (!isTeamFeatureEnabled() || teamId == null || key == null) {
            return null;
        }
        return teamProvider.getTeamLimitRecord(teamId, key);
    }

    public static void saveTeamLimitRecord(UUID teamId, String key, LimitRecord record) {
        if (!isTeamFeatureEnabled() || teamId == null || key == null || record == null) {
            return;
        }
        teamProvider.saveTeamLimitRecord(teamId, key, record);
    }

    public static boolean clearTeamLimitRecord(UUID teamId, String key) {
        if (!isTeamFeatureEnabled() || teamId == null || key == null || key.isBlank()) {
            return false;
        }
        return teamProvider.clearTeamLimitRecord(teamId, key);
    }

    public static int clearAllTeamLimitRecords(UUID teamId) {
        if (!isTeamFeatureEnabled() || teamId == null) {
            return 0;
        }
        return teamProvider.clearAllTeamLimitRecords(teamId);
    }

    public static Set<String> getTeamLimitKeys(UUID teamId) {
        if (!isTeamFeatureEnabled() || teamId == null) {
            return Set.of();
        }
        return teamProvider.getTeamLimitKeys(teamId);
    }

    // -------------------------------------------------------------------------
    // FTB Quests integration
    // -------------------------------------------------------------------------

    public interface QuestProvider {
        boolean isQuestCompleted(ServerPlayer player, String questHexId);
    }

    private enum EmptyQuestProvider implements QuestProvider {
        INSTANCE;

        @Override
        public boolean isQuestCompleted(ServerPlayer player, String questHexId) {
            return false;
        }
    }

    public static boolean isFtbQuestsLoaded() {
        return isLoaded(FTB_QUESTS_MOD_ID);
    }

    public static boolean isQuestCompleted(ServerPlayer player, @Nullable String questHexId) {
        if (player == null || questHexId == null || questHexId.isBlank()) {
            return true;
        }
        if (!isFtbQuestsLoaded()) {
            return false;
        }
        return questProvider.isQuestCompleted(player, questHexId.trim());
    }

    // -------------------------------------------------------------------------
    // JEI integration (plugin-driven hook)
    // -------------------------------------------------------------------------

    public static void registerJeiClientSyncHook(Runnable hook) {
        jeiClientSyncHook = hook;
    }

    public static void notifyClientShopDataSynced() {
        Runnable hook = jeiClientSyncHook;
        if (hook != null) {
            hook.run();
        }
    }

    // -------------------------------------------------------------------------
    // KubeJS integration (plugin-driven hook)
    // -------------------------------------------------------------------------

    @FunctionalInterface
    public interface ShopReloadHook {
        void apply(List<PhysicalCoinEntry> datapackCoins,
                   Map<ResourceLocation, ShopCategory> categories,
                   Map<ResourceLocation, OfferGroup> groups,
                   Map<ResourceLocation, ShopOffer> offers);
    }

    public static void registerKubeJsReloadHook(ShopReloadHook hook) {
        kubeJsReloadHook = hook;
    }

    public static void fireShopReload(List<PhysicalCoinEntry> datapackCoins,
                                      Map<ResourceLocation, ShopCategory> categories,
                                      Map<ResourceLocation, OfferGroup> groups,
                                      Map<ResourceLocation, ShopOffer> offers) {
        ShopReloadHook hook = kubeJsReloadHook;
        if (hook != null) {
            hook.apply(datapackCoins, categories, groups, offers);
        }
    }
}
