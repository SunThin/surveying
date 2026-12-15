package sunthin.surveying;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = Surveying.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class SurveyingNetwork {
    private SurveyingNetwork() {
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(EnterViewPayload.TYPE, EnterViewPayload.STREAM_CODEC, EnterViewPayload::handle);
        registrar.playToServer(ExitViewPayload.TYPE, ExitViewPayload.STREAM_CODEC, ExitViewPayload::handle);
        registrar.playToClient(SyncInstrumentsPayload.TYPE, SyncInstrumentsPayload.STREAM_CODEC, SyncInstrumentsPayload::handle);
        registrar.playToClient(SyncConfigPayload.TYPE, SyncConfigPayload.STREAM_CODEC, SyncConfigPayload::handle);
        registrar.playToServer(UpdateFeaturePayload.TYPE, UpdateFeaturePayload.STREAM_CODEC, UpdateFeaturePayload::handle);
        registrar.playToServer(ModifyCoordinatePayload.TYPE, ModifyCoordinatePayload.STREAM_CODEC, ModifyCoordinatePayload::handle);
    }

    public static void sendEnterView(ServerPlayer player, BlockPos pos) {
        player.connection.send(new EnterViewPayload(pos));
    }

    // 把当前维度的全部仪器坐标发给一个玩家（登录时用）。
    public static void sendInstrumentsTo(ServerPlayer player) {
        InstrumentRegistry registry = InstrumentRegistry.get(player.serverLevel());
        if (registry == null) {
            return;
        }
        player.connection.send(new SyncInstrumentsPayload(List.copyOf(registry.getInstruments().keySet())));
    }

    // 把当前维度的全部仪器坐标广播给所有玩家（放置/移除后）。
    public static void broadcastInstruments(ServerLevel level) {
        InstrumentRegistry registry = InstrumentRegistry.get(level);
        if (registry == null) {
            return;
        }
        SyncInstrumentsPayload payload = new SyncInstrumentsPayload(List.copyOf(registry.getInstruments().keySet()));
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            player.connection.send(payload);
        }
    }

    // —— 配置同步 ——

    public static SyncConfigPayload buildConfigPayload(ServerLevel level) {
        WorldFeatureSavedData data = WorldFeatureSavedData.get(level);
        boolean worldOrigin = data != null && data.isWorldOriginEnabled();
        BlockPos originPos = data != null ? data.getWorldOriginPos() : null;
        boolean realCoords = data != null && data.isRealCoordsEnabled();
        boolean safeWork = data != null && data.isSafeWorkEnabled();
        KnownCoordinates coordsData = KnownCoordinates.get(level);
        List<KnownCoordinate> coordinates = coordsData != null ? coordsData.getCoordinates() : List.of();
        int range = ModSettings.getCoordinateRange(level);
        return new SyncConfigPayload(worldOrigin, originPos, realCoords, safeWork, coordinates, range);
    }

    public static void syncConfigTo(ServerPlayer player) {
        player.connection.send(buildConfigPayload(player.serverLevel()));
    }

    public static void broadcastConfig(ServerLevel level) {
        SyncConfigPayload payload = buildConfigPayload(level);
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            player.connection.send(payload);
        }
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

    public record EnterViewPayload(BlockPos pos) implements CustomPacketPayload {
        public static final Type<EnterViewPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(Surveying.MODID, "enter_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, EnterViewPayload> STREAM_CODEC = StreamCodec.of(
                (buf, payload) -> buf.writeBlockPos(payload.pos),
                buf -> new EnterViewPayload(buf.readBlockPos())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        public static void handle(EnterViewPayload payload, IPayloadContext context) {
            TotalStationViewClient.onEnter(payload.pos());
        }
    }

    public record ExitViewPayload(BlockPos pos, Direction facing) implements CustomPacketPayload {
        public static final Type<ExitViewPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(Surveying.MODID, "exit_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ExitViewPayload> STREAM_CODEC = StreamCodec.of(
                (buf, payload) -> {
                    buf.writeBlockPos(payload.pos);
                    buf.writeEnum(payload.facing);
                },
                buf -> new ExitViewPayload(buf.readBlockPos(), buf.readEnum(Direction.class))
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        public static void handle(ExitViewPayload payload, IPayloadContext context) {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                TotalStationView.exit(serverPlayer, payload.pos(), payload.facing());
            }
        }
    }

    public record SyncInstrumentsPayload(List<BlockPos> instruments) implements CustomPacketPayload {
        public static final Type<SyncInstrumentsPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(Surveying.MODID, "sync_instruments"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncInstrumentsPayload> STREAM_CODEC = StreamCodec.of(
                (buf, payload) -> {
                    buf.writeVarInt(payload.instruments.size());
                    for (BlockPos pos : payload.instruments) {
                        buf.writeBlockPos(pos);
                    }
                },
                buf -> {
                    int size = buf.readVarInt();
                    List<BlockPos> list = new ArrayList<>(size);
                    for (int i = 0; i < size; i++) {
                        list.add(buf.readBlockPos());
                    }
                    return new SyncInstrumentsPayload(list);
                }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        public static void handle(SyncInstrumentsPayload payload, IPayloadContext context) {
            TotalStationViewClient.onSyncInstruments(payload.instruments());
        }
    }

    public record SyncConfigPayload(boolean worldOriginEnabled, BlockPos worldOriginPos,
                                    boolean realCoordsEnabled, boolean safeWorkEnabled,
                                    List<KnownCoordinate> coordinates, int coordinateRange) implements CustomPacketPayload {
        public static final Type<SyncConfigPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(Surveying.MODID, "sync_config"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncConfigPayload> STREAM_CODEC = StreamCodec.of(
                (buf, payload) -> {
                    buf.writeBoolean(payload.worldOriginEnabled);
                    buf.writeBoolean(payload.worldOriginPos != null);
                    if (payload.worldOriginPos != null) {
                        buf.writeBlockPos(payload.worldOriginPos);
                    }
                    buf.writeBoolean(payload.realCoordsEnabled);
                    buf.writeBoolean(payload.safeWorkEnabled);
                    buf.writeVarInt(payload.coordinates.size());
                    for (KnownCoordinate c : payload.coordinates) {
                        buf.writeUtf(c.name());
                        buf.writeBlockPos(c.pos());
                        buf.writeBoolean(c.owner() != null);
                        if (c.owner() != null) {
                            buf.writeUUID(c.owner());
                        }
                    }
                    buf.writeVarInt(payload.coordinateRange);
                },
                buf -> {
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
                    return new SyncConfigPayload(worldOrigin, originPos, realCoords, safeWork, coordinates, range);
                }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        public static void handle(SyncConfigPayload payload, IPayloadContext context) {
            sunthin.surveying.client.SurveyingClientConfig.apply(
                    payload.worldOriginEnabled, payload.worldOriginPos,
                    payload.realCoordsEnabled, payload.safeWorkEnabled,
                    payload.coordinates, payload.coordinateRange);
        }
    }

    public record UpdateFeaturePayload(byte feature, boolean value) implements CustomPacketPayload {
        public static final byte WORLD_ORIGIN = 0;
        public static final byte REAL_COORDS = 1;
        public static final byte SAFE_WORK = 2;

        public static final Type<UpdateFeaturePayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(Surveying.MODID, "update_feature"));
        public static final StreamCodec<RegistryFriendlyByteBuf, UpdateFeaturePayload> STREAM_CODEC = StreamCodec.of(
                (buf, payload) -> {
                    buf.writeByte(payload.feature);
                    buf.writeBoolean(payload.value);
                },
                buf -> new UpdateFeaturePayload(buf.readByte(), buf.readBoolean())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        public static void handle(UpdateFeaturePayload payload, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player && isHost(player)) {
                    ServerLevel level = player.serverLevel();
                    WorldFeatureSavedData data = WorldFeatureSavedData.getOrCreate(level);
                    switch (payload.feature) {
                        case WORLD_ORIGIN -> {
                            if (!data.isWorldOriginEnabled()) {
                                WorldOriginHandler.enableInWorld(level, WorldOriginHandler.findHighestNonAir(level, 0, 0));
                            }
                        }
                        case REAL_COORDS -> data.setRealCoordsEnabled(payload.value);
                        case SAFE_WORK -> data.setSafeWorkEnabled(payload.value);
                        default -> {
                        }
                    }
                    broadcastConfig(level);
                }
            });
        }
    }

    public record ModifyCoordinatePayload(byte action, String name, String newName, BlockPos pos) implements CustomPacketPayload {
        public static final byte ADD = 0;
        public static final byte RENAME = 1;
        public static final byte REMOVE = 2;

        public static final Type<ModifyCoordinatePayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(Surveying.MODID, "modify_coordinate"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ModifyCoordinatePayload> STREAM_CODEC = StreamCodec.of(
                (buf, payload) -> {
                    buf.writeByte(payload.action);
                    buf.writeUtf(payload.name);
                    buf.writeUtf(payload.newName);
                    buf.writeBlockPos(payload.pos);
                },
                buf -> new ModifyCoordinatePayload(buf.readByte(), buf.readUtf(), buf.readUtf(), buf.readBlockPos())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        public static void handle(ModifyCoordinatePayload payload, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    ServerLevel level = player.serverLevel();
                    KnownCoordinates coords = KnownCoordinates.getOrCreate(level);
                    switch (payload.action) {
                        case ADD -> {
                            coords.addOrUpdate(payload.name, payload.pos, player.getUUID());
                            consumeProbe(player);
                        }
                        case RENAME -> {
                            if (isHost(player) || coords.isOwner(payload.name, player.getUUID())) {
                                coords.rename(payload.name, payload.newName);
                            }
                        }
                        case REMOVE -> {
                            if (isHost(player)) {
                                coords.remove(payload.name);
                            }
                        }
                        default -> {
                        }
                    }
                    broadcastConfig(level);
                }
            });
        }
    }
}
