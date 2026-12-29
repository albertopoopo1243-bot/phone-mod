package dev.blockphone.mixin;

import dev.blockphone.client.ClientPhone;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin<T extends LivingEntity> extends HumanoidModel<T> {
    @Shadow @Final public ModelPart leftSleeve;

    private PlayerModelMixin(ModelPart root) {
        super(root);
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void blockphone$raiseArm(T entity, float limbSwing, float limbSwingAmount, float age, float yaw,
                                     float pitch, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayer player && ClientPhone.isOut(player.getUUID())
                && player.getOffhandItem().isEmpty()) {
            leftArm.xRot = -0.9f;
            leftArm.yRot = 0.15f;
            leftSleeve.copyFrom(leftArm);
        }
    }
}
