package dev.blockphone;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Packets between the phone and the server. */
public final class Net {
    public static final UUID NOBODY = new UUID(0, 0);

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
        return new CustomPacketPayload.Type<>(BlockPhone.id(name));
    }

    /** Client to server: a button press. */
    public record Action(String action, UUID target, int arg) implements CustomPacketPayload {
        public static final Type<Action> TYPE = Net.type("action");
        public static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC = CustomPacketPayload.codec(
                (p, b) -> {
                    b.writeUtf(p.action, 32);
                    b.writeUUID(p.target);
                    b.writeInt(p.arg);
                },
                b -> new Action(b.readUtf(32), b.readUUID(), b.readInt()));

        @Override
        public Type<Action> type() { return TYPE; }
    }

    public record Call(int phase, List<UUID> ids, List<String> names, boolean muted, boolean speaker)
            implements CustomPacketPayload {
        public static final Type<Call> TYPE = Net.type("call");
        public static final StreamCodec<RegistryFriendlyByteBuf, Call> CODEC = CustomPacketPayload.codec(
                (p, b) -> {
                    b.writeByte(p.phase);
                    b.writeByte(p.ids.size());
                    for (int i = 0; i < p.ids.size(); i++) {
                        b.writeUUID(p.ids.get(i));
                        b.writeUtf(p.names.get(i), 64);
                    }
                    b.writeBoolean(p.muted);
                    b.writeBoolean(p.speaker);
                },
                b -> {
                    int phase = b.readByte();
                    int count = b.readByte();
                    List<UUID> ids = new ArrayList<>();
                    List<String> names = new ArrayList<>();
                    for (int i = 0; i < count; i++) {
                        ids.add(b.readUUID());
                        names.add(b.readUtf(64));
                    }
                    return new Call(phase, ids, names, b.readBoolean(), b.readBoolean());
                });

        @Override
        public Type<Call> type() { return TYPE; }
    }

    /** The "video" feed of one person on the call. data: armour x4, health, talking, night */
    public record Live(UUID id, int[] data, String held) implements CustomPacketPayload {
        public static final Type<Live> TYPE = Net.type("live");
        public static final StreamCodec<RegistryFriendlyByteBuf, Live> CODEC = CustomPacketPayload.codec(
                (p, b) -> {
                    b.writeUUID(p.id);
                    b.writeVarIntArray(p.data);
                    b.writeUtf(p.held, 256);
                },
                b -> new Live(b.readUUID(), b.readVarIntArray(16), b.readUtf(256)));

        @Override
        public Type<Live> type() { return TYPE; }
    }

    public record Game(int game, int you, int[] state, String opponent) implements CustomPacketPayload {
        public static final Type<Game> TYPE = Net.type("game");
        public static final StreamCodec<RegistryFriendlyByteBuf, Game> CODEC = CustomPacketPayload.codec(
                (p, b) -> {
                    b.writeByte(p.game);
                    b.writeByte(p.you);
                    b.writeVarIntArray(p.state);
                    b.writeUtf(p.opponent, 64);
                },
                b -> new Game(b.readByte(), b.readByte(), b.readVarIntArray(2048), b.readUtf(64)));

        @Override
        public Type<Game> type() { return TYPE; }
    }

    /** kind: 0 toast, 1 call chat message, 2 game invite (text = who, arg = game) */
    public record Notice(int kind, String text, int arg) implements CustomPacketPayload {
        public static final Type<Notice> TYPE = Net.type("notice");
        public static final StreamCodec<RegistryFriendlyByteBuf, Notice> CODEC = CustomPacketPayload.codec(
                (p, b) -> {
                    b.writeByte(p.kind);
                    b.writeUtf(p.text, 256);
                    b.writeInt(p.arg);
                },
                b -> new Notice(b.readByte(), b.readUtf(256), b.readInt()));

        @Override
        public Type<Notice> type() { return TYPE; }
    }

    /** Lets everyone see who is holding their phone. */
    public record Status(UUID player, boolean out) implements CustomPacketPayload {
        public static final Type<Status> TYPE = Net.type("status");
        public static final StreamCodec<RegistryFriendlyByteBuf, Status> CODEC = CustomPacketPayload.codec(
                (p, b) -> {
                    b.writeUUID(p.player);
                    b.writeBoolean(p.out);
                },
                b -> new Status(b.readUUID(), b.readBoolean()));

        @Override
        public Type<Status> type() { return TYPE; }
    }

    static void register() {
        PayloadTypeRegistry.playC2S().register(Action.TYPE, Action.CODEC);
        PayloadTypeRegistry.playS2C().register(Call.TYPE, Call.CODEC);
        PayloadTypeRegistry.playS2C().register(Live.TYPE, Live.CODEC);
        PayloadTypeRegistry.playS2C().register(Game.TYPE, Game.CODEC);
        PayloadTypeRegistry.playS2C().register(Notice.TYPE, Notice.CODEC);
        PayloadTypeRegistry.playS2C().register(Status.TYPE, Status.CODEC);
    }
}
