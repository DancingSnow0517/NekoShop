package cn.dancingsnow.nekoshop.ui;

import com.lowdragmc.lowdraglib.gui.util.DrawerHelper;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

public class CategoryEntryWidget extends Widget {
    private static final int BG_NORMAL = 0x380E1118;
    private static final int BG_HOVER = 0x661C2432;
    private static final int BG_SELECTED = 0x78142C38;
    private static final int BORDER_NORMAL = 0x2EFFFFFF;
    private static final int BORDER_SELECTED = 0xAA55FFFF;
    private static final int ACCENT_BAR = 0xFF55FFFF;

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

    @Override
    @OnlyIn(Dist.CLIENT)
    public void drawInBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        int x = getPositionX();
        int y = getPositionY();
        int w = getSizeWidth();
        int h = getSizeHeight();
        boolean hovered = isEffectivelyActive() && isMouseOverElement(mouseX, mouseY);

        int bg = selected ? BG_SELECTED : (hovered ? BG_HOVER : BG_NORMAL);
        int border = selected ? BORDER_SELECTED : BORDER_NORMAL;

        graphics.fill(x, y, x + w, y + h, border);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);

        if (selected) {
            graphics.fill(x + 1, y + 1, x + 3, y + h - 1, ACCENT_BAR);
        }

        // 12x12 scaled item icon via LDLib DrawerHelper (proper depth test for 3D models like chests)
        if (!icon.isEmpty()) {
            float scale = 0.75F;
            PoseStack pose = graphics.pose();
            pose.pushPose();
            pose.scale(scale, scale, 1.0F);
            pose.translate((x + 5) / scale, (y + (h - 12) / 2.0F) / scale, -200.0F);
            DrawerHelper.drawItemStack(graphics, icon, 0, 0, -1, null);
            pose.popPose();
        }

        Font font = Minecraft.getInstance().font;
        int textX = x + 19;
        int maxW = Math.max(8, w - 22);
        FormattedCharSequence clipped = font.width(label) > maxW
                ? Language.getInstance().getVisualOrder(FormattedText.composite(
                        font.substrByWidth(label, Math.max(4, maxW - font.width(".."))),
                        FormattedText.of("..")))
                : label.getVisualOrderText();
        int textColor = selected ? 0xFF55FFFF : (hovered ? 0xFFFFFFFF : 0xFFD8DFEB);
        graphics.drawString(font, clipped, textX, y + (h - 8) / 2, textColor, true);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void drawInForeground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        super.drawInForeground(graphics, mouseX, mouseY, partialTicks);
        if (isEffectivelyActive() && isMouseOverElement(mouseX, mouseY) && !tooltips.isEmpty()
                && gui != null && gui.getModularUIGui() != null) {
            gui.getModularUIGui().setHoverTooltip(tooltips, ItemStack.EMPTY, null, null);
        }
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (isEffectivelyActive() && button == 0 && isMouseOverElement(mouseX, mouseY)) {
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
