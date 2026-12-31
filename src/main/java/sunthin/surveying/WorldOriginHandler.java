package sunthin.surveying;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber
public final class WorldOriginHandler {
    private WorldOriginHandler() {
    }

    // At world creation: initialize per-world state from the global config.
    @SubscribeEvent
    public static void onCreateSpawnPosition(LevelEvent.CreateSpawnPosition event) {
        if (!(event.getLevel() instanceof ServerLevel)) {
            return;
        }

        ServerLevel level = (ServerLevel) event.getLevel();
        WorldFeatureSavedData data = WorldFeatureSavedData.getOrCreate(level);

        if (FeatureRegistry.WORLD_ORIGIN.isEnabled()) {
            enableInWorld(level, findHighestNonAir(level, 0, 0));
        }

        data.setRealCoordsEnabled(FeatureRegistry.REAL_COORDS.isEnabled());
        data.setSafeWorkEnabled(FeatureRegistry.SAFE_WORK.isEnabled());
    }

    // Enables the world origin: places bedrock, locks the state, and records it in the coordinate list.
    public static void enableInWorld(ServerLevel level, BlockPos pos) {
        WorldFeatureSavedData data = WorldFeatureSavedData.getOrCreate(level);
        if (data.isWorldOriginEnabled()) {
            return;
        }
        level.setBlock(pos, Blocks.BEDROCK.defaultBlockState(), 3);
        placeSupplyChest(level, pos.above());
        data.enableWorldOrigin(pos);
        KnownCoordinates.getOrCreate(level).addOrUpdate(KnownCoordinates.WORLD_ORIGIN_NAME, pos, null);
        level.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("message.surveying.world_origin_created"), false);
    }

    // 在世界基点（基岩）上方放置初始物资箱，只随世界基点生成一次。
    private static void placeSupplyChest(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
        if (level.getBlockEntity(pos) instanceof ChestBlockEntity) {
            ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(pos);
            chest.setItem(0, new ItemStack(Surveying.PROBE.get(), 16));
            chest.setItem(1, new ItemStack(Surveying.TRIPOD_ITEM.get(), 2));
            chest.setItem(2, new ItemStack(Surveying.PRISM_ITEM.get()));
            chest.setItem(3, new ItemStack(Surveying.TOTAL_STATION_ITEM.get()));
            chest.setItem(4, new ItemStack(Surveying.SURVEY_WORKBOOK.get()));
        }
    }

    public static BlockPos findHighestNonAir(LevelAccessor level, int x, int z) {
        for (int y = level.getMaxBuildHeight() - 1; y >= level.getMinBuildHeight(); y--) {
            BlockPos pos = new BlockPos(x, y, z);
            BlockState state = level.getBlockState(pos);
            if (!state.isAir()) {
                return pos;
            }
        }
        return new BlockPos(x, level.getMinBuildHeight(), z);
    }
}
