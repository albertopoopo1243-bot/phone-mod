package dev.blockphone.core;

import java.util.*;

/** Everything the phone screen shows. */
public final class PhoneState {
    public enum Page { HOME, CONTACTS, GAMES, PICK, MATCH, MESSAGES }

    public static final class Peer {
        public final UUID id;
        public String name;
        /** head, chest, legs, feet: ARGB, 0 = none */
        public int[] armor = new int[4];
        public int health = 20;
        public boolean talking, night;
        public String held = "";

        public Peer(UUID id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    public record Contact(UUID id, String name) {}

    public Page page = Page.HOME;
    public int callPhase = CallManager.IDLE;
    public final List<Peer> peers = new ArrayList<>();
    public Peer self;
    public boolean muted, speaker, flipped, addingToCall, callMinimized;
    public int callTicks, ticks;

    public final List<Contact> online = new ArrayList<>();
    public final Set<UUID> friends = new LinkedHashSet<>();
    public int scroll;

    public int gameType = GameHub.SNAKE, you;
    public int[] game;
    public String opponent = "";
    public String inviteFrom;
    public int inviteType;

    public final List<String> messages = new ArrayList<>();
    public String toast = "";
    public int toastTicks;
    public String clock = "12:00";

    public void toast(String text) {
        toast = text;
        toastTicks = 60;
    }

    public void message(String line) {
        messages.add(line);
        if (messages.size() > 8) messages.remove(0);
        toast(line);
    }
}
