package cn.dancingsnow.nekoshop.integration.ftbquests;

import cn.dancingsnow.nekoshop.NekoShop;
import cn.dancingsnow.nekoshop.config.NekoShopConfig;
import cn.dancingsnow.nekoshop.integration.ModIntegrations;
import cn.dancingsnow.nekoshop.data.ShopDataManager;
import cn.dancingsnow.nekoshop.data.ShopOffer;
import cn.dancingsnow.nekoshop.economy.GlobalShopData;
import cn.dancingsnow.nekoshop.economy.PlayerShopCapability;
import cn.dancingsnow.nekoshop.registry.ModItems;
import com.mojang.logging.LogUtils;
import dev.ftb.mods.ftblibrary.config.ConfigCallback;
import dev.ftb.mods.ftblibrary.config.ConfigGroup;
import dev.ftb.mods.ftblibrary.config.ConfigValue;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.icon.ItemIcon;
import dev.ftb.mods.ftblibrary.ui.Widget;
import dev.ftb.mods.ftblibrary.ui.input.MouseButton;
import dev.ftb.mods.ftblibrary.util.TooltipList;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.QuestObject;
import dev.ftb.mods.ftbquests.quest.QuestObjectBase;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.reward.Reward;
import dev.ftb.mods.ftbquests.quest.reward.RewardAutoClaim;
import dev.ftb.mods.ftbquests.quest.reward.RewardType;
import dev.ftb.mods.ftbquests.quest.reward.RewardTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class FtbQuestsCompat implements ModIntegrations.QuestProvider {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static RewardType UNLOCK_OFFER_REWARD;
    public static RewardType CURRENCY_REWARD;

    private FtbQuestsCompat() {
    }

    public static ModIntegrations.QuestProvider createAndRegister() {
        UNLOCK_OFFER_REWARD = RewardTypes.register(
                ResourceLocation.fromNamespaceAndPath(NekoShop.MOD_ID, "unlock_offer"),
                UnlockOfferReward::new,
                () -> ItemIcon.getItemIcon(ModItems.SHOP_TERMINAL.get())
        ).setDisplayName(Component.translatable("ftbquests.reward.nekoshop.unlock_offer"));

        CURRENCY_REWARD = RewardTypes.register(
                ResourceLocation.fromNamespaceAndPath(NekoShop.MOD_ID, "currency"),
                CurrencyReward::new,
                () -> ItemIcon.getItemIcon(ModItems.GOLD_COIN.get())
        ).setDisplayName(Component.translatable("ftbquests.reward.nekoshop.currency"));

        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> FtbQuestsClientCompat::registerGuiProviders);

        LOGGER.info("NekoShop registered FTB Quests reward types: nekoshop:unlock_offer, nekoshop:currency");
        return new FtbQuestsCompat();
    }

    @Override
    public boolean isQuestCompleted(ServerPlayer player, String questHexId) {
        try {
            ServerQuestFile file = ServerQuestFile.INSTANCE;
            if (file == null) {
                return false;
            }
            Optional<Long> parsed = QuestObjectBase.parseHexId(questHexId);
            if (parsed.isEmpty()) {
                return false;
            }
            QuestObject obj = file.get(parsed.get());
            if (obj == null) {
                return false;
            }
            TeamData data = file.getOrCreateTeamData(player);
            return data != null && data.isCompleted(obj);
        } catch (Throwable t) {
            LOGGER.error("Error checking FTB Quests completion '{}' for player {}",
                    questHexId, player.getGameProfile().getName(), t);
            return false;
        }
    }

    /**
     * ConfigValue that opens a searchable offer / unlock-key selector screen when clicked.
     */
    public static final class UnlockTargetConfig extends ConfigValue<String> {
        @Override
        public Component getStringForGUI(String value) {
            if (value == null || value.isBlank()) {
                return Component.translatable("ftbquests.reward.nekoshop.unlock_offer.target_empty")
                        .withStyle(ChatFormatting.GRAY);
            }
            ResourceLocation parsed = ResourceLocation.tryParse(value.trim());
            if (parsed != null) {
                ShopOffer offer = ShopDataManager.get().getOffer(parsed);
                if (offer != null) {
                    return offer.getResolvedTitleComponent().copy()
                            .withStyle(ChatFormatting.AQUA)
                            .append(Component.literal(" (" + parsed + ")").withStyle(ChatFormatting.GRAY));
                }
            }
            return Component.translatable("ftbquests.reward.nekoshop.unlock_offer.badge_key")
                    .withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(" " + value).withStyle(ChatFormatting.YELLOW));
        }

        @Override
        public void addInfo(TooltipList list) {
            if (value != null && !value.isBlank()) {
                list.add(info("ID", value));
            }
            list.add(Component.translatable("ftbquests.reward.nekoshop.unlock_offer.click_select")
                    .withStyle(ChatFormatting.GRAY));
        }

        @Override
        public void onClicked(Widget clickedWidget, MouseButton button, ConfigCallback callback) {
            if (getCanEdit()) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> () -> FtbQuestsClientCompat.openUnlockTargetScreen(this, callback));
            }
        }
    }

    /**
     * FTB Quests Reward: Unlocks a NekoShop offer (or shared unlock_key).
     * Always forced to immediate auto-claim (RewardAutoClaim.ENABLED).
     */
    public static final class UnlockOfferReward extends Reward {
        private String target = "";

        public UnlockOfferReward(long id, Quest quest) {
            super(id, quest);
            this.autoclaim = RewardAutoClaim.ENABLED;
        }

        public String getTarget() {
            return target;
        }

        public void setTarget(String target) {
            this.target = target == null ? "" : target.trim();
        }

        @Override
        public RewardType getType() {
            return UNLOCK_OFFER_REWARD;
        }

        @Override
        public void writeData(CompoundTag nbt) {
            this.autoclaim = RewardAutoClaim.ENABLED;
            super.writeData(nbt);
            nbt.putString("target", target);
        }

        @Override
        public void readData(CompoundTag nbt) {
            super.readData(nbt);
            this.autoclaim = RewardAutoClaim.ENABLED;
            this.target = nbt.getString("target").trim();
        }

        @Override
        public void writeNetData(FriendlyByteBuf buffer) {
            this.autoclaim = RewardAutoClaim.ENABLED;
            super.writeNetData(buffer);
            buffer.writeUtf(target, Short.MAX_VALUE);
        }

        @Override
        public void readNetData(FriendlyByteBuf buffer) {
            super.readNetData(buffer);
            this.autoclaim = RewardAutoClaim.ENABLED;
            this.target = buffer.readUtf(Short.MAX_VALUE).trim();
        }

        @Override
        public void fillConfigGroup(ConfigGroup config) {
            this.autoclaim = RewardAutoClaim.ENABLED;
            super.fillConfigGroup(config);
            for (ConfigValue<?> value : config.getValues()) {
                if ("autoclaim".equals(value.id)) {
                    value.setCanEdit(false);
                }
            }
            config.add("target", new UnlockTargetConfig(), target, v -> target = v == null ? "" : v.trim(), "")
                    .setNameKey("ftbquests.reward.nekoshop.unlock_offer.target");
        }

        @Nullable
        private ResourceLocation parseTargetId() {
            if (target == null || target.isBlank()) {
                return null;
            }
            return ResourceLocation.tryParse(target.trim());
        }

        @Override
        public void claim(ServerPlayer player, boolean notify) {
            ResourceLocation parsed = parseTargetId();
            if (parsed == null) {
                LOGGER.warn("NekoShop UnlockOfferReward {} has invalid target '{}'", getCodeString(), target);
                return;
            }
            ShopOffer offer = ShopDataManager.get().getOffer(parsed);
            ResourceLocation unlockKey = offer != null ? offer.rules().resolveUnlockKey(offer.id()) : parsed;
            Component label = offer != null ? offer.getResolvedTitleComponent() : Component.literal(unlockKey.toString());

            if (isTeamReward()) {
                Set<UUID> memberIds = new LinkedHashSet<>();
                memberIds.add(player.getUUID());
                memberIds.addAll(ModIntegrations.getTeamMemberIds(player));
                TeamData teamData = TeamData.get(player);
                if (teamData != null) {
                    for (ServerPlayer online : teamData.getOnlineMembers()) {
                        memberIds.add(online.getUUID());
                    }
                }
                GlobalShopData globalData = GlobalShopData.get(player.server);
                Component msg = Component.translatable("nekoshop.msg.quest_unlocked_offer", label)
                        .withStyle(ChatFormatting.AQUA);
                for (UUID memberId : memberIds) {
                    ServerPlayer onlineMember = player.server.getPlayerList().getPlayer(memberId);
                    if (onlineMember != null) {
                        boolean newlyUnlocked = PlayerShopCapability.get(onlineMember).unlock(unlockKey);
                        if (notify && newlyUnlocked) {
                            onlineMember.displayClientMessage(msg, false);
                        }
                    } else {
                        globalData.addPendingUnlock(memberId, unlockKey);
                    }
                }
            } else {
                boolean newlyUnlocked = PlayerShopCapability.get(player).unlock(unlockKey);
                if (notify && newlyUnlocked) {
                    player.displayClientMessage(
                            Component.translatable("nekoshop.msg.quest_unlocked_offer", label)
                                    .withStyle(ChatFormatting.AQUA),
                            false
                    );
                }
            }
        }

        @Override
        public Icon getAltIcon() {
            if (!FMLEnvironment.dist.isClient()) {
                return super.getAltIcon();
            }
            ResourceLocation parsed = parseTargetId();
            ShopOffer offer = parsed != null ? ShopDataManager.get().getOffer(parsed) : null;
            Icon icon = DistExecutor.unsafeCallWhenOn(Dist.CLIENT,
                    () -> () -> FtbQuestsClientCompat.createShopUnlockIcon(offer != null ? offer.getPrimaryIconStack() : null));
            return icon != null ? icon : super.getAltIcon();
        }

        @Override
        public Component getAltTitle() {
            ResourceLocation parsed = parseTargetId();
            if (parsed != null) {
                ShopOffer offer = ShopDataManager.get().getOffer(parsed);
                if (offer != null) {
                    return Component.translatable("ftbquests.reward.nekoshop.unlock_offer.title",
                                    offer.getResolvedTitleComponent().copy().withStyle(ChatFormatting.AQUA))
                            .withStyle(ChatFormatting.GOLD);
                }
                return Component.translatable("ftbquests.reward.nekoshop.unlock_offer.title",
                                Component.literal(parsed.toString()).withStyle(ChatFormatting.YELLOW))
                        .withStyle(ChatFormatting.GOLD);
            }
            return super.getAltTitle();
        }

        @Override
        public void addMouseOverText(TooltipList list) {
            super.addMouseOverText(list);
            ResourceLocation parsed = parseTargetId();
            if (parsed != null) {
                ShopOffer offer = ShopDataManager.get().getOffer(parsed);
                if (offer != null) {
                    if (offer.currencyInput() > 0L && offer.itemInputs().isEmpty()) {
                        list.add(Component.translatable("ftbquests.reward.nekoshop.unlock_offer.shop_price_hint",
                                        NekoShopConfig.formatCurrency(offer.currencyInput()))
                                .withStyle(ChatFormatting.YELLOW));
                    } else {
                        list.add(Component.translatable("ftbquests.reward.nekoshop.unlock_offer.shop_access_hint")
                                .withStyle(ChatFormatting.YELLOW));
                    }
                } else {
                    List<ShopOffer> linked = new ArrayList<>();
                    for (ShopOffer o : ShopDataManager.get().getActiveOffers()) {
                        if (parsed.equals(o.rules().resolveUnlockKey(o.id()))) {
                            linked.add(o);
                        }
                    }
                    if (!linked.isEmpty()) {
                        list.add(Component.translatable("ftbquests.reward.nekoshop.unlock_offer.key_unlocks_list")
                                .withStyle(ChatFormatting.YELLOW));
                        int shown = Math.min(linked.size(), 5);
                        for (int i = 0; i < shown; i++) {
                            list.add(Component.literal(" • ")
                                    .append(linked.get(i).getResolvedTitleComponent())
                                    .withStyle(ChatFormatting.GRAY));
                        }
                        if (linked.size() > shown) {
                            list.add(Component.literal(" ... (+" + (linked.size() - shown) + ")")
                                    .withStyle(ChatFormatting.DARK_GRAY));
                        }
                    }
                }
            }
            list.add(Component.translatable("ftbquests.reward.nekoshop.unlock_offer.auto_hint")
                    .withStyle(ChatFormatting.DARK_AQUA));
            if (!target.isBlank() && getQuestFile() != null && getQuestFile().canEdit()) {
                list.add(Component.translatable("ftbquests.reward.nekoshop.unlock_offer.tooltip", target)
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
        }
    }

    /**
     * FTB Quests Reward: Grants NekoShop virtual currency to the player's personal or team account.
     */
    public static final class CurrencyReward extends Reward {
        private long amount = 100L;
        private boolean toTeamAccount = false;

        public CurrencyReward(long id, Quest quest) {
            super(id, quest);
        }

        @Override
        public RewardType getType() {
            return CURRENCY_REWARD;
        }

        @Override
        public void writeData(CompoundTag nbt) {
            super.writeData(nbt);
            nbt.putLong("amount", amount);
            if (toTeamAccount) {
                nbt.putBoolean("to_team_account", true);
            }
        }

        @Override
        public void readData(CompoundTag nbt) {
            super.readData(nbt);
            this.amount = Math.max(1L, nbt.getLong("amount"));
            this.toTeamAccount = nbt.getBoolean("to_team_account");
        }

        @Override
        public void writeNetData(FriendlyByteBuf buffer) {
            super.writeNetData(buffer);
            buffer.writeVarLong(amount);
            buffer.writeBoolean(toTeamAccount);
        }

        @Override
        public void readNetData(FriendlyByteBuf buffer) {
            super.readNetData(buffer);
            this.amount = Math.max(1L, buffer.readVarLong());
            this.toTeamAccount = buffer.readBoolean();
        }

        @Override
        public void fillConfigGroup(ConfigGroup config) {
            super.fillConfigGroup(config);
            config.addLong("amount", amount, v -> amount = Math.max(1L, v), 100L, 1L, Long.MAX_VALUE)
                    .setNameKey("ftbquests.reward.nekoshop.currency.amount");
            config.addBool("to_team_account", toTeamAccount, v -> toTeamAccount = v, false)
                    .setNameKey("ftbquests.reward.nekoshop.currency.to_team_account");
        }

        @Override
        public void claim(ServerPlayer player, boolean notify) {
            if (amount <= 0L) {
                return;
            }
            PlayerShopCapability.get(player).ensureInitialBalance();

            long added;
            boolean usedTeam = false;
            if (toTeamAccount) {
                Optional<ModIntegrations.TeamInfo> optTeam = ModIntegrations.getTeamInfo(player);
                if (optTeam.isPresent()) {
                    added = ModIntegrations.addTeamBalance(optTeam.get().teamId(), amount);
                    usedTeam = true;
                } else {
                    added = PlayerShopCapability.get(player).addBalance(amount);
                }
            } else {
                added = PlayerShopCapability.get(player).addBalance(amount);
            }

            if (notify && added > 0L) {
                String msgKey = usedTeam ? "nekoshop.msg.quest_reward_currency_team" : "nekoshop.msg.quest_reward_currency";
                player.displayClientMessage(
                        Component.translatable(msgKey, NekoShopConfig.formatCurrency(added))
                                .withStyle(ChatFormatting.GOLD),
                        false
                );
            }
        }

        @Override
        public Icon getAltIcon() {
            Item coin;
            if (amount >= 10000L) {
                coin = ModItems.PLATINUM_COIN.get();
            } else if (amount >= 1000L) {
                coin = ModItems.GOLD_COIN.get();
            } else if (amount >= 100L) {
                coin = ModItems.SILVER_COIN.get();
            } else {
                coin = ModItems.COPPER_COIN.get();
            }
            return ItemIcon.getItemIcon(coin);
        }

        @Override
        public Component getAltTitle() {
            Component amountText = Component.literal("+" + NekoShopConfig.formatCurrency(amount))
                    .withStyle(ChatFormatting.GOLD);
            if (toTeamAccount) {
                return Component.translatable("ftbquests.reward.nekoshop.currency.title_team", amountText);
            }
            return amountText;
        }

        @Override
        public String getButtonText() {
            return "+" + amount;
        }

        @Override
        public void addMouseOverText(TooltipList list) {
            super.addMouseOverText(list);
            list.add(Component.translatable(
                    toTeamAccount
                            ? "ftbquests.reward.nekoshop.currency.tooltip_team"
                            : "ftbquests.reward.nekoshop.currency.tooltip_personal",
                    NekoShopConfig.formatCurrency(amount)
            ).withStyle(ChatFormatting.GRAY));
        }
    }
}
