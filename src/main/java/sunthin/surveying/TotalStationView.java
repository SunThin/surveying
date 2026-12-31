package sunthin.surveying;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Server-side logic for the total station "view" mode. The player is not moved;
 * the client renders from a client-side camera entity (and hides the block only on
 * that client), then reports the exit facing back here. Only one player may view a
 * given total station at a time.
 */
@Mod.EventBusSubscriber
public final class TotalStationView {
    private TotalStationView() {
    }

    private static final Map<BlockPos, UUID> OCCUPIED = new HashMap<>();

    // Returns true if the player claimed the station and entered the view; false if occupied.
    public static boolean tryEnter(ServerPlayer player, BlockPos pos) {
        if (OCCUPIED.containsKey(pos)) {
            return false;
        }
        OCCUPIED.put(pos, player.getUUID());
        SurveyingNetwork.sendEnterView(player, pos);
        return true;
    }

    public static void exit(ServerPlayer player, BlockPos pos, Direction facing) {
        UUID viewer = OCCUPIED.get(pos);
        if (viewer == null || !viewer.equals(player.getUUID())) {
            return;
        }
        OCCUPIED.remove(pos);
        ServerLevel level = player.serverLevel();
        BlockState state = level.getBlockState(pos);
        if (!state.is(Surveying.TOTAL_STATION.get())) {
            return;
        }
        Direction snapped = facing.getAxis() == Direction.Axis.X ? Direction.EAST : Direction.NORTH;
        level.setBlock(pos, state.setValue(TotalStationBlock.FACING, snapped), 3);
    }

    // Release the station if the viewing player disconnects.
    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer) {
            ServerPlayer player = (ServerPlayer) event.getEntity();
            OCCUPIED.values().removeIf(uuid -> uuid.equals(player.getUUID()));
        }
    }

    // Sync the instrument list and config to a player when they log in.
    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer) {
            ServerPlayer player = (ServerPlayer) event.getEntity();
            SurveyingNetwork.sendInstrumentsTo(player);
            SurveyingNetwork.syncConfigTo(player);
        }
    }
}
