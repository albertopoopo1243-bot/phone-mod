package dev.blockphone.voice;

import de.maxhenkel.voicechat.api.Group;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStoppedEvent;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** The only class that talks to Simple Voice Chat. Each phone call is a hidden voice group. */
public final class VoiceBridge implements VoicechatPlugin {
    private static volatile VoicechatServerApi api;
    private static final Map<UUID, Group> GROUPS = new HashMap<>();
    private static final Set<UUID> MUTED = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Long> SPOKE = new ConcurrentHashMap<>();

    @Override
    public String getPluginId() {
        return "blockphone";
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(VoicechatServerStartedEvent.class, e -> api = e.getVoicechat());
        registration.registerEvent(VoicechatServerStoppedEvent.class, e -> {
            api = null;
            GROUPS.clear();
            MUTED.clear();
            SPOKE.clear();
        });
        registration.registerEvent(MicrophonePacketEvent.class, VoiceBridge::onMicrophone);
    }

    private static void onMicrophone(MicrophonePacketEvent event) {
        VoicechatConnection sender = event.getSenderConnection();
        if (sender == null) return;
        UUID id = sender.getPlayer().getUuid();
        if (MUTED.contains(id) && sender.isInGroup()) {
            event.cancel();
        } else if (event.getPacket().getOpusEncodedData().length > 0) {
            SPOKE.put(id, System.currentTimeMillis());
        }
    }

    /** @return false if the player has no working voice chat */
    public static boolean join(UUID callId, UUID player, boolean speaker) {
        VoicechatServerApi a = api;
        if (a == null) return false;
        VoicechatConnection connection = a.getConnectionOf(player);
        if (connection == null) return false;
        Group group = GROUPS.computeIfAbsent(callId, id -> a.groupBuilder()
                .setName("Phone call " + id.toString().substring(0, 4))
                .setPassword(UUID.randomUUID().toString())
                .setPersistent(false)
                .setHidden(true)
                .setType(speaker ? Group.Type.OPEN : Group.Type.NORMAL)
                .build());
        connection.setGroup(group);
        return true;
    }

    public static void leave(UUID player) {
        MUTED.remove(player);
        VoicechatServerApi a = api;
        if (a == null) return;
        VoicechatConnection connection = a.getConnectionOf(player);
        if (connection != null) connection.setGroup(null);
    }

    public static boolean toggleMute(UUID player) {
        if (MUTED.remove(player)) return false;
        MUTED.add(player);
        return true;
    }

    public static boolean isMuted(UUID player) {
        return MUTED.contains(player);
    }

    public static boolean isTalking(UUID player) {
        Long last = SPOKE.get(player);
        return last != null && System.currentTimeMillis() - last < 350 && !MUTED.contains(player);
    }

    /** Drop bookkeeping for calls that have ended. */
    public static void keepOnly(Set<UUID> liveCalls) {
        GROUPS.keySet().retainAll(liveCalls);
    }
}
