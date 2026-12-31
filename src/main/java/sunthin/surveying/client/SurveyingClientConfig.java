package sunthin.surveying.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;
import sunthin.surveying.KnownCoordinate;

/**
 * 客户端缓存：由服务端同步过来的配置快照（按世界状态 + 坐标名单 + 模组设置）。
 * 客户端各处只读这份缓存，多人下也能正常查看；写操作只允许房主（主机）发起。
 */
public final class SurveyingClientConfig {
    private static boolean worldOriginEnabled;
    @Nullable
    private static BlockPos worldOriginPos;
    private static boolean realCoordsEnabled;
    private static boolean safeWorkEnabled;
    private static List<KnownCoordinate> coordinates = List.of();
    private static int coordinateRange = 16;

    private SurveyingClientConfig() {
    }

    public static void apply(boolean worldOriginEnabled, @Nullable BlockPos worldOriginPos,
                             boolean realCoordsEnabled, boolean safeWorkEnabled,
                             List<KnownCoordinate> coordinates, int coordinateRange) {
        SurveyingClientConfig.worldOriginEnabled = worldOriginEnabled;
        SurveyingClientConfig.worldOriginPos = worldOriginPos;
        SurveyingClientConfig.realCoordsEnabled = realCoordsEnabled;
        SurveyingClientConfig.safeWorkEnabled = safeWorkEnabled;
        SurveyingClientConfig.coordinates = List.copyOf(coordinates);
        SurveyingClientConfig.coordinateRange = coordinateRange;
    }

    // 房主 = 运行集成服务器的一方（单机或局域网主机）。
    public static boolean isHost() {
        return Minecraft.getInstance().hasSingleplayerServer();
    }

    public static boolean isWorldOriginEnabled() {
        return worldOriginEnabled;
    }

    @Nullable
    public static BlockPos getWorldOriginPos() {
        return worldOriginPos;
    }

    public static boolean isRealCoordsEnabled() {
        return realCoordsEnabled;
    }

    public static boolean isSafeWorkEnabled() {
        return safeWorkEnabled;
    }

    public static List<KnownCoordinate> getCoordinates() {
        return coordinates;
    }

    public static int getCoordinateRange() {
        return coordinateRange;
    }
}
