package cn.dancingsnow.nekoshop.config;

import cn.dancingsnow.nekoshop.economy.AccountType;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;

import javax.annotation.Nullable;
import java.util.Locale;

public final class NekoShopConfig {
    public enum DisplayMode {
        LIST,
        CARD,
        SHOWCASE
    }

    public enum SortMode {
        SMART,
        NAME
    }

    public enum InventoryButtonMode {
        AUTO,
        ALWAYS,
        NEVER
    }

    public enum WindowSizeMode {
        AUTO,
        COMPACT,
        LARGE
    }

    public enum UiThemePreset {
        DARK_GLASS,
        OBSIDIAN_GOLD,
        MIDNIGHT,
        SAKURA,
        HIGH_CONTRAST
    }

    public static final ForgeConfigSpec SERVER_SPEC;
    public static final ForgeConfigSpec CLIENT_SPEC;

    public static final ForgeConfigSpec.BooleanValue ENABLE_TEAM_ACCOUNT;
    public static final ForgeConfigSpec.BooleanValue ENABLE_RIGHT_CLICK_DEPOSIT;
    public static final ForgeConfigSpec.BooleanValue ALLOW_FTB_SIDEBAR_OPEN;
    public static final ForgeConfigSpec.BooleanValue ALLOW_KEYBIND_OPEN;
    public static final ForgeConfigSpec.BooleanValue ALLOW_INVENTORY_BUTTON_OPEN;
    public static final ForgeConfigSpec.BooleanValue ALLOW_PLAYER_OPEN_COMMAND;
    public static final ForgeConfigSpec.BooleanValue ALLOW_PLAYER_PAY_COMMAND;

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
    public static final ForgeConfigSpec.EnumValue<InventoryButtonMode> CLIENT_INVENTORY_BUTTON;
    public static final ForgeConfigSpec.EnumValue<WindowSizeMode> CLIENT_WINDOW_SIZE;
    public static final ForgeConfigSpec.EnumValue<UiThemePreset> CLIENT_THEME_PRESET;
    public static final ForgeConfigSpec.DoubleValue CLIENT_UI_OPACITY;
    public static final ForgeConfigSpec.DoubleValue CLIENT_CORNER_RADIUS_SCALE;
    public static final ForgeConfigSpec.ConfigValue<String> CLIENT_ACCENT_COLOR;
    public static final ForgeConfigSpec.BooleanValue CLIENT_ENABLE_SHOP_BGM;
    public static final ForgeConfigSpec.DoubleValue CLIENT_SHOP_BGM_VOLUME;
    public static final ForgeConfigSpec.BooleanValue CLIENT_ENABLE_SHOP_SFX;
    public static final ForgeConfigSpec.DoubleValue CLIENT_SHOP_SFX_VOLUME;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.push("currency");
        CURRENCY_SYMBOL = builder
                .comment("Symbol displayed after currency amounts.")
                .define("symbol", "NC");
        INITIAL_BALANCE = builder
                .comment("Initial virtual currency balance granted to new players.")
                .defineInRange("initialBalance", 0L, 0L, Long.MAX_VALUE);
        MAX_BALANCE = builder
                .comment("Maximum virtual currency balance per account.")
                .defineInRange("maxBalance", Long.MAX_VALUE, 1L, Long.MAX_VALUE);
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
        ALLOW_KEYBIND_OPEN = builder
                .comment("Allow players to open the shop anywhere using the client keybind (default: O).")
                .define("allowKeybindOpen", true);
        ALLOW_INVENTORY_BUTTON_OPEN = builder
                .comment("Allow players to open the shop using the inventory screen quick-access button.")
                .define("allowInventoryButtonOpen", true);
        ALLOW_PLAYER_OPEN_COMMAND = builder
                .comment("Allow non-OP players to open the shop using /nekoshop open.")
                .define("allowPlayerOpenCommand", true);
        ALLOW_PLAYER_PAY_COMMAND = builder
                .comment("Allow players to send personal currency to other players via /nekoshop pay.")
                .define("allowPlayerPayCommand", true);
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
        CLIENT_INVENTORY_BUTTON = client
                .comment("Show shop quick-access button on vanilla inventory screen: AUTO (only when FTB Library is not installed), ALWAYS, or NEVER.")
                .defineEnum("inventoryButton", InventoryButtonMode.AUTO);
        CLIENT_WINDOW_SIZE = client
                .comment("Shop window sizing mode: AUTO (expands on wide screens), COMPACT (360x220), or LARGE (up to 442x264).")
                .defineEnum("windowSize", WindowSizeMode.AUTO);
        CLIENT_THEME_PRESET = client
                .comment("Visual theme preset: DARK_GLASS, OBSIDIAN_GOLD, MIDNIGHT, SAKURA, or HIGH_CONTRAST.")
                .defineEnum("themePreset", UiThemePreset.DARK_GLASS);
        CLIENT_UI_OPACITY = client
                .comment("Multiplier for UI glass background opacity (0.35 = very airy, 1.0 = default, 1.5 = solid/dark).")
                .defineInRange("opacityScale", 1.0, 0.35, 1.5);
        CLIENT_CORNER_RADIUS_SCALE = client
                .comment("Multiplier for rounded corner radius (0.0 = sharp corners, 1.0 = smooth rounded, 1.5 = extra round).")
                .defineInRange("cornerRadiusScale", 1.0, 0.0, 1.5);
        CLIENT_ACCENT_COLOR = client
                .comment("Optional custom hex accent color (e.g. \"#55FFFF\" or \"#FF88CC\"). Leave empty to use the theme preset accent.")
                .define("accentColor", "");
        client.pop();

        client.push("audio");
        CLIENT_ENABLE_SHOP_BGM = client
                .comment("Play background music while the NekoShop UI is open.")
                .define("enableShopBgm", true);
        CLIENT_SHOP_BGM_VOLUME = client
                .comment("Relative volume for the NekoShop background music (0.0 to 1.0, scaled by Minecraft's Master and Music sliders).")
                .defineInRange("shopBgmVolume", 0.85, 0.0, 1.0);
        CLIENT_ENABLE_SHOP_SFX = client
                .comment("Play trade and feedback sound effects inside the NekoShop UI.")
                .define("enableShopSfx", true);
        CLIENT_SHOP_SFX_VOLUME = client
                .comment("Relative volume for NekoShop UI trade feedback sound effects (0.0 to 1.0).")
                .defineInRange("shopSfxVolume", 1.0, 0.0, 1.0);
        client.pop();

        CLIENT_SPEC = client.build();
    }

    public static String getCurrencySymbol() {
        return SERVER_SPEC.isLoaded() ? CURRENCY_SYMBOL.get() : "NC";
    }

    public static String formatNumber(long amount) {
        return String.format(Locale.US, "%,d", amount);
    }

    public static String formatCompactNumber(long amount) {
        if (amount == Long.MIN_VALUE) {
            return "-9.2E";
        }
        boolean neg = amount < 0L;
        long abs = Math.abs(amount);
        if (abs < 1_000L) {
            return String.valueOf(amount);
        }
        String[] suffixes = {"K", "M", "B", "T", "Q", "E"};
        double value = abs / 1000.0;
        int idx = 0;
        while (idx < suffixes.length - 1) {
            double rounded = value >= 100.0 ? Math.round(value) : Math.round(value * 10.0) / 10.0;
            if (rounded < 1000.0) {
                break;
            }
            value /= 1000.0;
            idx++;
        }
        String numStr;
        if (value >= 100.0) {
            numStr = String.valueOf(Math.round(value));
        } else {
            long tenths = Math.round(value * 10.0);
            if (tenths % 10L == 0L) {
                numStr = String.valueOf(tenths / 10L);
            } else {
                numStr = (tenths / 10L) + "." + (tenths % 10L);
            }
        }
        return (neg ? "-" : "") + numStr + suffixes[idx];
    }

    public static String formatCurrency(long amount) {
        String sym = getCurrencySymbol();
        String num = formatNumber(amount);
        return (sym == null || sym.isBlank()) ? num : num + " " + sym;
    }

    public static String formatCompactCurrency(long amount) {
        String sym = getCurrencySymbol();
        String num = formatCompactNumber(amount);
        return (sym == null || sym.isBlank()) ? num : num + " " + sym;
    }

    public static long getInitialBalance() {
        return SERVER_SPEC.isLoaded() ? INITIAL_BALANCE.get() : 0L;
    }

    public static long getMaxBalance() {
        return SERVER_SPEC.isLoaded() ? MAX_BALANCE.get() : Long.MAX_VALUE;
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

    public static InventoryButtonMode getClientInventoryButtonMode() {
        return CLIENT_SPEC.isLoaded() ? CLIENT_INVENTORY_BUTTON.get() : InventoryButtonMode.AUTO;
    }

    public static WindowSizeMode getClientWindowSizeMode() {
        return CLIENT_SPEC.isLoaded() ? CLIENT_WINDOW_SIZE.get() : WindowSizeMode.AUTO;
    }

    public static UiThemePreset getClientThemePreset() {
        return CLIENT_SPEC.isLoaded() ? CLIENT_THEME_PRESET.get() : UiThemePreset.DARK_GLASS;
    }

    public static float getClientUiOpacity() {
        return CLIENT_SPEC.isLoaded() ? CLIENT_UI_OPACITY.get().floatValue() : 1.0F;
    }

    public static float getClientCornerRadiusScale() {
        return CLIENT_SPEC.isLoaded() ? CLIENT_CORNER_RADIUS_SCALE.get().floatValue() : 1.0F;
    }

    public static boolean isClientShopBgmEnabled() {
        return !CLIENT_SPEC.isLoaded() || CLIENT_ENABLE_SHOP_BGM.get();
    }

    public static void setClientShopBgmEnabled(boolean enabled) {
        if (CLIENT_SPEC.isLoaded()) {
            CLIENT_ENABLE_SHOP_BGM.set(enabled);
            CLIENT_SPEC.save();
        }
    }

    public static float getClientShopBgmVolume() {
        return CLIENT_SPEC.isLoaded() ? CLIENT_SHOP_BGM_VOLUME.get().floatValue() : 0.85F;
    }

    public static void setClientShopBgmVolume(double value, boolean save) {
        if (CLIENT_SPEC.isLoaded()) {
            double clamped = Math.max(0.0, Math.min(1.0, Math.round(value * 100.0) / 100.0));
            CLIENT_SHOP_BGM_VOLUME.set(clamped);
            if (save) {
                CLIENT_SPEC.save();
            }
        }
    }

    public static boolean isClientShopSfxEnabled() {
        return !CLIENT_SPEC.isLoaded() || CLIENT_ENABLE_SHOP_SFX.get();
    }

    public static void setClientShopSfxEnabled(boolean enabled) {
        if (CLIENT_SPEC.isLoaded()) {
            CLIENT_ENABLE_SHOP_SFX.set(enabled);
            CLIENT_SPEC.save();
        }
    }

    public static float getClientShopSfxVolume() {
        return CLIENT_SPEC.isLoaded() ? CLIENT_SHOP_SFX_VOLUME.get().floatValue() : 1.0F;
    }

    public static void setClientShopSfxVolume(double value, boolean save) {
        if (CLIENT_SPEC.isLoaded()) {
            double clamped = Math.max(0.0, Math.min(1.0, Math.round(value * 100.0) / 100.0));
            CLIENT_SHOP_SFX_VOLUME.set(clamped);
            if (save) {
                CLIENT_SPEC.save();
            }
        }
    }

    public static void resetClientAudioDefaults() {
        if (CLIENT_SPEC.isLoaded()) {
            CLIENT_ENABLE_SHOP_BGM.set(true);
            CLIENT_SHOP_BGM_VOLUME.set(0.85);
            CLIENT_ENABLE_SHOP_SFX.set(true);
            CLIENT_SHOP_SFX_VOLUME.set(1.0);
            CLIENT_SPEC.save();
        }
    }

    public static int getClientCustomAccentRgb() {
        if (!CLIENT_SPEC.isLoaded()) {
            return -1;
        }
        String raw = CLIENT_ACCENT_COLOR.get();
        if (raw == null || raw.isBlank()) {
            return -1;
        }
        String hex = raw.trim();
        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        } else if (hex.startsWith("0x") || hex.startsWith("0X")) {
            hex = hex.substring(2);
        }
        if (hex.length() != 6) {
            return -1;
        }
        try {
            return Integer.parseInt(hex, 16) & 0x00FFFFFF;
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    public static void setClientThemePreset(UiThemePreset preset) {
        if (CLIENT_SPEC.isLoaded() && preset != null) {
            CLIENT_THEME_PRESET.set(preset);
            CLIENT_SPEC.save();
        }
    }

    public static void setClientUiOpacity(double value, boolean save) {
        if (CLIENT_SPEC.isLoaded()) {
            double clamped = Math.max(0.35, Math.min(1.5, Math.round(value * 100.0) / 100.0));
            CLIENT_UI_OPACITY.set(clamped);
            if (save) {
                CLIENT_SPEC.save();
            }
        }
    }

    public static void setClientCornerRadiusScale(double value, boolean save) {
        if (CLIENT_SPEC.isLoaded()) {
            double clamped = Math.max(0.0, Math.min(1.5, Math.round(value * 100.0) / 100.0));
            CLIENT_CORNER_RADIUS_SCALE.set(clamped);
            if (save) {
                CLIENT_SPEC.save();
            }
        }
    }

    public static void setClientAccentColor(String hex) {
        if (CLIENT_SPEC.isLoaded()) {
            CLIENT_ACCENT_COLOR.set(hex == null ? "" : hex.trim());
            CLIENT_SPEC.save();
        }
    }

    public static void setClientWindowSizeMode(WindowSizeMode mode) {
        if (CLIENT_SPEC.isLoaded() && mode != null) {
            CLIENT_WINDOW_SIZE.set(mode);
            CLIENT_SPEC.save();
        }
    }

    public static void saveClientConfig() {
        if (CLIENT_SPEC.isLoaded()) {
            CLIENT_SPEC.save();
        }
    }

    public static void resetClientThemeDefaults() {
        if (CLIENT_SPEC.isLoaded()) {
            CLIENT_THEME_PRESET.set(UiThemePreset.DARK_GLASS);
            CLIENT_UI_OPACITY.set(1.0);
            CLIENT_CORNER_RADIUS_SCALE.set(1.0);
            CLIENT_ACCENT_COLOR.set("");
            CLIENT_SPEC.save();
        }
    }

    private NekoShopConfig() {
    }
}
