package dev.blockphone.core;

import java.util.*;

/** Who is ringing whom and who is on which call. No Minecraft code, so it can be tested alone. */
public final class CallManager {
    public static final int RING_TICKS = 30 * 20, MAX_MEMBERS = 6;
    public static final int IDLE = 0, INCOMING = 1, OUTGOING = 2, ACTIVE = 3;

    public interface Listener {
        /** Put the player in the voice group for this call. */
        void connect(UUID callId, UUID player, boolean speaker);
        void disconnect(UUID player);
        /** The player's call screen needs refreshing. */
        void changed(UUID player);
        void notice(UUID player, String message);
    }

    public static final class Call {
        public UUID id = UUID.randomUUID();
        public final Set<UUID> members = new LinkedHashSet<>();
        public final Set<UUID> invited = new LinkedHashSet<>();
        public boolean speaker;
        private final Set<UUID> connected = new HashSet<>();
    }

    private record Invite(Call call, UUID from, long expires) {}

    private final Map<UUID, Call> calls = new HashMap<>();
    private final Map<UUID, Invite> invites = new HashMap<>();
    private final Listener listener;
    private long now;

    public CallManager(Listener listener) {
        this.listener = listener;
    }

    /** The call a player has joined or is dialling, else null. */
    public Call callOf(UUID player) { return calls.get(player); }

    public UUID inviterOf(UUID player) {
        Invite i = invites.get(player);
        return i == null ? null : i.from;
    }

    public int phase(UUID player) {
        if (invites.containsKey(player)) return INCOMING;
        Call c = calls.get(player);
        if (c == null) return IDLE;
        return c.members.size() > 1 ? ACTIVE : OUTGOING;
    }

    /** Also used by the "add" button to bring a third person into a call. */
    public void call(UUID from, UUID to) {
        if (from.equals(to) || invites.containsKey(from)) return;
        if (calls.containsKey(to) || invites.containsKey(to)) {
            listener.notice(from, "They're on another call");
            return;
        }
        Call c = calls.get(from);
        if (c == null) {
            c = new Call();
            c.members.add(from);
            calls.put(from, c);
        }
        if (c.members.size() + c.invited.size() >= MAX_MEMBERS) {
            listener.notice(from, "This call is full");
            return;
        }
        c.invited.add(to);
        invites.put(to, new Invite(c, from, now + RING_TICKS));
        listener.changed(to);
        refresh(c);
    }

    public void accept(UUID player) {
        Invite i = invites.remove(player);
        if (i == null) return;
        Call c = i.call;
        c.invited.remove(player);
        c.members.add(player);
        calls.put(player, c);
        // the caller joins voice only now, so ringing never cuts them off from nearby players
        for (UUID m : c.members) {
            if (c.connected.add(m)) listener.connect(c.id, m, c.speaker);
        }
        refresh(c);
    }

    /** Declines a ringing call, or leaves the current one. */
    public void hangUp(UUID player) {
        Invite i = invites.remove(player);
        if (i != null) {
            i.call.invited.remove(player);
            listener.changed(player);
            listener.notice(i.from, "Call declined");
            settle(i.call);
            return;
        }
        Call c = calls.remove(player);
        if (c == null) return;
        c.members.remove(player);
        if (c.connected.remove(player)) listener.disconnect(player);
        listener.changed(player);
        settle(c);
    }

    public void toggleSpeaker(UUID player) {
        Call c = calls.get(player);
        if (c == null) return;
        c.speaker = !c.speaker;
        c.id = UUID.randomUUID(); // a voice group's type is fixed, so move everyone to a new one
        for (UUID m : c.connected) listener.connect(c.id, m, c.speaker);
        refresh(c);
    }

    public void tick() {
        now++;
        List<UUID> expired = new ArrayList<>();
        invites.forEach((p, i) -> { if (now >= i.expires) expired.add(p); });
        for (UUID p : expired) hangUp(p);
    }

    private void settle(Call c) {
        if (c.members.size() + c.invited.size() >= 2 && !c.members.isEmpty()) {
            refresh(c);
            return;
        }
        for (UUID m : c.members) {
            calls.remove(m);
            if (c.connected.remove(m)) listener.disconnect(m);
            listener.changed(m);
        }
        for (UUID p : c.invited) {
            invites.remove(p);
            listener.changed(p);
        }
        c.members.clear();
        c.invited.clear();
    }

    private void refresh(Call c) {
        for (UUID m : c.members) listener.changed(m);
    }
}
