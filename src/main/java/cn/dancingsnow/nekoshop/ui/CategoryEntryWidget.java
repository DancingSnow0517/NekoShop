package cn.dancingsnow.nekoshop.ui;

import com.lowdragmc.lowdraglib.gui.util.DrawerHelper;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

public class CategoryEntryWidget extends Widget {
    private static final int BORDER_NORMAL = 0x28D6E2F5;
    private static final int BORDER_HOVER = 0x5899C2E8;

    private final ItemStack icon;
    private final Component label;
    private final boolean selected;
    private final Runnable onClick;
    private final List<Component> tooltips;

    public CategoryEntryWidget(int x, int y, int width, int height,
                               ItemStack icon,
                               Component label,
                               boolean selected,
                               Runnable onClick,
                               List<Component> tooltips) {
        super(x, y, width, height);
        this.icon = icon.copy();
        this.label = label == null ? Component.empty() : label;
        this.selected = selected;
        this.onClick = onClick;
        this.tooltips = tooltips;
        setClientSideWidget();
    }

    private boolean isEffectivelyActive() {
        return isActive() && (parent == null || parent.isActive());
    }

    private boolean isHoveredInBounds(double mouseX, double mouseY) {
        return isEffectivelyActive()
                && isMouseOverElement(mouseX, mouseY)
                && (parent == null || parent.isMouseOverElement(mouseX, mouseY));
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void drawInBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        int x = getPositionX();
        int y = getPositionY();
        int w = getSizeWidth();
        int h = getSizeHeight();
        boolean hovered = isHoveredInBounds(mouseX, mouseY);

        int bg = selected ? ShopUiDraw.catSelectedBg() : (hovered ? ShopUiDraw.catHoverBg() : ShopUiDraw.catNormalBg());
        int border = selected ? ShopUiDraw.accentWithAlpha(0xBF) : (hovered ? BORDER_HOVER : BORDER_NORMAL);

        ShopUiDraw.drawRoundPanel(graphics, x, y, w, h, ShopUiDraw.rBtnSm(), bg, border);

        if (selected) {
            ShopUiDraw.drawPill(graphics, x + 2, y + 3, 2, Math.max(4, h - 6), ShopUiDraw.accent());
        }

        // 12x12 scaled item icon via LDLib DrawerHelper (proper depth test for 3D models like chests)
        if (!icon.isEmpty()) {
            float scale = 0.75F;
            PoseStack pose = graphics.pose();
            pose.pushPose();
            pose.scale(scale, scale, 1.0F);
            pose.translate((x + 6) / scale, (y + (h - 12) / 2.0F) / scale, -200.0F);
            DrawerHelper.drawItemStack(graphics, icon, 0, 0, -1, null);
            pose.popPose();
        }

        Font font = Minecraft.getInstance().font;
        int textX = x + 20;
        int maxW = Math.max(8, w - 23);
        FormattedCharSequence clipped = ShopUiDraw.clipText(font, label, maxW);
        int textColor = selected ? ShopUiDraw.accent() : (hovered ? 0xFFFFFFFF : 0xFFD8DFEB);
        graphics.drawString(font, clipped, textX, y + (h - 8) / 2, textColor, true);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void drawInForeground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        super.drawInForeground(graphics, mouseX, mouseY, partialTicks);
        if (isHoveredInBounds(mouseX, mouseY) && !tooltips.isEmpty()
                && gui != null && gui.getModularUIGui() != null) {
            gui.getModularUIGui().setHoverTooltip(tooltips, ItemStack.EMPTY, null, null);
        }
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && isHoveredInBounds(mouseX, mouseY)) {
            playButtonClickSound();
            onClick.run();
            return true;
        }
        return false;
    }

    public static List<Component> buildTooltip(Component title, Component description) {
        List<Component> list = new ArrayList<>();
        list.add(Component.empty().withStyle(ChatFormatting.AQUA).append(title));
        if (!description.getString().isBlank()) {
            list.add(Component.empty().withStyle(ChatFormatting.GRAY).append(description));
        }
        return list;
    }
}
