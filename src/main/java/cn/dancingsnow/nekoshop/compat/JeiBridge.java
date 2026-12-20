package cn.dancingsnow.nekoshop.compat;

import javax.annotation.Nullable;

/**
 * Soft-dependency bridge between NekoShop's client sync and JEI.
 * Contains zero JEI imports so NekoShop runs cleanly without JEI installed.
 */
public final class JeiBridge {
    @Nullable
    private static volatile Runnable clientSyncHook;

    public static void registerClientSyncHook(Runnable hook) {
        clientSyncHook = hook;
    }

    public static void notifyClientShopDataSynced() {
        Runnable hook = clientSyncHook;
        if (hook != null) {
            hook.run();
        }
    }

    private JeiBridge() {
    }
}
