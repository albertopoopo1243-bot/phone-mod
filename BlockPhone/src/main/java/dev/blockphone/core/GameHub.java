package dev.blockphone.core;

import java.util.*;

/** Game invites and running matches. */
public final class GameHub {
    public static final int SNAKE = 0, PONG = 1;
    private static final int INVITE_TICKS = 30 * 20;

    public interface Listener {
        void state(UUID player, int type, int you, int[] snapshot, UUID opponent);
        void invite(UUID player, UUID from, int type);
        void notice(UUID player, String message);
    }

    private static final class Session {
        final int type;
        final UUID[] players;
        SnakeGame snake;
        PongGame pong;
        int age;

        Session(int type, UUID[] players, long seed) {
            this.type = type;
            this.players = players;
            if (type == SNAKE) snake = new SnakeGame(players.length, seed);
            else pong = new PongGame(players.length == 1, seed);
        }

        boolean over() { return type == SNAKE ? snake.isOver() : pong.isOver(); }
        int[] snapshot() { return type == SNAKE ? snake.snapshot() : pong.snapshot(); }
    }

    private record Invite(UUID from, int type, long expires) {}

    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Map<UUID, Invite> invites = new HashMap<>();
    private final Listener listener;
    private final Random random = new Random();
    private long now;

    public GameHub(Listener listener) {
        this.listener = listener;
    }

    public void solo(UUID player, int type) {
        if (type != SNAKE && type != PONG) return;
        leave(player);
        start(type, player);
    }

    public void invite(UUID from, UUID to, int type) {
        if ((type != SNAKE && type != PONG) || from.equals(to)) return;
        if (busy(to)) {
            listener.notice(from, "They're already in a match");
            return;
        }
        invites.put(to, new Invite(from, type, now + INVITE_TICKS));
        listener.invite(to, from, type);
        listener.notice(from, "Invite sent");
    }

    public void accept(UUID player) {
        Invite i = invites.remove(player);
        if (i == null) return;
        if (busy(i.from)) {
            listener.notice(player, "They started another match");
            return;
        }
        leave(player);
        leave(i.from);
        start(i.type, i.from, player);
    }

    public void decline(UUID player) {
        Invite i = invites.remove(player);
        if (i != null) listener.notice(i.from, "Invite declined");
    }

    /** Snake: direction 0-3. Pong: -1, 0 or 1. */
    public void input(UUID player, int value) {
        Session s = sessions.get(player);
        if (s == null) return;
        int index = s.players[0].equals(player) ? 0 : 1;
        if (s.type == SNAKE) s.snake.turn(index, value);
        else s.pong.steer(index, value);
    }

    public void leave(UUID player) {
        Session s = sessions.get(player);
        if (s == null) return;
        if (!s.over()) {
            int index = s.players[0].equals(player) ? 0 : 1;
            if (s.type == SNAKE) s.snake.forfeit(index);
            else s.pong.forfeit(index);
            send(s);
        }
        sessions.remove(player);
    }

    /** Player logged off. */
    public void remove(UUID player) {
        leave(player);
        invites.remove(player);
        invites.values().removeIf(i -> i.from.equals(player));
    }

    public void tick() {
        now++;
        invites.values().removeIf(i -> now >= i.expires);
        for (Session s : new LinkedHashSet<>(sessions.values())) {
            if (s.over()) continue;
            s.age++;
            if (s.type == SNAKE) {
                if (s.age % 4 != 0) continue;
                s.snake.step();
            } else {
                s.pong.step();
            }
            send(s);
            if (s.over()) for (UUID p : s.players) sessions.remove(p, s);
        }
    }

    private boolean busy(UUID player) {
        Session s = sessions.get(player);
        return s != null && !s.over() && s.players.length > 1;
    }

    private void start(int type, UUID... players) {
        Session s = new Session(type, players, random.nextLong());
        for (UUID p : players) sessions.put(p, s);
        send(s);
    }

    private void send(Session s) {
        int[] snap = s.snapshot();
        for (int i = 0; i < s.players.length; i++) {
            if (sessions.get(s.players[i]) != s) continue;
            UUID opponent = s.players.length > 1 ? s.players[1 - i] : null;
            listener.state(s.players[i], s.type, i, snap, opponent);
        }
    }
}
