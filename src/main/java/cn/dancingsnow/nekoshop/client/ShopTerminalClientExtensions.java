package cn.dancingsnow.nekoshop.client;

import cn.dancingsnow.nekoshop.item.ShopTerminalItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.common.MinecraftForge;

import javax.annotation.Nullable;

public final class ShopTerminalClientExtensions implements IClientItemExtensions {
    public static final ShopTerminalClientExtensions INSTANCE = new ShopTerminalClientExtensions();

    /**
     * Two-handed gentle cradle pose: both arms reach slightly forward and angle inward
     * to hug the cat terminal in front of the player's chest.
     */
    public static final HumanoidModel.ArmPose HOLD_TERMINAL_POSE = HumanoidModel.ArmPose.create(
            "nekoshop_hold_terminal",
            true,
            (model, entity, arm) -> {
                float headFollow = Mth.clamp(model.head.xRot * 0.25F, -0.25F, 0.25F);
                float pitch = -1.15F + headFollow;
                model.rightArm.xRot = pitch;
                model.leftArm.xRot = pitch;
                model.rightArm.yRot = -0.36F;
                model.leftArm.yRot = 0.36F;
                model.rightArm.zRot = -0.04F;
                model.leftArm.zRot = 0.04F;
            }
    );

    private ShopTerminalClientExtensions() {
    }

    public static void registerClientEvents() {
        MinecraftForge.EVENT_BUS.addListener(ShopTerminalClientExtensions::onRenderHand);
    }

    private static void onRenderHand(RenderHandEvent event) {
        if (!event.getItemStack().isEmpty()) {
            return;
        }
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        InteractionHand otherHand = event.getHand() == InteractionHand.MAIN_HAND
                ? InteractionHand.OFF_HAND
                : InteractionHand.MAIN_HAND;
        if (player.getItemInHand(otherHand).getItem() instanceof ShopTerminalItem) {
            event.setCanceled(true);
        }
    }

    @Override
    @Nullable
    public HumanoidModel.ArmPose getArmPose(LivingEntity entityLiving, InteractionHand hand, ItemStack itemStack) {
        if (hand == InteractionHand.MAIN_HAND) {
            return HOLD_TERMINAL_POSE;
        }
        if (hand == InteractionHand.OFF_HAND && entityLiving.getMainHandItem().isEmpty()) {
            return HOLD_TERMINAL_POSE;
        }
        return null;
    }
}
