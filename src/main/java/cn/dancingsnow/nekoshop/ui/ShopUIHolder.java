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
        ModularUI ui = new ModularUI(ShopRootWidget.GUI_WIDTH, ShopRootWidget.GUI_HEIGHT, this, entityPlayer);
        ui.widget(new ShopRootWidget(entityPlayer));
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
