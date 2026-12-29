package dev.blockphone.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.blockphone.BlockPhone;
import dev.blockphone.core.PhoneUI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** First-person phone: an extra hand holding it, so both real hands keep their items. */
public final class HeldPhone {
    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, LocalPlayer player, int light) {
        Minecraft mc = Minecraft.getInstance();
        if (!ClientPhone.out || player.isInvisible() || mc.screen instanceof PhoneScreen) return;
        float side = ClientPhone.leftSide ? -1 : 1;

        pose.pushPose();
        pose.translate(side * 0.44f, -0.17f, -0.86f);
        pose.mulPose(Axis.YP.rotationDegrees(-side * 14));
        pose.mulPose(Axis.XP.rotationDegrees(-4));

        // the arm, coming up from the bottom of the view to the base of the phone
        PlayerRenderer renderer = (PlayerRenderer) mc.getEntityRenderDispatcher().getRenderer(player);
        pose.pushPose();
        pose.translate(side * 0.06f, -0.28f, -0.09f);
        pose.mulPose(Axis.ZP.rotationDegrees(side * 20));
        pose.mulPose(Axis.XP.rotationDegrees(-25));
        pose.scale(0.75f, 0.75f, 0.75f);
        pose.translate(-side * 6 / 16f, -12 / 16f, 0);
        if (side > 0) renderer.renderRightHand(pose, buffers, light, player);
        else renderer.renderLeftHand(pose, buffers, light, player);
        pose.popPose();

        pose.scale(0.66f, 0.66f, 0.66f);
        mc.getItemRenderer().renderStatic(new ItemStack(BlockPhone.PHONE), ItemDisplayContext.NONE, light,
                OverlayTexture.NO_OVERLAY, pose, buffers, player.level(), 0);
        buffers.endBatch();

        // live screen, just in front of the glass (model pixels: x 4.5..11.5, y 0.5..15.5)
        pose.translate(-3.5f / 16, 7.5f / 16, 0.47f / 16);
        float sx = (7f / 16) / PhoneUI.W, sy = (15f / 16) / PhoneUI.H;
        pose.scale(sx, -sy, sx);
        PhoneUI.draw(new WorldCanvas(pose, buffers), ClientPhone.state, ClientPhone.ACTIONS);
        buffers.endBatch();
        pose.popPose();
    }
}
