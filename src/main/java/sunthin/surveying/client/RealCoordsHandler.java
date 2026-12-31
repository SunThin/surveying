package sunthin.surveying.client;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import sunthin.surveying.KnownCoordinate;
import sunthin.surveying.KnownCoordinates;

@Mod.EventBusSubscriber(value = Dist.CLIENT)
public final class RealCoordsHandler {
    private RealCoordsHandler() {
    }

    @SubscribeEvent
    public static void onDebugText(CustomizeGuiOverlayEvent.DebugText event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !SurveyingClientConfig.isRealCoordsEnabled()) {
            return;
        }

        String replacement = computeReplacement(mc);

        List<String> left = event.getLeft();
        for (int i = 0; i < left.size(); i++) {
            if (left.get(i).startsWith("XYZ")) {
                left.set(i, replacement);
                break;
            }
        }
        left.removeIf(RealCoordsHandler::isCoordinateLine);
        event.getRight().removeIf(RealCoordsHandler::isCoordinateLine);
    }

    private static boolean isCoordinateLine(String line) {
        String stripped = ChatFormatting.stripFormatting(line);
        return stripped.startsWith("Block:")
                || stripped.startsWith("Chunk:")
                || stripped.startsWith("Chunk-relative:")
                || stripped.startsWith("Targeted Block")
                || stripped.startsWith("Targeted Fluid");
    }

    private static String computeReplacement(Minecraft mc) {
        List<KnownCoordinate> coordinates = SurveyingClientConfig.getCoordinates();
        double range = SurveyingClientConfig.getCoordinateRange();
        BlockPos playerPos = mc.player.blockPosition();

        int inRangeCount = 0;
        KnownCoordinate firstInRange = null;
        for (KnownCoordinate c : coordinates) {
            if (KnownCoordinates.isInRange(c, range, playerPos)) {
                inRangeCount++;
                if (firstInRange == null) {
                    firstInRange = c;
                }
            }
        }

        if (inRangeCount == 0) {
            return "不处于任何坐标控制范围内";
        }
        if (inRangeCount == 1) {
            return format(firstInRange);
        }
        return format(KnownCoordinates.findNearestInRange(coordinates, range, playerPos));
    }

    private static String format(KnownCoordinate c) {
        BlockPos p = c.pos();
        return c.name() + ": " + p.getX() + ", " + p.getY() + ", " + p.getZ() + " 控制范围";
    }
}
