package dev.blockphone.client;

import dev.blockphone.BlockPhone;
import dev.blockphone.Net;
import dev.blockphone.core.CallManager;
import dev.blockphone.core.PhoneState;
import dev.blockphone.core.PhoneUI;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** What this player's phone currently knows. */
public final class ClientPhone {
    public static PhoneState state = new PhoneState();
    public static boolean out;
    public static boolean leftSide = true;
    private static final Set<UUID> OTHERS_OUT = new HashSet<>();

    public static final PhoneUI.Actions ACTIONS = new PhoneUI.Actions() {
        @Override
        public void send(String action, UUID target, int arg) {
            ClientPlayNetworking.send(new Net.Action(action, target == null ? Net.NOBODY : target, arg));
        }

        @Override
        public void toggleFriend(UUID id) {
            if (!state.friends.remove(id)) state.friends.add(id);
            saveFriends();
        }
    };

    private static Path friendsFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("blockphone_friends.txt");
    }

    static void reset() {
        state = new PhoneState();
        out = false;
        OTHERS_OUT.clear();
        try {
            if (Files.exists(friendsFile())) {
                for (String line : Files.readAllLines(friendsFile())) {
                    if (!line.isBlank()) state.friends.add(UUID.fromString(line.trim()));
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            // a damaged friends list shouldn't stop the game
        }
    }

    private static void saveFriends() {
        try {
            Files.write(friendsFile(), state.friends.stream().map(UUID::toString).toList());
        } catch (IOException e) {
            state.toast("Couldn't save friends");
        }
    }

    public static boolean hasPhone() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.getInventory().hasAnyOf(Set.of(BlockPhone.PHONE));
    }

    public static boolean isOut(UUID player) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getUUID().equals(player)) return out;
        return OTHERS_OUT.contains(player);
    }

    static void setOut(boolean value) {
        if (out == value) return;
        out = value;
        ACTIONS.send("out", null, value ? 1 : 0);
    }

    private static void actionBar(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(text), true);
    }

    static void tick(Minecraft mc) {
        if (mc.player == null || mc.getConnection() == null || mc.level == null) return;
        state.ticks++;
        if (state.toastTicks > 0) state.toastTicks--;
        if (state.callPhase == CallManager.ACTIVE) state.callTicks++;
        if (out && !hasPhone()) out = false;

        long time = mc.level.getDayTime() % 24000;
        state.clock = String.format("%d:%02d", (time / 1000 + 6) % 24, time % 1000 * 60 / 1000);

        state.online.clear();
        for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
            UUID id = info.getProfile().getId();
            if (!id.equals(mc.player.getUUID())) {
                state.online.add(new PhoneState.Contact(id, info.getProfile().getName()));
            }
        }
        if (state.self == null || !state.self.id.equals(mc.player.getUUID())) {
            state.self = new PhoneState.Peer(mc.player.getUUID(), mc.player.getGameProfile().getName());
        }

        if (state.callPhase == CallManager.INCOMING && state.ticks % 24 < 9 && state.ticks % 4 == 0) {
            float pitch = 1.0f + (state.ticks % 24) * 0.06f;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), pitch));
        }
    }

    static void onCall(Net.Call p) {
        int before = state.callPhase;
        state.callPhase = p.phase();
        state.muted = p.muted();
        state.speaker = p.speaker();
        Map<UUID, PhoneState.Peer> old = new HashMap<>();
        for (PhoneState.Peer peer : state.peers) old.put(peer.id, peer);
        state.peers.clear();
        for (int i = 0; i < p.ids().size(); i++) {
            PhoneState.Peer peer = old.get(p.ids().get(i));
            if (peer == null) peer = new PhoneState.Peer(p.ids().get(i), p.names().get(i));
            state.peers.add(peer);
        }
        if (before == CallManager.IDLE && p.phase() != CallManager.IDLE) state.callMinimized = false;
        if (p.phase() == CallManager.ACTIVE && before != CallManager.ACTIVE) state.callTicks = 0;
        if (p.phase() == CallManager.INCOMING && before != CallManager.INCOMING && !state.peers.isEmpty()) {
            setOut(true);
            actionBar(state.peers.get(0).name + " is calling! Press "
                    + BlockPhoneClient.useKey.getTranslatedKeyMessage().getString() + " to answer");
        }
        if (p.phase() == CallManager.IDLE && before != CallManager.IDLE) {
            state.flipped = false;
            state.muted = false;
            state.callMinimized = false;
            state.addingToCall = false;
            state.messages.clear();
            state.toast("Call ended");
        }
    }

    static void onLive(Net.Live p) {
        if (p.data().length < 7) return;
        List<PhoneState.Peer> targets = new ArrayList<>(state.peers);
        if (state.self != null) targets.add(state.self);
        for (PhoneState.Peer peer : targets) {
            if (!peer.id.equals(p.id())) continue;
            peer.armor = Arrays.copyOf(p.data(), 4);
            peer.health = p.data()[4];
            peer.talking = p.data()[5] == 1;
            peer.night = p.data()[6] == 1;
            peer.held = p.held();
        }
    }

    static void onGame(Net.Game p) {
        boolean fresh = (state.game == null || state.game[0] == 1) && p.state()[0] == 0;
        state.game = p.state();
        state.gameType = p.game();
        state.you = p.you();
        state.opponent = p.opponent();
        if (fresh) {
            state.page = PhoneState.Page.MATCH;
            state.callMinimized = true;
        }
    }

    static void onNotice(Net.Notice p) {
        if (p.kind() == 2) {
            state.inviteFrom = p.text();
            state.inviteType = p.arg();
            setOut(true);
            actionBar(p.text() + " invited you to a game! Press "
                    + BlockPhoneClient.useKey.getTranslatedKeyMessage().getString());
            return;
        }
        if (p.kind() == 1) state.message(p.text());
        else state.toast(p.text());
        if (!(Minecraft.getInstance().screen instanceof PhoneScreen)) actionBar(p.text());
    }

    static void onStatus(Net.Status p) {
        if (p.out()) OTHERS_OUT.add(p.player());
        else OTHERS_OUT.remove(p.player());
    }
}
