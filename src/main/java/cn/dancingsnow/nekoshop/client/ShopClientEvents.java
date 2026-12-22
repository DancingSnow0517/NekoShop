package cn.dancingsnow.nekoshop.client;

import cn.dancingsnow.nekoshop.config.NekoShopConfig;
import cn.dancingsnow.nekoshop.integration.ModIntegrations;
import cn.dancingsnow.nekoshop.network.NekoShopNetwork;
import cn.dancingsnow.nekoshop.network.ServerboundOpenShopPacket;
import cn.dancingsnow.nekoshop.registry.ModItems;
import cn.dancingsnow.nekoshop.ui.ShopUiDraw;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import org.lwjgl.glfw.GLFW;

/**
 * Client-only UX hooks:
 * <ul>
 *     <li>Global shop keybind (default: {@code O}, server-togglable via {@code allowKeybindOpen})</li>
 *     <li>Vanilla inventory screen upper-left quick-access shop button (auto-shown when FTB Library is absent)</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
public final class ShopClientEvents {
    public static final KeyMapping OPEN_SHOP_KEY = new KeyMapping(
            "key.nekoshop.open_shop",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_O,
            "key.categories.nekoshop"
    );

    private ShopClientEvents() {
    }

    public static void registerModBus(IEventBus modBus) {
        modBus.addListener(ShopClientEvents::onRegisterKeyMappings);
    }

    public static void registerForgeBus() {
        MinecraftForge.EVENT_BUS.addListener(ShopClientEvents::onClientTick);
        MinecraftForge.EVENT_BUS.addListener(ShopClientEvents::onScreenInit);
        ShopBgmManager.registerForgeBus();
    }

    private static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_SHOP_KEY);
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) {
            return;
        }
        while (OPEN_SHOP_KEY.consumeClick()) {
            NekoShopNetwork.sendToServer(new ServerboundOpenShopPacket(ServerboundOpenShopPacket.OpenSource.KEYBIND));
        }
    }

    private static void onScreenInit(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (!(screen instanceof InventoryScreen) && !(screen instanceof CreativeModeInventoryScreen)) {
            return;
        }
        if (NekoShopConfig.SERVER_SPEC.isLoaded() && !NekoShopConfig.ALLOW_INVENTORY_BUTTON_OPEN.get()) {
            return;
        }
        NekoShopConfig.InventoryButtonMode mode = NekoShopConfig.getClientInventoryButtonMode();
        if (mode == NekoShopConfig.InventoryButtonMode.NEVER) {
            return;
        }
        if (mode == NekoShopConfig.InventoryButtonMode.AUTO
                && ModIntegrations.isLoaded(ModIntegrations.FTB_LIBRARY_MOD_ID)) {
            return;
        }
        event.addListener(new InventoryShopButton(6, 6, 20, 20));
    }

    private static final class InventoryShopButton extends AbstractButton {
        private final ItemStack iconStack = new ItemStack(ModItems.SHOP_TERMINAL.get());

        InventoryShopButton(int x, int y, int width, int height) {
            super(x, y, width, height, Component.translatable("sidebar_button.nekoshop.shop"));
            setTooltip(Tooltip.create(Component.translatable("sidebar_button.nekoshop.shop.tooltip")));
        }

        @Override
        public void onPress() {
            NekoShopNetwork.sendToServer(
                    new ServerboundOpenShopPacket(ServerboundOpenShopPacket.OpenSource.INVENTORY_BUTTON)
            );
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            boolean hovered = isHoveredOrFocused();
            int bg = hovered ? ShopUiDraw.cardHoverBg() : ShopUiDraw.shellBg();
            int border = hovered ? ShopUiDraw.accentWithAlpha(0xDD) : ShopUiDraw.shellBorder();
            ShopUiDraw.drawRoundPanel(graphics, getX(), getY(), width, height, ShopUiDraw.rBtn(), bg, border);
            graphics.renderItem(iconStack, getX() + 2, getY() + 2);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
