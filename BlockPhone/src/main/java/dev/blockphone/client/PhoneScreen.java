package dev.blockphone.client;

import dev.blockphone.core.GameHub;
import dev.blockphone.core.PhoneState;
import dev.blockphone.core.PhoneUI;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** The big, clickable phone. */
public final class PhoneScreen extends Screen {
    private List<PhoneUI.Hit> hits = List.of();
    private float scale, left, top;
    private int steering;

    public PhoneScreen() {
        super(Component.literal("Phone"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        // no blur: you can still see what's coming at you
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        scale = Math.min((height - 20) / (float) PhoneUI.H, (width - 20) / (float) PhoneUI.W);
        left = (width - PhoneUI.W * scale) / 2;
        top = (height - PhoneUI.H * scale) / 2;
        int l = (int) left, t = (int) top, r = (int) (left + PhoneUI.W * scale), b = (int) (top + PhoneUI.H * scale);
        g.fill(l - 6, t - 3, r + 6, b + 3, 0xFF1A1B20);
        g.fill(l - 3, t - 6, r + 3, b + 6, 0xFF1A1B20);
        g.fill(l - 3, t - 3, r + 3, b + 3, 0xFF050506);
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.pose().scale(scale, scale, 1);
        hits = PhoneUI.draw(new GuiCanvas(g), ClientPhone.state, ClientPhone.ACTIONS);
        g.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double x = (mouseX - left) / scale, y = (mouseY - top) / scale;
        for (int i = hits.size() - 1; i >= 0; i--) {
            if (hits.get(i).contains(x, y)) {
                hits.get(i).run().run();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (inPong()) ClientPhone.ACTIONS.send("game_input", null, 0);
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        ClientPhone.state.scroll -= (int) Math.signum(scrollY);
        return true;
    }

    private boolean inMatch() {
        return ClientPhone.state.page == PhoneState.Page.MATCH;
    }

    private boolean inPong() {
        return inMatch() && ClientPhone.state.gameType == GameHub.PONG;
    }

    private static int direction(int key) {
        return switch (key) {
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_W -> 0;
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_D -> 1;
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_S -> 2;
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_A -> 3;
            default -> -1;
        };
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        int dir = direction(key);
        if (inMatch() && dir >= 0) {
            if (!inPong()) {
                ClientPhone.ACTIONS.send("game_input", null, dir);
            } else if (dir == 1 || dir == 3) {
                int wanted = dir == 1 ? 1 : -1;
                if (steering != wanted) {
                    steering = wanted;
                    ClientPhone.ACTIONS.send("game_input", null, wanted);
                }
            }
            return true;
        }
        if (BlockPhoneClient.useKey.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean keyReleased(int key, int scan, int modifiers) {
        int dir = direction(key);
        if (inPong() && ((dir == 1 && steering == 1) || (dir == 3 && steering == -1))) {
            steering = 0;
            ClientPhone.ACTIONS.send("game_input", null, 0);
            return true;
        }
        return super.keyReleased(key, scan, modifiers);
    }

    @Override
    public void removed() {
        if (inPong()) ClientPhone.ACTIONS.send("game_input", null, 0);
    }
}
