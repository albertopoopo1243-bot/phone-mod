package dev.blockphone.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.blockphone.client.HeldPhone;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Inject(method = "renderHandsWithItems", at = @At("TAIL"))
    private void blockphone$drawPhone(float partialTick, PoseStack pose, MultiBufferSource.BufferSource buffers,
                                      LocalPlayer player, int light, CallbackInfo ci) {
        HeldPhone.render(pose, buffers, player, light);
    }
}
