package dev.blockphone.core;

import java.util.Random;

/** Portrait pong. Player 0 defends the bottom, player 1 (human or CPU) the top. */
public final class PongGame {
    public static final double W = 100, H = 170, PADDLE = 24, BALL = 4, PADDLE_SPEED = 3.2;
    public static final int WIN = 7;

    private final boolean cpu;
    private final Random random;
    private final double[] paddle = {(W - PADDLE) / 2, (W - PADDLE) / 2};
    private final int[] dir = new int[2];
    private final int[] score = new int[2];
    private double x, y, vx, vy;
    private int serveDelay, winner = -1;

    public PongGame(boolean cpu, long seed) {
        this.cpu = cpu;
        this.random = new Random(seed);
        serve(random.nextBoolean() ? 1 : -1);
    }

    private void serve(int towards) {
        x = W / 2 - BALL / 2;
        y = H / 2 - BALL / 2;
        vx = (random.nextDouble() - 0.5) * 2.4;
        vy = 2.0 * towards;
        serveDelay = 20;
    }

    public void steer(int player, int direction) {
        if (player == 0 || (player == 1 && !cpu)) dir[player] = Integer.signum(direction);
    }

    public void forfeit(int player) {
        if (winner < 0) winner = 1 - player;
    }

    public boolean isOver() { return winner >= 0; }
    public int winner() { return winner; }
    public int score(int player) { return score[player]; }

    public void step() {
        if (isOver()) return;
        if (cpu) {
            double diff = (x + BALL / 2) - (paddle[1] + PADDLE / 2);
            // slower than a human paddle, so it can be beaten
            paddle[1] += Math.max(-2.0, Math.min(2.0, diff));
        }
        for (int i = 0; i < 2; i++) {
            paddle[i] = Math.max(0, Math.min(W - PADDLE, paddle[i] + dir[i] * PADDLE_SPEED));
        }
        if (serveDelay > 0) {
            serveDelay--;
            return;
        }
        x += vx;
        y += vy;
        if (x < 0) { x = -x; vx = -vx; }
        if (x > W - BALL) { x = 2 * (W - BALL) - x; vx = -vx; }
        if (vy > 0 && y + BALL >= H - 8 && y + BALL - vy < H - 8 + 0.001) bounce(0);
        else if (vy < 0 && y <= 8 && y - vy > 8 - 0.001) bounce(1);
        if (y > H) point(1);
        else if (y + BALL < 0) point(0);
    }

    private void bounce(int player) {
        if (x + BALL < paddle[player] || x > paddle[player] + PADDLE) return;
        double offset = ((x + BALL / 2) - (paddle[player] + PADDLE / 2)) / (PADDLE / 2);
        vx = offset * 2.6;
        vy = -Math.signum(vy) * Math.min(4.2, Math.abs(vy) * 1.07);
        y = player == 0 ? H - 8 - BALL : 8;
    }

    private void point(int player) {
        score[player]++;
        if (score[player] >= WIN) winner = player;
        else serve(player == 0 ? -1 : 1);
    }

    /** Positions are multiplied by 10: [over, winner, ballX, ballY, paddle0, paddle1, score0, score1] */
    public int[] snapshot() {
        return new int[]{isOver() ? 1 : 0, winner, t(x), t(y), t(paddle[0]), t(paddle[1]), score[0], score[1]};
    }

    private static int t(double v) { return (int) Math.round(v * 10); }
}
