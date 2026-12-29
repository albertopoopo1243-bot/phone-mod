package dev.blockphone.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.blockphone.BlockPhone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Third person: the phone in the player's left hand, alongside whatever else it holds. */
public final class PhoneLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public PhoneLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float age, float yaw, float pitch) {
        if (player.isInvisible() || !ClientPhone.isOut(player.getUUID())) return;
        pose.pushPose();
        getParentModel().leftArm.translateAndRotate(pose);
        pose.translate(1 / 16f, 10 / 16f, -2.6f / 16f);
        if (player.getOffhandItem().isEmpty()) pose.mulPose(Axis.XP.rotation(0.9f)); // undo the raised arm
        pose.mulPose(Axis.ZP.rotationDegrees(180)); // entity models are drawn upside down
        pose.scale(0.55f, 0.55f, 0.55f);
        pose.translate(0, 0.28f, 0);
        Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(BlockPhone.PHONE),
                ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buffers, player.level(), 0);
        pose.popPose();
    }
}
