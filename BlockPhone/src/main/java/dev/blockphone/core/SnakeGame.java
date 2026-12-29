package dev.blockphone.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Snake for one or two players. The server runs it; phones only draw snapshots. */
public final class SnakeGame {
    public static final int W = 16, H = 26;
    /** 0 up, 1 right, 2 down, 3 left */
    private static final int[][] DIRS = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};

    private static final class Snake {
        final List<int[]> body = new ArrayList<>(); // head first
        int dir, nextDir, score;
        boolean alive = true;
    }

    private final Snake[] snakes;
    private final Random random;
    private int foodX, foodY, winner = -1;
    private boolean over;

    public SnakeGame(int players, long seed) {
        random = new Random(seed);
        snakes = new Snake[players];
        for (int i = 0; i < players; i++) {
            Snake s = new Snake();
            s.dir = s.nextDir = i == 0 ? 0 : 2;
            int x = i == 0 ? W - 4 : 3;
            int y = i == 0 ? H - 6 : 5;
            for (int k = 0; k < 3; k++) s.body.add(new int[]{x, y - DIRS[s.dir][1] * k});
            snakes[i] = s;
        }
        placeFood();
    }

    public void turn(int player, int dir) {
        if (dir < 0 || dir > 3 || player < 0 || player >= snakes.length) return;
        Snake s = snakes[player];
        if ((dir + 2) % 4 != s.dir) s.nextDir = dir; // no reversing into yourself
    }

    public void forfeit(int player) {
        if (over) return;
        over = true;
        winner = snakes.length == 2 ? 1 - player : -1;
    }

    public boolean isOver() { return over; }
    public int winner() { return winner; }
    public int score(int player) { return snakes[player].score; }

    public void step() {
        if (over) return;
        int[][] heads = new int[snakes.length][];
        boolean[] grows = new boolean[snakes.length];
        for (int i = 0; i < snakes.length; i++) {
            Snake s = snakes[i];
            s.dir = s.nextDir;
            int[] h = s.body.get(0);
            heads[i] = new int[]{h[0] + DIRS[s.dir][0], h[1] + DIRS[s.dir][1]};
            grows[i] = heads[i][0] == foodX && heads[i][1] == foodY;
        }
        boolean[] dead = new boolean[snakes.length];
        for (int i = 0; i < snakes.length; i++) {
            int x = heads[i][0], y = heads[i][1];
            if (x < 0 || y < 0 || x >= W || y >= H) dead[i] = true;
            for (int j = 0; j < snakes.length; j++) {
                List<int[]> b = snakes[j].body;
                int solid = grows[j] ? b.size() : b.size() - 1; // the tail moves away
                for (int k = 0; k < solid; k++) {
                    if (b.get(k)[0] == x && b.get(k)[1] == y) dead[i] = true;
                }
                if (i != j && heads[j][0] == x && heads[j][1] == y) dead[i] = true;
            }
        }
        boolean ate = false;
        for (int i = 0; i < snakes.length; i++) {
            Snake s = snakes[i];
            if (dead[i]) {
                s.alive = false;
                over = true;
                continue;
            }
            s.body.add(0, heads[i]);
            if (grows[i]) {
                s.score++;
                ate = true;
            } else {
                s.body.remove(s.body.size() - 1);
            }
        }
        if (over && snakes.length == 2) {
            winner = snakes[0].alive ? 0 : snakes[1].alive ? 1 : -1; // -1 = draw
        }
        if (ate) placeFood();
    }

    private void placeFood() {
        List<int[]> free = new ArrayList<>();
        for (int x = 0; x < W; x++) {
            for (int y = 0; y < H; y++) {
                if (!occupied(x, y)) free.add(new int[]{x, y});
            }
        }
        if (free.isEmpty()) {
            over = true;
            return;
        }
        int[] f = free.get(random.nextInt(free.size()));
        foodX = f[0];
        foodY = f[1];
    }

    private boolean occupied(int x, int y) {
        for (Snake s : snakes) {
            for (int[] p : s.body) if (p[0] == x && p[1] == y) return true;
        }
        return false;
    }

    /** [over, winner, foodX, foodY, snakeCount, (score, length, x,y...)...] */
    public int[] snapshot() {
        List<Integer> out = new ArrayList<>(List.of(over ? 1 : 0, winner, foodX, foodY, snakes.length));
        for (Snake s : snakes) {
            out.add(s.score);
            out.add(s.body.size());
            for (int[] p : s.body) {
                out.add(p[0]);
                out.add(p[1]);
            }
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }
}
