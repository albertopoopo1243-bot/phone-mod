package dev.blockphone.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.blockphone.core.Canvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

import java.util.UUID;

/** Paints the same screen onto the glass of the 3D phone. The pose is already in screen units. */
final class WorldCanvas implements Canvas {
    private static final float LAYER = 0.003f;
    private final PoseStack pose;
    private final MultiBufferSource buffers;
    private float z;

    WorldCanvas(PoseStack pose, MultiBufferSource buffers) {
        this.pose = pose;
        this.buffers = buffers;
    }

    @Override
    public void rect(float x, float y, float w, float h, int argb) {
        z += LAYER;
        Matrix4f m = pose.last().pose();
        VertexConsumer out = buffers.getBuffer(RenderType.textBackground());
        out.addVertex(m, x, y, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        out.addVertex(m, x, y + h, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        out.addVertex(m, x + w, y + h, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        out.addVertex(m, x + w, y, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
    }

    @Override
    public void text(String text, float x, float y, int argb, float scale) {
        z += LAYER;
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(scale, scale, 1);
        Minecraft.getInstance().font.drawInBatch(text, 0, 0, argb, false, pose.last().pose(), buffers,
                Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    @Override
    public int textWidth(String text) {
        return Minecraft.getInstance().font.width(text);
    }

    @Override
    public void skin(UUID player, int u, int v, int uw, int vh, float x, float y, float w, float h) {
        z += LAYER;
        Matrix4f m = pose.last().pose();
        VertexConsumer out = buffers.getBuffer(RenderType.text(Skins.of(player)));
        float u0 = u / 64f, v0 = v / 64f, u1 = (u + uw) / 64f, v1 = (v + vh) / 64f;
        out.addVertex(m, x, y, z).setColor(0xFFFFFFFF).setUv(u0, v0).setLight(LightTexture.FULL_BRIGHT);
        out.addVertex(m, x, y + h, z).setColor(0xFFFFFFFF).setUv(u0, v1).setLight(LightTexture.FULL_BRIGHT);
        out.addVertex(m, x + w, y + h, z).setColor(0xFFFFFFFF).setUv(u1, v1).setLight(LightTexture.FULL_BRIGHT);
        out.addVertex(m, x + w, y, z).setColor(0xFFFFFFFF).setUv(u1, v0).setLight(LightTexture.FULL_BRIGHT);
    }
}
