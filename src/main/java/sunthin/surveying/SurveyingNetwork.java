package sunthin.surveying;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import sunthin.surveying.client.SurveyingClientConfig;

public final class SurveyingNetwork {
    private static final String PROTOCOL_VERSION = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Surveying.MODID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static int id = 0;

    private SurveyingNetwork() {
    }

    public static void register() {
        CHANNEL.registerMessage(id++, EnterViewMsg.class, EnterViewMsg::encode, EnterViewMsg::decode, EnterViewMsg::handle);
        CHANNEL.registerMessage(id++, ExitViewMsg.class, ExitViewMsg::encode, ExitViewMsg::decode, ExitViewMsg::handle);
        CHANNEL.registerMessage(id++, SyncInstrumentsMsg.class, SyncInstrumentsMsg::encode, SyncInstrumentsMsg::decode, SyncInstrumentsMsg::handle);
        CHANNEL.registerMessage(id++, SyncConfigMsg.class, SyncConfigMsg::encode, SyncConfigMsg::decode, SyncConfigMsg::handle);
        CHANNEL.registerMessage(id++, UpdateFeatureMsg.class, UpdateFeatureMsg::encode, UpdateFeatureMsg::decode, UpdateFeatureMsg::handle);
        CHANNEL.registerMessage(id++, ModifyCoordinateMsg.class, ModifyCoordinateMsg::encode, ModifyCoordinateMsg::decode, ModifyCoordinateMsg::handle);
    }

    // 客户端向服务端发包的统一入口。
    public static void sendToServer(Object msg) {
        CHANNEL.sendToServer(msg);
    }

    public static void sendEnterView(ServerPlayer player, BlockPos pos) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new EnterViewMsg(pos));
    }

    // 把当前维度的全部仪器坐标发给一个玩家（登录时用）。
    public static void sendInstrumentsTo(ServerPlayer player) {
        InstrumentRegistry registry = InstrumentRegistry.get(player.serverLevel());
        if (registry == null) {
            return;
        }
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SyncInstrumentsMsg(List.copyOf(registry.getInstruments().keySet())));
    }

    // 把当前维度的全部仪器坐标广播给所有玩家（放置/移除后）。
    public static void broadcastInstruments(ServerLevel level) {
        InstrumentRegistry registry = InstrumentRegistry.get(level);
        if (registry == null) {
            return;
        }
        SyncInstrumentsMsg msg = new SyncInstrumentsMsg(List.copyOf(registry.getInstruments().keySet()));
        CHANNEL.send(PacketDistributor.ALL.noArg(), msg);
    }

    // —— 配置同步 ——

    public static SyncConfigMsg buildConfigPayload(ServerLevel level) {
        WorldFeatureSavedData data = WorldFeatureSavedData.get(level);
        boolean worldOrigin = data != null && data.isWorldOriginEnabled();
        BlockPos originPos = data != null ? data.getWorldOriginPos() : null;
        boolean realCoords = data != null && data.isRealCoordsEnabled();
        boolean safeWork = data != null && data.isSafeWorkEnabled();
        KnownCoordinates coordsData = KnownCoordinates.get(level);
        List<KnownCoordinate> coordinates = coordsData != null ? coordsData.getCoordinates() : List.of();
        int range = ModSettings.getCoordinateRange(level);
        return new SyncConfigMsg(worldOrigin, originPos, realCoords, safeWork, coordinates, range);
    }

    public static void syncConfigTo(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), buildConfigPayload(player.serverLevel()));
    }

    public static void broadcastConfig(ServerLevel level) {
        CHANNEL.send(PacketDistributor.ALL.noArg(), buildConfigPayload(level));
    }

    private static boolean isHost(ServerPlayer player) {
        return player.getServer() != null && player.getServer().isSingleplayerOwner(player.getGameProfile());
    }

    private static void consumeProbe(ServerPlayer player) {
        if (player.isCreative()) {
            return;
        }
        if (player.getMainHandItem().is(Surveying.PROBE.get())) {
            player.getMainHandItem().shrink(1);
        } else if (player.getOffhandItem().is(Surveying.PROBE.get())) {
            player.getOffhandItem().shrink(1);
        }
    }

    public static final class EnterViewMsg {
        private final BlockPos pos;

        public EnterViewMsg(BlockPos pos) {
            this.pos = pos;
        }

        public BlockPos pos() {
            return pos;
        }

        public static void encode(EnterViewMsg msg, FriendlyByteBuf buf) {
            buf.writeBlockPos(msg.pos);
        }

        public static EnterViewMsg decode(FriendlyByteBuf buf) {
            return new EnterViewMsg(buf.readBlockPos());
        }

        public static void handle(EnterViewMsg msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> TotalStationViewClient.onEnter(msg.pos()));
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class ExitViewMsg {
        private final BlockPos pos;
        private final Direction facing;

        public ExitViewMsg(BlockPos pos, Direction facing) {
            this.pos = pos;
            this.facing = facing;
        }

        public BlockPos pos() {
            return pos;
        }

        public Direction facing() {
            return facing;
        }

        public static void encode(ExitViewMsg msg, FriendlyByteBuf buf) {
            buf.writeBlockPos(msg.pos);
            buf.writeEnum(msg.facing);
        }

        public static ExitViewMsg decode(FriendlyByteBuf buf) {
            return new ExitViewMsg(buf.readBlockPos(), buf.readEnum(Direction.class));
        }

        public static void handle(ExitViewMsg msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player != null) {
                    TotalStationView.exit(player, msg.pos(), msg.facing());
                }
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class SyncInstrumentsMsg {
        private final List<BlockPos> instruments;

        public SyncInstrumentsMsg(List<BlockPos> instruments) {
            this.instruments = instruments;
        }

        public List<BlockPos> instruments() {
            return instruments;
        }

        public static void encode(SyncInstrumentsMsg msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.instruments.size());
            for (BlockPos pos : msg.instruments) {
                buf.writeBlockPos(pos);
            }
        }

        public static SyncInstrumentsMsg decode(FriendlyByteBuf buf) {
            int size = buf.readVarInt();
            List<BlockPos> list = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                list.add(buf.readBlockPos());
            }
            return new SyncInstrumentsMsg(list);
        }

        public static void handle(SyncInstrumentsMsg msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> TotalStationViewClient.onSyncInstruments(msg.instruments()));
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class SyncConfigMsg {
        private final boolean worldOriginEnabled;
        private final BlockPos worldOriginPos;
        private final boolean realCoordsEnabled;
        private final boolean safeWorkEnabled;
        private final List<KnownCoordinate> coordinates;
        private final int coordinateRange;

        public SyncConfigMsg(boolean worldOriginEnabled, BlockPos worldOriginPos,
                             boolean realCoordsEnabled, boolean safeWorkEnabled,
                             List<KnownCoordinate> coordinates, int coordinateRange) {
            this.worldOriginEnabled = worldOriginEnabled;
            this.worldOriginPos = worldOriginPos;
            this.realCoordsEnabled = realCoordsEnabled;
            this.safeWorkEnabled = safeWorkEnabled;
            this.coordinates = coordinates;
            this.coordinateRange = coordinateRange;
        }

        public static void encode(SyncConfigMsg msg, FriendlyByteBuf buf) {
            buf.writeBoolean(msg.worldOriginEnabled);
            buf.writeBoolean(msg.worldOriginPos != null);
            if (msg.worldOriginPos != null) {
                buf.writeBlockPos(msg.worldOriginPos);
            }
            buf.writeBoolean(msg.realCoordsEnabled);
            buf.writeBoolean(msg.safeWorkEnabled);
            buf.writeVarInt(msg.coordinates.size());
            for (KnownCoordinate c : msg.coordinates) {
                buf.writeUtf(c.name());
                buf.writeBlockPos(c.pos());
                buf.writeBoolean(c.owner() != null);
                if (c.owner() != null) {
                    buf.writeUUID(c.owner());
                }
            }
            buf.writeVarInt(msg.coordinateRange);
        }

        public static SyncConfigMsg decode(FriendlyByteBuf buf) {
            boolean worldOrigin = buf.readBoolean();
            BlockPos originPos = buf.readBoolean() ? buf.readBlockPos() : null;
            boolean realCoords = buf.readBoolean();
            boolean safeWork = buf.readBoolean();
            int size = buf.readVarInt();
            List<KnownCoordinate> coordinates = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                String name = buf.readUtf();
                BlockPos pos = buf.readBlockPos();
                UUID owner = buf.readBoolean() ? buf.readUUID() : null;
                coordinates.add(new KnownCoordinate(name, pos, owner));
            }
            int range = buf.readVarInt();
            return new SyncConfigMsg(worldOrigin, originPos, realCoords, safeWork, coordinates, range);
        }

        public static void handle(SyncConfigMsg msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> SurveyingClientConfig.apply(
                    msg.worldOriginEnabled, msg.worldOriginPos,
                    msg.realCoordsEnabled, msg.safeWorkEnabled,
                    msg.coordinates, msg.coordinateRange));
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class UpdateFeatureMsg {
        public static final byte WORLD_ORIGIN = 0;
        public static final byte REAL_COORDS = 1;
        public static final byte SAFE_WORK = 2;

        private final byte feature;
        private final boolean value;

        public UpdateFeatureMsg(byte feature, boolean value) {
            this.feature = feature;
            this.value = value;
        }

        public static void encode(UpdateFeatureMsg msg, FriendlyByteBuf buf) {
            buf.writeByte(msg.feature);
            buf.writeBoolean(msg.value);
        }

        public static UpdateFeatureMsg decode(FriendlyByteBuf buf) {
            return new UpdateFeatureMsg(buf.readByte(), buf.readBoolean());
        }

        public static void handle(UpdateFeatureMsg msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player != null && isHost(player)) {
                    ServerLevel level = player.serverLevel();
                    WorldFeatureSavedData data = WorldFeatureSavedData.getOrCreate(level);
                    switch (msg.feature) {
                        case WORLD_ORIGIN:
                            if (!data.isWorldOriginEnabled()) {
                                WorldOriginHandler.enableInWorld(level, WorldOriginHandler.findHighestNonAir(level, 0, 0));
                            }
                            break;
                        case REAL_COORDS:
                            data.setRealCoordsEnabled(msg.value);
                            break;
                        case SAFE_WORK:
                            data.setSafeWorkEnabled(msg.value);
                            break;
                        default:
                            break;
                    }
                    broadcastConfig(level);
                }
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class ModifyCoordinateMsg {
        public static final byte ADD = 0;
        public static final byte RENAME = 1;
        public static final byte REMOVE = 2;

        private final byte action;
        private final String name;
        private final String newName;
        private final BlockPos pos;

        public ModifyCoordinateMsg(byte action, String name, String newName, BlockPos pos) {
            this.action = action;
            this.name = name;
            this.newName = newName;
            this.pos = pos;
        }

        public static void encode(ModifyCoordinateMsg msg, FriendlyByteBuf buf) {
            buf.writeByte(msg.action);
            buf.writeUtf(msg.name);
            buf.writeUtf(msg.newName);
            buf.writeBlockPos(msg.pos);
        }

        public static ModifyCoordinateMsg decode(FriendlyByteBuf buf) {
            return new ModifyCoordinateMsg(buf.readByte(), buf.readUtf(), buf.readUtf(), buf.readBlockPos());
        }

        public static void handle(ModifyCoordinateMsg msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player != null) {
                    ServerLevel level = player.serverLevel();
                    KnownCoordinates coords = KnownCoordinates.getOrCreate(level);
                    switch (msg.action) {
                        case ADD:
                            coords.addOrUpdate(msg.name, msg.pos, player.getUUID());
                            consumeProbe(player);
                            break;
                        case RENAME:
                            if (isHost(player) || coords.isOwner(msg.name, player.getUUID())) {
                                coords.rename(msg.name, msg.newName);
                            }
                            break;
                        case REMOVE:
                            if (isHost(player)) {
                                coords.remove(msg.name);
                            }
                            break;
                        default:
                            break;
                    }
                    broadcastConfig(level);
                }
            });
            ctx.get().setPacketHandled(true);
        }
    }
}
