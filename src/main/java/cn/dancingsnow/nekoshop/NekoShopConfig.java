package cn.dancingsnow.nekoshop;

import net.minecraftforge.common.ForgeConfigSpec;

public final class NekoShopConfig {
    public static final ForgeConfigSpec SERVER_SPEC;

    public static final ForgeConfigSpec.BooleanValue ENABLE_TEAM_ACCOUNT;
    public static final ForgeConfigSpec.BooleanValue ENABLE_RIGHT_CLICK_DEPOSIT;
    public static final ForgeConfigSpec.BooleanValue ALLOW_FTB_SIDEBAR_OPEN;

    public static final ForgeConfigSpec.ConfigValue<String> CURRENCY_SYMBOL;
    public static final ForgeConfigSpec.LongValue INITIAL_BALANCE;
    public static final ForgeConfigSpec.LongValue MAX_BALANCE;
    public static final ForgeConfigSpec.DoubleValue WITHDRAW_TAX_RATE;
    public static final ForgeConfigSpec.DoubleValue DEPOSIT_TAX_RATE;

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

    private NekoShopConfig() {
    }
}
