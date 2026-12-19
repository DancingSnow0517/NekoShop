package cn.dancingsnow.nekoshop;

import cn.dancingsnow.nekoshop.economy.AccountType;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;

import javax.annotation.Nullable;

public final class NekoShopConfig {
    public enum DisplayMode {
        LIST,
        CARD
    }

    public enum SortMode {
        SMART,
        NAME
    }

    public static final ForgeConfigSpec SERVER_SPEC;
    public static final ForgeConfigSpec CLIENT_SPEC;

    public static final ForgeConfigSpec.BooleanValue ENABLE_TEAM_ACCOUNT;
    public static final ForgeConfigSpec.BooleanValue ENABLE_RIGHT_CLICK_DEPOSIT;
    public static final ForgeConfigSpec.BooleanValue ALLOW_FTB_SIDEBAR_OPEN;

    public static final ForgeConfigSpec.ConfigValue<String> CURRENCY_SYMBOL;
    public static final ForgeConfigSpec.LongValue INITIAL_BALANCE;
    public static final ForgeConfigSpec.LongValue MAX_BALANCE;
    public static final ForgeConfigSpec.DoubleValue WITHDRAW_TAX_RATE;
    public static final ForgeConfigSpec.DoubleValue DEPOSIT_TAX_RATE;

    // Client UI preferences (saved to config/nekoshop-client.toml)
    public static final ForgeConfigSpec.EnumValue<DisplayMode> CLIENT_DISPLAY_MODE;
    public static final ForgeConfigSpec.EnumValue<SortMode> CLIENT_SORT_MODE;
    public static final ForgeConfigSpec.ConfigValue<String> CLIENT_SELECTED_CATEGORY;
    public static final ForgeConfigSpec.EnumValue<AccountType> CLIENT_PREFERRED_ACCOUNT;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.push("currency");
        CURRENCY_SYMBOL = builder
                .comment("Symbol displayed after currency amounts.")
                .define("symbol", "NC");
        INITIAL_BALANCE = builder
                .comment("Initial virtual currency balance granted to new players.")
                .defineInRange("initialBalance", 100L, 0L, Long.MAX_VALUE / 4);
        MAX_BALANCE = builder
                .comment("Maximum virtual currency balance per account.")
                .defineInRange("maxBalance", 1_000_000_000L, 1L, Long.MAX_VALUE / 4);
        WITHDRAW_TAX_RATE = builder
                .comment("Tax rate (0.0 to 0.95) charged when withdrawing virtual currency to physical coins.")
                .defineInRange("withdrawTaxRate", 0.0, 0.0, 0.95);
        DEPOSIT_TAX_RATE = builder
                .comment("Tax rate (0.0 to 0.95) deducted when depositing physical coins into virtual currency.")
                .defineInRange("depositTaxRate", 0.0, 0.0, 0.95);
        builder.pop();

        builder.push("team");
        ENABLE_TEAM_ACCOUNT = builder
                .comment("Enable team virtual currency accounts when FTB Teams is installed and the player is in a party team.")
                .define("enableTeamAccount", true);
        builder.pop();

        builder.push("shop");
        ENABLE_RIGHT_CLICK_DEPOSIT = builder
                .comment("Allow players to right-click while holding a PhysicalCoinItem to deposit it directly into their personal account.")
                .define("enableRightClickDeposit", true);
        ALLOW_FTB_SIDEBAR_OPEN = builder
                .comment("Allow opening the shop from the FTB Library sidebar button on the server.")
                .define("allowFtbSidebarOpen", true);
        builder.pop();

        SERVER_SPEC = builder.build();

        ForgeConfigSpec.Builder client = new ForgeConfigSpec.Builder();
        client.push("ui");
        CLIENT_DISPLAY_MODE = client
                .comment("Remembered shop offer view mode.")
                .defineEnum("displayMode", DisplayMode.LIST);
        CLIENT_SORT_MODE = client
                .comment("Remembered shop offer sort mode.")
                .defineEnum("sortMode", SortMode.SMART);
        CLIENT_SELECTED_CATEGORY = client
                .comment("Last selected shop category ResourceLocation, or empty for All.")
                .define("selectedCategory", "");
        CLIENT_PREFERRED_ACCOUNT = client
                .comment("Preferred active account mode.")
                .defineEnum("preferredAccount", AccountType.PERSONAL);
        client.pop();

        CLIENT_SPEC = client.build();
    }

    public static String getCurrencySymbol() {
        return SERVER_SPEC.isLoaded() ? CURRENCY_SYMBOL.get() : "NC";
    }

    public static String formatCurrency(long amount) {
        String sym = getCurrencySymbol();
        return (sym == null || sym.isBlank()) ? String.valueOf(amount) : amount + " " + sym;
    }

    public static long getInitialBalance() {
        return SERVER_SPEC.isLoaded() ? INITIAL_BALANCE.get() : 100L;
    }

    public static long getMaxBalance() {
        return SERVER_SPEC.isLoaded() ? MAX_BALANCE.get() : 1_000_000_000L;
    }

    public static double getWithdrawTaxRate() {
        return SERVER_SPEC.isLoaded() ? WITHDRAW_TAX_RATE.get() : 0.0;
    }

    public static double getDepositTaxRate() {
        return SERVER_SPEC.isLoaded() ? DEPOSIT_TAX_RATE.get() : 0.0;
    }

    public static DisplayMode getClientDisplayMode() {
        return CLIENT_SPEC.isLoaded() ? CLIENT_DISPLAY_MODE.get() : DisplayMode.LIST;
    }

    public static void setClientDisplayMode(DisplayMode mode) {
        if (CLIENT_SPEC.isLoaded() && mode != null) {
            CLIENT_DISPLAY_MODE.set(mode);
            CLIENT_SPEC.save();
        }
    }

    public static SortMode getClientSortMode() {
        return CLIENT_SPEC.isLoaded() ? CLIENT_SORT_MODE.get() : SortMode.SMART;
    }

    public static void setClientSortMode(SortMode mode) {
        if (CLIENT_SPEC.isLoaded() && mode != null) {
            CLIENT_SORT_MODE.set(mode);
            CLIENT_SPEC.save();
        }
    }

    @Nullable
    public static ResourceLocation getClientSelectedCategory() {
        if (!CLIENT_SPEC.isLoaded()) {
            return null;
        }
        String raw = CLIENT_SELECTED_CATEGORY.get();
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return ResourceLocation.tryParse(raw.trim());
    }

    public static void setClientSelectedCategory(@Nullable ResourceLocation categoryId) {
        if (CLIENT_SPEC.isLoaded()) {
            CLIENT_SELECTED_CATEGORY.set(categoryId == null ? "" : categoryId.toString());
            CLIENT_SPEC.save();
        }
    }

    public static AccountType getClientPreferredAccount() {
        return CLIENT_SPEC.isLoaded() ? CLIENT_PREFERRED_ACCOUNT.get() : AccountType.PERSONAL;
    }

    public static void setClientPreferredAccount(AccountType accountType) {
        if (CLIENT_SPEC.isLoaded() && accountType != null) {
            CLIENT_PREFERRED_ACCOUNT.set(accountType);
            CLIENT_SPEC.save();
        }
    }

    private NekoShopConfig() {
    }
}
