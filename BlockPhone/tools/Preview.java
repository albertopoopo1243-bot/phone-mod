import dev.blockphone.core.*;
import javax.imageio.ImageIO;
import dev.blockphone.core.Canvas;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;

/** Renders the real PhoneUI code to a PNG. Skins and font are stand-ins for Minecraft's. */
public class Preview implements Canvas {
    static final int SCALE = 4;
    final Graphics2D g;

    Preview(Graphics2D g) { this.g = g; }

    public void rect(float x, float y, float w, float h, int argb) {
        g.setColor(new Color(argb, true));
        g.fill(new java.awt.geom.Rectangle2D.Float(x, y, w, h));
    }

    public void text(String t, float x, float y, int argb, float s) {
        Graphics2D c = (Graphics2D) g.create();
        c.translate(x, y);
        c.scale(s, s);
        c.setColor(new Color(argb, true));
        c.setFont(new Font(Font.MONOSPACED, Font.BOLD, 10));
        c.drawString(t, 0, 7);
        c.dispose();
    }

    public int textWidth(String t) { return t.length() * 6; }

    public void skin(UUID id, int u, int v, int uw, int vh, float x, float y, float w, float h) {
        int color;
        if (u == 40) return;
        if (v == 8) color = 0xFFC99A76;
        else if (u == 20 && v == 20) color = 0xFF2E8E95;
        else if (v == 20 && u == 4 || v == 52 && u == 20) color = 0xFF3B3F8C;
        else color = 0xFFB98A68;
        rect(x, y, w, h, color);
        if (v == 8) {
            rect(x, y, w, h * 0.28f, 0xFF4A2F1B);
            rect(x + w * 0.125f, y + h * 0.5f, w * 0.25f, h * 0.125f, 0xFF3355CC);
            rect(x + w * 0.625f, y + h * 0.5f, w * 0.25f, h * 0.125f, 0xFF3355CC);
        }
    }

    public static void main(String[] args) throws Exception {
        PhoneState.Peer me = new PhoneState.Peer(UUID.randomUUID(), "You");
        PhoneState.Peer friend = new PhoneState.Peer(UUID.randomUUID(), "conexion");
        int diamond = 0xE04AE0D8;
        friend.armor = new int[]{diamond, diamond, diamond, diamond};
        friend.held = "diamond sword";
        friend.talking = true;

        PhoneState call = base(me);
        call.callPhase = CallManager.ACTIVE;
        call.peers.add(friend);
        call.callTicks = 100;

        PhoneState ring = base(me);
        ring.callPhase = CallManager.INCOMING;
        ring.peers.add(friend);

        PhoneState home = base(me);
        PhoneState contacts = base(me);
        contacts.page = PhoneState.Page.CONTACTS;
        for (String n : new String[]{"conexion", "boqtsman", "Alex", "Steve"}) {
            contacts.online.add(new PhoneState.Contact(UUID.randomUUID(), n));
        }
        contacts.friends.add(contacts.online.get(0).id());

        PhoneState snake = base(me);
        snake.page = PhoneState.Page.MATCH;
        snake.opponent = "conexion";
        SnakeGame sg = new SnakeGame(2, 7);
        for (int i = 0; i < 6; i++) sg.step();
        snake.game = sg.snapshot();

        PhoneState pong = base(me);
        pong.page = PhoneState.Page.MATCH;
        pong.gameType = GameHub.PONG;
        PongGame pg = new PongGame(true, 3);
        for (int i = 0; i < 70; i++) pg.step();
        pong.game = pg.snapshot();

        PhoneState[] all = {call, ring, home, contacts, snake, pong};
        int pw = PhoneUI.W * SCALE, ph = PhoneUI.H * SCALE, gap = 24;
        BufferedImage img = new BufferedImage(3 * (pw + gap) + gap, 2 * (ph + gap) + gap, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0x6E7683));
        g.fillRect(0, 0, img.getWidth(), img.getHeight());
        for (int i = 0; i < all.length; i++) {
            int x = gap + (i % 3) * (pw + gap), y = gap + (i / 3) * (ph + gap);
            g.setColor(new Color(0x08080A));
            g.fillRoundRect(x - 9, y - 9, pw + 18, ph + 18, 40, 40);
            Graphics2D c = (Graphics2D) g.create(x, y, pw, ph);
            c.scale(SCALE, SCALE);
            PhoneUI.draw(new Preview(c), all[i], new PhoneUI.Actions() {
                public void send(String a, UUID t, int v) { }
                public void toggleFriend(UUID id) { }
            });
            c.dispose();
        }
        ImageIO.write(img, "png", new File(args[0]));
    }

    static PhoneState base(PhoneState.Peer me) {
        PhoneState s = new PhoneState();
        s.self = me;
        s.clock = "7:11";
        return s;
    }
}
