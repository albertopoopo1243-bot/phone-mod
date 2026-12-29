import dev.blockphone.core.*;
import java.util.*;

/** Plain-Java tests for the game and call logic: no Minecraft needed. */
public class CoreTest {
    static int checks;

    static void check(boolean ok, String what) {
        checks++;
        if (!ok) throw new AssertionError(what);
    }

    static final List<String> log = new ArrayList<>();

    public static void main(String[] args) {
        calls();
        snake();
        pong();
        hub();
        System.out.println("All " + checks + " checks passed");
    }

    static void calls() {
        Set<UUID> voice = new HashSet<>();
        CallManager m = new CallManager(new CallManager.Listener() {
            public void connect(UUID id, UUID p, boolean s) { voice.add(p); }
            public void disconnect(UUID p) { voice.remove(p); }
            public void changed(UUID p) { }
            public void notice(UUID p, String msg) { log.add(msg); }
        });
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID(), d = UUID.randomUUID();
        m.call(a, b);
        check(m.phase(a) == CallManager.OUTGOING && m.phase(b) == CallManager.INCOMING, "ringing");
        check(voice.isEmpty(), "no voice while ringing");
        m.accept(b);
        check(m.phase(a) == CallManager.ACTIVE && voice.equals(Set.of(a, b)), "connected");
        m.call(c, a);
        check(m.phase(c) == CallManager.IDLE && log.contains("They're on another call"), "busy");
        m.call(a, c);
        m.accept(c);
        check(voice.size() == 3, "group call");
        m.toggleSpeaker(a);
        check(m.callOf(a).speaker, "speaker");
        m.hangUp(a);
        check(m.phase(b) == CallManager.ACTIVE && voice.equals(Set.of(b, c)), "others stay");
        m.hangUp(b);
        check(m.phase(c) == CallManager.IDLE && voice.isEmpty(), "last one is released");
        m.call(a, b);
        m.hangUp(b);
        check(m.phase(a) == CallManager.IDLE && m.phase(b) == CallManager.IDLE, "decline");
        m.call(a, d);
        for (int i = 0; i <= CallManager.RING_TICKS; i++) m.tick();
        check(m.phase(a) == CallManager.IDLE && m.phase(d) == CallManager.IDLE, "ring timeout");
        m.call(a, b);
        m.hangUp(a);
        check(m.phase(b) == CallManager.IDLE, "caller cancels");
    }

    static void snake() {
        SnakeGame g = new SnakeGame(1, 1);
        for (int i = 0; i < SnakeGame.H + 1; i++) g.step();
        check(g.isOver(), "wall kills");
        SnakeGame two = new SnakeGame(2, 2);
        two.turn(0, 2); // reverse is ignored
        two.step();
        check(!two.isOver(), "no self-reverse");
        two.forfeit(0);
        check(two.winner() == 1, "forfeit");
        for (int seed = 0; seed < 2000; seed++) {
            Random r = new Random(seed);
            SnakeGame x = new SnakeGame(1 + seed % 2, seed);
            for (int i = 0; i < 500 && !x.isOver(); i++) {
                x.turn(r.nextInt(2), r.nextInt(4));
                x.step();
            }
            x.snapshot();
        }
        check(true, "random play never throws");
    }

    static void pong() {
        PongGame g = new PongGame(true, 3);
        int i = 0;
        while (!g.isOver() && i++ < 100_000) g.step();
        check(g.isOver(), "an idle player loses eventually");
        check(Math.max(g.score(0), g.score(1)) == PongGame.WIN, "first to seven");
        // a player who tracks the ball can return it and score against the CPU
        PongGame p = new PongGame(true, 5);
        Random r = new Random(5);
        double aim = 12;
        for (int t = 0; t < 200_000 && !p.isOver(); t++) {
            int[] s = p.snapshot();
            if (t % 25 == 0) aim = 2 + r.nextDouble() * 20;
            double diff = s[2] / 10.0 + 2 - (s[4] / 10.0 + aim);
            p.steer(0, Math.abs(diff) < 2 ? 0 : (int) Math.signum(diff));
            p.step();
        }
        check(p.score(0) > 0, "CPU is beatable, score " + p.score(0));
    }

    static void hub() {
        Map<UUID, int[]> last = new HashMap<>();
        GameHub h = new GameHub(new GameHub.Listener() {
            public void state(UUID p, int type, int you, int[] snap, UUID opp) { last.put(p, snap); }
            public void invite(UUID p, UUID from, int type) { log.add("invite"); }
            public void notice(UUID p, String msg) { log.add(msg); }
        });
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
        h.invite(a, b, GameHub.PONG);
        h.accept(b);
        check(last.containsKey(a) && last.containsKey(b), "both get state");
        h.invite(c, a, GameHub.SNAKE);
        check(log.contains("They're already in a match"), "busy");
        h.remove(a);
        check(last.get(b)[0] == 1 && last.get(b)[1] == 1, "quitting hands the win to the other player");
        h.solo(c, GameHub.SNAKE);
        for (int i = 0; i < 400; i++) h.tick();
        check(last.get(c)[0] == 1, "solo game finishes");
    }
}
