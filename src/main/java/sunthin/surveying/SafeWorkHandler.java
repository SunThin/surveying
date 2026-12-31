package sunthin.surveying;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber
public final class SafeWorkHandler {
    private SafeWorkHandler() {
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (isExempt(event.getState())) {
            return;
        }
        if (shouldCancel(event.getPlayer(), event.getLevel())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (isExempt(event.getPlacedBlock())) {
            return;
        }
        if (event.getEntity() instanceof Player) {
            Player player = (Player) event.getEntity();
            if (shouldCancel(player, event.getLevel())) {
                event.setCanceled(true);
            }
        }
    }

    private static boolean isExempt(BlockState state) {
        return state.is(Surveying.TRIPOD.get()) || state.is(Surveying.PRISM.get()) || state.is(Surveying.TOTAL_STATION.get());
    }

    private static boolean shouldCancel(Player player, LevelAccessor level) {
        if (player.isCreative() || player.isSpectator()) {
            return false;
        }
        if (!(level instanceof ServerLevel)) {
            return false;
        }
        ServerLevel serverLevel = (ServerLevel) level;
        WorldFeatureSavedData data = WorldFeatureSavedData.get(serverLevel);
        if (data == null || !data.isSafeWorkEnabled()) {
            return false;
        }
        KnownCoordinates coords = KnownCoordinates.get(serverLevel);
        List<KnownCoordinate> coordinates = coords != null ? coords.getCoordinates() : List.of();
        double range = ModSettings.getCoordinateRange(serverLevel);
        KnownCoordinate nearest = KnownCoordinates.findNearestInRange(coordinates, range, player.blockPosition());
        return nearest == null;
    }
}
