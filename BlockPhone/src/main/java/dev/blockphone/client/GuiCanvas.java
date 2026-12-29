package dev.blockphone.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.blockphone.core.Canvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.UUID;

/** Paints the phone screen onto a flat GUI. */
final class GuiCanvas implements Canvas {
    private final GuiGraphics g;

    GuiCanvas(GuiGraphics g) {
        this.g = g;
    }

    @Override
    public void rect(float x, float y, float w, float h, int argb) {
        g.pose().pushPose();
        g.pose().scale(0.25f, 0.25f, 1); // quarter units keep curves smooth
        g.fill(Math.round(x * 4), Math.round(y * 4), Math.round((x + w) * 4), Math.round((y + h) * 4), argb);
        g.pose().popPose();
    }

    @Override
    public void text(String text, float x, float y, int argb, float scale) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(Minecraft.getInstance().font, text, 0, 0, argb, false);
        g.pose().popPose();
    }

    @Override
    public int textWidth(String text) {
        return Minecraft.getInstance().font.width(text);
    }

    @Override
    public void skin(UUID player, int u, int v, int uw, int vh, float x, float y, float w, float h) {
        RenderSystem.enableBlend();
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(w / (uw * 16f), h / (vh * 16f), 1);
        g.blit(Skins.of(player), 0, 0, uw * 16, vh * 16, u, v, uw, vh, 64, 64);
        g.pose().popPose();
    }
}
