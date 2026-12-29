package dev.blockphone.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.blockphone.BlockPhone;
import dev.blockphone.Net;
import dev.blockphone.core.CallManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionResultHolder;
import org.lwjgl.glfw.GLFW;

public final class BlockPhoneClient implements ClientModInitializer {
    public static KeyMapping holdKey, useKey;

    @Override
    public void onInitializeClient() {
        holdKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.blockphone.hold",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.blockphone"));
        useKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.blockphone.use",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.blockphone"));

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(ClientPhone::reset));
        ClientPlayNetworking.registerGlobalReceiver(Net.Call.TYPE, (p, ctx) -> ClientPhone.onCall(p));
        ClientPlayNetworking.registerGlobalReceiver(Net.Live.TYPE, (p, ctx) -> ClientPhone.onLive(p));
        ClientPlayNetworking.registerGlobalReceiver(Net.Game.TYPE, (p, ctx) -> ClientPhone.onGame(p));
        ClientPlayNetworking.registerGlobalReceiver(Net.Notice.TYPE, (p, ctx) -> ClientPhone.onNotice(p));
        ClientPlayNetworking.registerGlobalReceiver(Net.Status.TYPE, (p, ctx) -> ClientPhone.onStatus(p));

        ClientTickEvents.END_CLIENT_TICK.register(BlockPhoneClient::tick);

        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (level.isClientSide && player.getItemInHand(hand).is(BlockPhone.PHONE)) open();
            return InteractionResultHolder.pass(player.getItemInHand(hand));
        });

        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof PlayerRenderer playerRenderer) {
                helper.register(new PhoneLayer(playerRenderer));
            }
        });

        // small call timer for when the phone is in your pocket
        HudRenderCallback.EVENT.register((graphics, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (ClientPhone.out || mc.options.hideGui || ClientPhone.state.callPhase != CallManager.ACTIVE) return;
            int seconds = ClientPhone.state.callTicks / 20;
            graphics.drawString(mc.font, String.format("On call %02d:%02d", seconds / 60, seconds % 60),
                    6, 6, 0xFF55FF77);
        });
    }

    private static void tick(Minecraft mc) {
        ClientPhone.tick(mc);
        if (mc.player == null) return;
        while (holdKey.consumeClick()) {
            if (mc.player.isShiftKeyDown() && ClientPhone.out) {
                ClientPhone.leftSide = !ClientPhone.leftSide;
            } else if (ClientPhone.hasPhone()) {
                ClientPhone.setOut(!ClientPhone.out);
            } else {
                needPhone(mc);
            }
        }
        while (useKey.consumeClick()) open();
    }

    private static void open() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) return;
        if (!ClientPhone.hasPhone()) {
            needPhone(mc);
            return;
        }
        ClientPhone.setOut(true);
        mc.setScreen(new PhoneScreen());
    }

    private static void needPhone(Minecraft mc) {
        mc.player.displayClientMessage(net.minecraft.network.chat.Component.translatable("blockphone.need_phone"), true);
    }
}
