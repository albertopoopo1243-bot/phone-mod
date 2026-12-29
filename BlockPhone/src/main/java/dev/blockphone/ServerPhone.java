package dev.blockphone;

import dev.blockphone.core.CallManager;
import dev.blockphone.core.GameHub;
import dev.blockphone.core.PhoneUI;
import dev.blockphone.voice.VoiceBridge;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.*;

/** The server side: it owns every call and match, so clients can't fake them. */
public final class ServerPhone {
    private static MinecraftServer server;
    private static CallManager calls;
    private static GameHub games;
    private static final Set<UUID> OUT = new HashSet<>();
    private static int ticks;

    static void register() {
        ServerLifecycleEvents.SERVER_STARTING.register(s -> {
            server = s;
            OUT.clear();
            calls = new CallManager(callListener());
            games = new GameHub(gameListener());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> server = null);
        ServerTickEvents.END_SERVER_TICK.register(s -> tick());
        ServerPlayConnectionEvents.JOIN.register((handler, sender, s) -> {
            for (UUID id : OUT) sender.sendPacket(new Net.Status(id, true));
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, s) -> {
            UUID id = handler.player.getUUID();
            calls.hangUp(id);
            games.remove(id);
            setOut(id, false);
        });
        ServerPlayNetworking.registerGlobalReceiver(Net.Action.TYPE,
                (payload, context) -> handle(context.player(), payload));
    }

    private static boolean hasPhone(ServerPlayer player) {
        return player.getInventory().hasAnyOf(Set.of(BlockPhone.PHONE));
    }

    private static ServerPlayer player(UUID id) {
        return server == null ? null : server.getPlayerList().getPlayer(id);
    }

    private static String name(UUID id) {
        ServerPlayer p = id == null ? null : player(id);
        return p == null ? "" : p.getGameProfile().getName();
    }

    private static void send(UUID to, CustomPacketPayload payload) {
        ServerPlayer p = player(to);
        if (p != null) ServerPlayNetworking.send(p, payload);
    }

    private static void toast(UUID to, String text) {
        send(to, new Net.Notice(0, text, 0));
    }

    private static void setOut(UUID id, boolean out) {
        boolean changed = out ? OUT.add(id) : OUT.remove(id);
        if (!changed) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(p, new Net.Status(id, out));
        }
    }

    private static void handle(ServerPlayer player, Net.Action a) {
        UUID id = player.getUUID();
        // leaving things is always allowed; everything else needs a phone
        switch (a.action()) {
            case "hangup" -> calls.hangUp(id);
            case "game_leave" -> games.leave(id);
            case "game_decline" -> games.decline(id);
            case "out" -> setOut(id, a.arg() == 1 && hasPhone(player));
            default -> {
                if (hasPhone(player)) handleWithPhone(player, a);
            }
        }
    }

    private static void handleWithPhone(ServerPlayer player, Net.Action a) {
        UUID id = player.getUUID();
        ServerPlayer target = player(a.target());
        boolean reachable = target != null && hasPhone(target);
        switch (a.action()) {
            case "call" -> {
                if (reachable) calls.call(id, a.target());
                else toast(id, "They don't have a phone");
            }
            case "accept" -> calls.accept(id);
            case "mute" -> {
                if (calls.phase(id) == CallManager.ACTIVE) {
                    VoiceBridge.toggleMute(id);
                    sendCall(id);
                }
            }
            case "speaker" -> calls.toggleSpeaker(id);
            case "message" -> {
                if (calls.phase(id) != CallManager.ACTIVE || a.arg() < 0 || a.arg() >= PhoneUI.QUICK.length) return;
                String line = name(id) + ": " + PhoneUI.QUICK[a.arg()];
                for (UUID m : calls.callOf(id).members) send(m, new Net.Notice(1, line, 0));
            }
            case "game_solo" -> games.solo(id, a.arg());
            case "game_invite" -> {
                if (reachable) games.invite(id, a.target(), a.arg());
                else toast(id, "They don't have a phone");
            }
            case "game_accept" -> games.accept(id);
            case "game_input" -> games.input(id, a.arg());
            default -> { }
        }
    }

    private static void sendCall(UUID to) {
        int phase = calls.phase(to);
        List<UUID> ids = new ArrayList<>();
        CallManager.Call call = calls.callOf(to);
        if (phase == CallManager.INCOMING) {
            ids.add(calls.inviterOf(to));
        } else if (call != null) {
            for (UUID m : call.members) if (!m.equals(to)) ids.add(m);
            if (phase == CallManager.OUTGOING) ids.addAll(call.invited);
        }
        List<String> names = ids.stream().map(ServerPhone::name).toList();
        send(to, new Net.Call(phase, ids, names, VoiceBridge.isMuted(to), call != null && call.speaker));
    }

    private static CallManager.Listener callListener() {
        return new CallManager.Listener() {
            @Override
            public void connect(UUID callId, UUID player, boolean speaker) {
                if (!VoiceBridge.join(callId, player, speaker)) toast(player, "Voice chat isn't connected!");
            }

            @Override
            public void disconnect(UUID player) { VoiceBridge.leave(player); }

            @Override
            public void changed(UUID player) { sendCall(player); }

            @Override
            public void notice(UUID player, String message) { toast(player, message); }
        };
    }

    private static GameHub.Listener gameListener() {
        return new GameHub.Listener() {
            @Override
            public void state(UUID player, int type, int you, int[] snapshot, UUID opponent) {
                send(player, new Net.Game(type, you, snapshot, name(opponent)));
            }

            @Override
            public void invite(UUID player, UUID from, int type) {
                send(player, new Net.Notice(2, name(from), type));
            }

            @Override
            public void notice(UUID player, String message) { toast(player, message); }
        };
    }

    private static void tick() {
        ticks++;
        calls.tick();
        games.tick();
        if (ticks % 4 == 0) videoFeeds();
        if (ticks % 20 == 0) {
            // dropping or losing the phone ends everything
            Set<UUID> live = new HashSet<>();
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                UUID id = p.getUUID();
                if (!hasPhone(p)) {
                    if (calls.phase(id) != CallManager.IDLE) calls.hangUp(id);
                    games.leave(id);
                    setOut(id, false);
                }
                CallManager.Call call = calls.callOf(id);
                if (call != null) live.add(call.id);
            }
            VoiceBridge.keepOnly(live);
        }
    }

    private static void videoFeeds() {
        for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
            UUID id = viewer.getUUID();
            if (calls.phase(id) != CallManager.ACTIVE) continue;
            for (UUID member : calls.callOf(id).members) {
                ServerPlayer p = player(member);
                if (p == null) continue;
                EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
                int[] data = new int[7];
                for (int i = 0; i < 4; i++) data[i] = armorColor(p.getItemBySlot(slots[i]));
                data[4] = (int) Math.ceil(p.getHealth());
                data[5] = VoiceBridge.isTalking(member) ? 1 : 0;
                data[6] = p.level().isNight() ? 1 : 0;
                ItemStack held = p.getMainHandItem();
                String label = held.isEmpty() ? "" : held.getHoverName().getString();
                ServerPlayNetworking.send(viewer, new Net.Live(member, data,
                        label.substring(0, Math.min(64, label.length()))));
            }
        }
    }

    private static int armorColor(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        String item = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if (item.startsWith("netherite")) return 0xF04A4048;
        if (item.startsWith("diamond")) return 0xE04AE0D8;
        if (item.startsWith("iron")) return 0xE0D8D8D8;
        if (item.startsWith("golden")) return 0xE0F4D03F;
        if (item.startsWith("chainmail")) return 0xC08A8A8A;
        if (item.startsWith("leather")) return 0xE0A0653A;
        if (item.startsWith("turtle")) return 0xE03FAF5A;
        return 0;
    }
}
