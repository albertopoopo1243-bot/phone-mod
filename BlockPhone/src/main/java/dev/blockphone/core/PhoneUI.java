package dev.blockphone.core;

import java.util.*;

/**
 * Draws the phone screen. The same code paints the 3D phone in your hand and the
 * full-size screen you click on, so they always match.
 */
public final class PhoneUI {
    public static final int W = 112, H = 240;
    public static final String[] QUICK = {"On my way!", "Come here", "Help!!", "gg", "brb", "Where are you?"};

    public interface Actions {
        void send(String action, UUID target, int arg);
        void toggleFriend(UUID id);
    }

    public record Hit(float x, float y, float w, float h, Runnable run) {
        public boolean contains(double px, double py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }

    private static final int WHITE = 0xFFFFFFFF, GREY = 0xFF9A9AA5, CARD = 0xFF23232E,
            BG = 0xFF12121A, RED = 0xFFE5392F, GREEN = 0xFF2FBF5B, BLUE = 0xFF3A82F7;

    private final Canvas c;
    private final PhoneState s;
    private final Actions a;
    private final List<Hit> hits = new ArrayList<>();

    private PhoneUI(Canvas c, PhoneState s, Actions a) {
        this.c = c;
        this.s = s;
        this.a = a;
    }

    public static List<Hit> draw(Canvas c, PhoneState s, Actions a) {
        PhoneUI ui = new PhoneUI(c, s, a);
        ui.draw();
        return ui.hits;
    }

    private void draw() {
        c.rect(0, 0, W, H, BG);
        boolean ringing = s.callPhase == CallManager.INCOMING || s.callPhase == CallManager.OUTGOING;
        boolean showCall = s.callPhase != CallManager.IDLE && !s.callMinimized;
        if (showCall && ringing) ringing();
        else if (showCall) activeCall();
        else {
            switch (s.page) {
                case HOME -> home();
                case CONTACTS -> contacts();
                case GAMES -> games();
                case PICK -> pick();
                case MATCH -> match();
                case MESSAGES -> messages();
            }
            if (s.callPhase != CallManager.IDLE) {
                pill(22, 13, 68, 11, GREEN);
                center("Return to call", 56, 15, WHITE, 0.7f);
                hit(22, 13, 68, 11, () -> s.callMinimized = false);
            }
        }
        statusBar();
        if (s.inviteFrom != null) invitePopup();
        if (s.toastTicks > 0) {
            round(6, 190, 100, 18, 0xF0303040);
            center(fit(s.toast, 92, 0.75f), 56, 196, WHITE, 0.75f);
        }
        pill(34, 233, 44, 3, 0xFFDDDDDD);
        hit(20, 228, 72, 12, () -> {
            s.page = PhoneState.Page.HOME;
            s.callMinimized = true;
        });
    }

    private void statusBar() {
        c.text(s.clock, 8, 3, WHITE, 0.7f);
        for (int i = 0; i < 3; i++) c.rect(78 + i * 3, 8 - i * 2, 2, 2 + i * 2, WHITE); // signal
        c.rect(89, 4, 13, 6, WHITE);
        c.rect(102, 6, 1, 2, WHITE);
    }

    private void home() {
        gradient(0xFF2B1E5C, 0xFF0F5E73);
        center(s.clock, 56, 30, WHITE, 2.4f);
        center(s.self == null ? "BlockPhone" : "Hi, " + s.self.name, 56, 56, 0xFFD0D0E0, 0.8f);
        app(12, 90, "Calls", GREEN, "phone", () -> {
            s.page = PhoneState.Page.CONTACTS;
            s.addingToCall = false;
        });
        app(44, 90, "Games", 0xFF9B51E0, "game", () -> s.page = PhoneState.Page.GAMES);
        app(76, 90, "Chat", BLUE, "chat", () -> s.page = PhoneState.Page.MESSAGES);
    }

    private void app(float x, float y, String label, int color, String icon, Runnable run) {
        round(x, y, 24, 24, color);
        icon(icon, x + 12, y + 12, WHITE);
        center(label, x + 12, y + 27, WHITE, 0.7f);
        hit(x, y, 24, 34, run);
    }

    private void contacts() {
        header(s.addingToCall ? "Add to call" : "Contacts");
        list(contact -> {
            if (!s.addingToCall) s.callMinimized = false;
            a.send("call", contact.id(), 0);
            if (s.addingToCall) {
                s.addingToCall = false;
                s.callMinimized = false;
            }
        }, "phone");
    }

    private void pick() {
        header(s.gameType == GameHub.SNAKE ? "Snake: versus" : "Pong: versus");
        list(contact -> {
            a.send("game_invite", contact.id(), s.gameType);
            s.page = PhoneState.Page.GAMES;
        }, "game");
    }

    private void list(java.util.function.Consumer<PhoneState.Contact> pick, String icon) {
        List<PhoneState.Contact> sorted = new ArrayList<>(s.online);
        sorted.sort(Comparator.comparing((PhoneState.Contact k) -> !s.friends.contains(k.id()))
                .thenComparing(PhoneState.Contact::name, String.CASE_INSENSITIVE_ORDER));
        if (sorted.isEmpty()) {
            center("Nobody else is online", 56, 90, GREY, 0.75f);
            return;
        }
        int max = Math.max(0, sorted.size() - 6);
        s.scroll = Math.max(0, Math.min(s.scroll, max));
        for (int i = 0; i < 6 && i + s.scroll < sorted.size(); i++) {
            PhoneState.Contact k = sorted.get(i + s.scroll);
            float y = 40 + i * 25;
            round(5, y, 102, 22, CARD);
            face(k.id(), 9, y + 3, 16);
            c.text(fit(k.name(), 44, 0.75f), 29, y + 8, WHITE, 0.75f);
            boolean friend = s.friends.contains(k.id());
            icon("star", 81, y + 11, friend ? 0xFFFFC83D : 0xFF55555F);
            hit(74, y, 14, 22, () -> a.toggleFriend(k.id()));
            circle(97, y + 11, 8, GREEN);
            icon(icon, 97, y + 11, WHITE);
            hit(89, y, 18, 22, () -> pick.accept(k));
        }
        if (max > 0) center("scroll for more", 56, 214, GREY, 0.6f);
    }

    private void games() {
        header("Games");
        gameCard(42, "Snake", GameHub.SNAKE, 0xFF1F7A45, "Solo");
        gameCard(112, "Pong", GameHub.PONG, 0xFF2A4C9B, "Vs CPU");
    }

    private void gameCard(float y, String name, int type, int color, String solo) {
        round(8, y, 96, 62, color);
        center(name, 56, y + 8, WHITE, 1.4f);
        button(14, y + 34, 40, 18, solo, 0x50000000, () -> {
            a.send("game_solo", null, type);
            s.gameType = type;
            s.game = null;
            s.page = PhoneState.Page.MATCH;
        });
        button(58, y + 34, 40, 18, "Friend", 0x50000000, () -> {
            s.gameType = type;
            s.scroll = 0;
            s.page = PhoneState.Page.PICK;
        });
    }

    private void messages() {
        header(s.callPhase == CallManager.ACTIVE ? "Call chat" : "Chat");
        float y = 40;
        for (String m : s.messages) {
            round(6, y, 100, 13, CARD);
            c.text(fit(m, 92, 0.7f), 10, y + 4, WHITE, 0.7f);
            y += 15;
        }
        if (s.callPhase != CallManager.ACTIVE) {
            center("Join a call to send", 56, 190, GREY, 0.7f);
            return;
        }
        for (int i = 0; i < QUICK.length; i++) {
            final int index = i;
            button(6 + (i % 2) * 51, 163 + (i / 2) * 18, 49, 15, QUICK[i], BLUE, () -> a.send("message", null, index));
        }
    }

    private void match() {
        boolean snake = s.gameType == GameHub.SNAKE;
        button(4, 14, 24, 12, "Quit", CARD, () -> {
            a.send("game_leave", null, 0);
            s.page = PhoneState.Page.GAMES;
        });
        if (s.game == null) {
            center("Starting...", 56, 110, GREY, 0.8f);
            return;
        }
        int[] g = s.game;
        if (snake) drawSnake(g);
        else drawPong(g);
        if (g[0] == 1) {
            round(14, 90, 84, 52, 0xF0101018);
            String result = s.opponent.isEmpty() && snake ? "Game over" : g[1] == s.you ? "You win!" : g[1] < 0 ? "Draw" : "You lose";
            center(result, 56, 100, WHITE, 1.2f);
            button(24, 118, 64, 16, "Back", BLUE, () -> {
                a.send("game_leave", null, 0);
                s.page = PhoneState.Page.GAMES;
            });
        }
    }

    private void drawSnake(int[] g) {
        float cell = 6, ox = 8, oy = 30;
        c.rect(ox - 1, oy - 1, SnakeGame.W * cell + 2, SnakeGame.H * cell + 2, 0xFF3C3C4A);
        c.rect(ox, oy, SnakeGame.W * cell, SnakeGame.H * cell, 0xFF0B0F0C);
        c.rect(ox + g[2] * cell + 1, oy + g[3] * cell + 1, cell - 2, cell - 2, RED);
        int p = 5;
        StringBuilder scores = new StringBuilder();
        for (int n = 0; n < g[4]; n++) {
            int score = g[p++], length = g[p++];
            boolean mine = n == s.you;
            for (int k = 0; k < length; k++) {
                int color = mine ? (k == 0 ? 0xFF8CFF9E : GREEN) : (k == 0 ? 0xFFFFD08A : 0xFFE8892F);
                c.rect(ox + g[p] * cell + 0.5f, oy + g[p + 1] * cell + 0.5f, cell - 1, cell - 1, color);
                p += 2;
            }
            scores.append(mine ? "You " : "  Them ").append(score);
        }
        center(scores.toString(), 62, 17, WHITE, 0.75f);
        // touch pad
        button(44, 191, 24, 12, "^", CARD, () -> a.send("game_input", null, 0));
        button(18, 204, 24, 12, "<", CARD, () -> a.send("game_input", null, 3));
        button(70, 204, 24, 12, ">", CARD, () -> a.send("game_input", null, 1));
        button(44, 217, 24, 12, "v", CARD, () -> a.send("game_input", null, 2));
    }

    private void drawPong(int[] g) {
        float ox = 6, oy = 30, w = (float) PongGame.W, h = (float) PongGame.H;
        c.rect(ox, oy, w, h, 0xFF0B1022);
        for (int i = 2; i < w; i += 10) c.rect(ox + i, oy + h / 2, 5, 1, 0xFF3A4468);
        boolean flip = s.you == 1; // everyone sees their own paddle at the bottom
        float bx = g[2] / 10f, by = g[3] / 10f;
        if (flip) by = h - by - (float) PongGame.BALL;
        float mine = g[flip ? 5 : 4] / 10f, theirs = g[flip ? 4 : 5] / 10f;
        c.rect(ox + mine, oy + h - 8, (float) PongGame.PADDLE, 3, 0xFF5CE1FF);
        c.rect(ox + theirs, oy + 5, (float) PongGame.PADDLE, 3, 0xFFFF8A5C);
        if (by > -4 && by < h) c.rect(ox + bx, oy + by, (float) PongGame.BALL, (float) PongGame.BALL, WHITE);
        center(g[flip ? 6 : 7] + "", 56, oy + 60, 0xFF8892B8, 2f);
        center(g[flip ? 7 : 6] + "", 56, oy + 96, WHITE, 2f);
        button(8, 207, 46, 18, "<", CARD, () -> a.send("game_input", null, -1));
        button(58, 207, 46, 18, ">", CARD, () -> a.send("game_input", null, 1));
    }

    private void ringing() {
        gradient(0xFF25313F, 0xFF0B0D12);
        PhoneState.Peer p = s.peers.isEmpty() ? null : s.peers.get(0);
        String name = p == null ? "Unknown" : p.name;
        boolean incoming = s.callPhase == CallManager.INCOMING;
        center(fit(name, 100, 1.3f), 56, 30, WHITE, 1.3f);
        center((incoming ? "incoming call" : "calling") + ".".repeat(1 + s.ticks / 10 % 3), 56, 47, GREY, 0.75f);
        float pulse = (s.ticks % 30) / 30f * 10;
        circle(56, 101, 28 + pulse, 0x18FFFFFF);
        circle(56, 101, 28, 0x28FFFFFF);
        if (p != null) face(p.id, 36, 81, 40);
        if (incoming) {
            round_(30, 186, RED, "hangup", "decline", () -> a.send("hangup", null, 0));
            round_(82, 186, GREEN, "phone", "accept", () -> a.send("accept", null, 0));
        } else {
            round_(56, 186, RED, "hangup", "end", () -> a.send("hangup", null, 0));
        }
    }

    private void activeCall() {
        List<PhoneState.Peer> shown = new ArrayList<>(s.peers);
        PhoneState.Peer main = shown.isEmpty() ? s.self : shown.get(0);
        for (PhoneState.Peer p : shown) if (p.talking) main = p; // follow whoever is speaking
        PhoneState.Peer small = s.self;
        if (s.flipped) {
            PhoneState.Peer t = main;
            main = small;
            small = t;
        }
        if (main != null) videoFeed(main, 0, 0, W, H, 3.4f);
        c.rect(0, 0, W, 38, 0x70000000);
        String title = s.peers.size() > 1 ? "Group (" + (s.peers.size() + 1) + ")" : s.peers.isEmpty() ? "" : s.peers.get(0).name;
        c.text(fit(title, 66, 0.95f), 8, 15, WHITE, 0.95f);
        int sec = s.callTicks / 20;
        c.text(String.format("%02d:%02d", sec / 60, sec % 60), 8, 27, 0xFFE0E0E0, 0.7f);
        if (small != null) {
            round(77, 13, 31, 46, 0xFF000000);
            videoFeed(small, 78, 14, 29, 44, 0.9f);
            c.text(fit(small.name, 27, 0.5f), 79, 15, WHITE, 0.5f);
        }
        if (main != null && main.talking) c.text(fit(main.name, 60, 0.6f) + " is talking", 8, 40, GREEN, 0.6f);

        control(15, 166, "mic", s.muted ? "unmute" : "mute", s.muted, () -> a.send("mute", null, 0));
        control(42, 166, "speaker", "speaker", s.speaker, () -> a.send("speaker", null, 0));
        control(70, 166, "game", "games", false, () -> {
            s.callMinimized = true;
            s.page = PhoneState.Page.GAMES;
        });
        control(97, 166, "flip", "flip", s.flipped, () -> s.flipped = !s.flipped);
        control(20, 195, "chat", "message", false, () -> {
            s.callMinimized = true;
            s.page = PhoneState.Page.MESSAGES;
        });
        control(92, 195, "add", "add", false, () -> {
            s.callMinimized = true;
            s.addingToCall = true;
            s.scroll = 0;
            s.page = PhoneState.Page.CONTACTS;
        });
        round_(56, 208, RED, "hangup", "end", () -> a.send("hangup", null, 0));
    }

    /** A live "video" of a player built from their skin, armour and surroundings. */
    private void videoFeed(PhoneState.Peer p, float x, float y, float w, float h, float unit) {
        c.rect(x, y, w, h * 0.62f, p.night ? 0xFF0E1630 : 0xFF7FB2F0);
        c.rect(x, y + h * 0.62f, w, h * 0.38f, p.night ? 0xFF16301C : 0xFF5C9443);
        for (int i = 0; i < 7; i++) { // skyline
            float bw = w / 7, bh = h * (0.05f + 0.03f * ((i * 5) % 4));
            c.rect(x + i * bw, y + h * 0.62f - bh, bw + 0.2f, bh, p.night ? 0xFF10241A : 0xFF3F7A38);
        }
        float bob = p.talking ? (float) Math.sin(s.ticks * 0.9) * unit * 0.4f : 0;
        float cx = x + w / 2, top = y + h * 0.27f;
        // legs, body, arms, head (front faces of the 64x64 skin)
        part(p.id, 4, 20, 4, 12, cx - 4 * unit, top + 20 * unit, unit);
        part(p.id, 20, 52, 4, 12, cx, top + 20 * unit, unit);
        part(p.id, 20, 20, 8, 12, cx - 4 * unit, top + 8 * unit, unit);
        part(p.id, 44, 20, 4, 12, cx - 8 * unit, top + 8 * unit, unit);
        part(p.id, 36, 52, 4, 12, cx + 4 * unit, top + 8 * unit, unit);
        if (p.armor[2] != 0) c.rect(cx - 4 * unit, top + 20 * unit, 8 * unit, 7 * unit, p.armor[2]);
        if (p.armor[3] != 0) c.rect(cx - 4 * unit, top + 29 * unit, 8 * unit, 3 * unit, p.armor[3]);
        if (p.armor[1] != 0) {
            c.rect(cx - 4 * unit, top + 8 * unit, 8 * unit, 11 * unit, p.armor[1]);
            c.rect(cx - 8 * unit, top + 8 * unit, 4 * unit, 5 * unit, p.armor[1]);
            c.rect(cx + 4 * unit, top + 8 * unit, 4 * unit, 5 * unit, p.armor[1]);
        }
        part(p.id, 8, 8, 8, 8, cx - 4 * unit, top + bob, unit);
        part(p.id, 40, 8, 8, 8, cx - 4 * unit, top + bob, unit); // hat layer
        if (p.armor[0] != 0) {
            c.rect(cx - 4.5f * unit, top - 0.5f * unit + bob, 9 * unit, 3.5f * unit, p.armor[0]);
            c.rect(cx - 4.5f * unit, top + 3 * unit + bob, unit, 4 * unit, p.armor[0]);
            c.rect(cx + 3.5f * unit, top + 3 * unit + bob, unit, 4 * unit, p.armor[0]);
        }
        if (unit > 2 && !p.held.isEmpty()) {
            String label = fit("Holding " + p.held, 100, 0.6f);
            center(label, cx, y + 148, WHITE, 0.6f);
        }
        if (unit > 2 && p.health <= 8) center("Low health!", cx, y + 52, RED, 0.7f);
    }

    private void part(UUID id, int u, int v, int uw, int vh, float x, float y, float unit) {
        c.skin(id, u, v, uw, vh, x, y, uw * unit, vh * unit);
    }

    private void invitePopup() {
        round(5, 60, 102, 66, 0xF81B1B28);
        center(fit(s.inviteFrom, 94, 0.9f), 56, 68, WHITE, 0.9f);
        center("wants to play " + (s.inviteType == GameHub.SNAKE ? "Snake" : "Pong"), 56, 82, GREY, 0.7f);
        hits.clear(); // the popup blocks what's underneath
        button(11, 100, 42, 18, "No", RED, () -> {
            a.send("game_decline", null, 0);
            s.inviteFrom = null;
        });
        button(59, 100, 42, 18, "Play", GREEN, () -> {
            a.send("game_accept", null, 0);
            s.inviteFrom = null;
            s.gameType = s.inviteType;
            s.game = null;
            s.page = PhoneState.Page.MATCH;
            s.callMinimized = true;
        });
    }

    // ---- drawing helpers ----

    private void header(String title) {
        c.text("<", 7, 26, BLUE, 1.1f);
        hit(0, 18, 22, 20, () -> {
            s.page = PhoneState.Page.HOME;
            s.addingToCall = false;
        });
        center(title, 56, 27, WHITE, 0.95f);
    }

    private void hit(float x, float y, float w, float h, Runnable run) {
        hits.add(new Hit(x, y, w, h, run));
    }

    private void button(float x, float y, float w, float h, String label, int color, Runnable run) {
        round(x, y, w, h, color);
        float scale = 0.75f;
        center(fit(label, w - 3, scale), x + w / 2, y + h / 2 - 3, WHITE, scale);
        hit(x, y, w, h, run);
    }

    private void control(float cx, float cy, String icon, String label, boolean on, Runnable run) {
        circle(cx, cy, 10, on ? 0xF0FFFFFF : 0x90707078);
        icon(icon, cx, cy, on ? 0xFF15151C : WHITE);
        center(label, cx, cy + 12, WHITE, 0.55f);
        hit(cx - 11, cy - 10, 22, 28, run);
    }

    private void round_(float cx, float cy, int color, String icon, String label, Runnable run) {
        circle(cx, cy, 13, color);
        icon(icon, cx, cy, WHITE);
        center(label, cx, cy + 16, WHITE, 0.6f);
        hit(cx - 14, cy - 14, 28, 36, run);
    }

    private void center(String t, float cx, float y, int color, float scale) {
        c.text(t, cx - c.textWidth(t) * scale / 2, y, color, scale);
    }

    private String fit(String t, float width, float scale) {
        if (c.textWidth(t) * scale <= width) return t;
        while (!t.isEmpty() && c.textWidth(t + "..") * scale > width) t = t.substring(0, t.length() - 1);
        return t + "..";
    }

    private void face(UUID id, float x, float y, float size) {
        c.skin(id, 8, 8, 8, 8, x, y, size, size);
        c.skin(id, 40, 8, 8, 8, x, y, size, size);
    }

    private void gradient(int top, int bottom) {
        for (int i = 0; i < 24; i++) c.rect(0, i * 10, W, 10, mix(top, bottom, i / 23f));
    }

    private static int mix(int x, int y, float t) {
        int out = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            out |= (int) (((x >> shift) & 255) * (1 - t) + ((y >> shift) & 255) * t) << shift;
        }
        return out;
    }

    private void round(float x, float y, float w, float h, int color) {
        c.rect(x + 3, y, w - 6, 1, color);
        c.rect(x + 1, y + 1, w - 2, 2, color);
        c.rect(x, y + 3, w, h - 6, color);
        c.rect(x + 1, y + h - 3, w - 2, 2, color);
        c.rect(x + 3, y + h - 1, w - 6, 1, color);
    }

    private void pill(float x, float y, float w, float h, int color) {
        c.rect(x + 1, y, w - 2, h, color);
        c.rect(x, y + 1, 1, h - 2, color);
        c.rect(x + w - 1, y + 1, 1, h - 2, color);
    }

    private void circle(float cx, float cy, float r, int color) {
        for (float dy = -r; dy < r; dy += 1) {
            float mid = dy + 0.5f;
            float half = (float) Math.sqrt(Math.max(0, r * r - mid * mid));
            c.rect(cx - half, cy + dy, half * 2, 1, color);
        }
    }

    private void icon(String name, float x, float y, int col) {
        switch (name) {
            case "phone" -> { r(x, y, -5, -5, 3, 4, col); r(x, y, -4, -2, 3, 3, col); r(x, y, -2, 0, 3, 3, col); r(x, y, 0, 2, 4, 3, col); }
            case "hangup" -> { r(x, y, -6, -2, 12, 3, col); r(x, y, -7, 0, 3, 3, col); r(x, y, 4, 0, 3, 3, col); }
            case "mic" -> { r(x, y, -2, -6, 4, 8, col); r(x, y, -4, 0, 1, 3, col); r(x, y, 3, 0, 1, 3, col); r(x, y, -3, 3, 6, 1, col); r(x, y, -1, 4, 2, 2, col); }
            case "speaker" -> { r(x, y, -5, -2, 3, 4, col); r(x, y, -2, -4, 2, 8, col); r(x, y, 2, -2, 1, 4, col); r(x, y, 4, -4, 1, 8, col); }
            case "game" -> { r(x, y, -6, -3, 12, 7, col); r(x, y, -4, -1, 3, 1, 0xFF444450); r(x, y, -3, -2, 1, 3, 0xFF444450); r(x, y, 2, -1, 2, 2, 0xFF444450); }
            case "flip" -> { r(x, y, -6, -3, 12, 8, col); r(x, y, -3, -5, 6, 2, col); r(x, y, -2, -1, 4, 4, 0xFF444450); }
            case "chat" -> { r(x, y, -6, -4, 12, 7, col); r(x, y, -4, 3, 3, 2, col); }
            case "add" -> { r(x, y, -4, -5, 4, 4, col); r(x, y, -6, 0, 8, 4, col); r(x, y, 4, -3, 1, 5, col); r(x, y, 2, -1, 5, 1, col); }
            case "star" -> { r(x, y, -1, -4, 2, 8, col); r(x, y, -4, -2, 8, 2, col); r(x, y, -3, 1, 2, 3, col); r(x, y, 1, 1, 2, 3, col); }
            default -> { }
        }
    }

    private void r(float cx, float cy, int x, int y, int w, int h, int color) {
        c.rect(cx + x, cy + y, w, h, color);
    }
}
