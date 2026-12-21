package cn.dancingsnow.nekoshop.ui;

import com.lowdragmc.lowdraglib.gui.modular.IUIHolder;
import com.lowdragmc.lowdraglib.gui.modular.ModularUI;
import net.minecraft.world.entity.player.Player;

public final class ShopUIHolder implements IUIHolder {
    private final boolean remote;

    public ShopUIHolder(boolean remote) {
        this.remote = remote;
    }

    @Override
    public ModularUI createUI(Player entityPlayer) {
        int[] dims = ShopRootWidget.resolvePreferredDimensions(remote);
        int width = dims[0];
        int height = dims[1];
        ModularUI ui = new ModularUI(width, height, this, entityPlayer);
        ui.widget(new ShopRootWidget(entityPlayer, width, height));
        return ui;
    }

    @Override
    public boolean isInvalid() {
        return false;
    }

    @Override
    public boolean isRemote() {
        return remote;
    }

    @Override
    public void markAsDirty() {
    }
}
