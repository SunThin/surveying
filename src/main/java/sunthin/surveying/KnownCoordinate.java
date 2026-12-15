package sunthin.surveying;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

public record KnownCoordinate(String name, BlockPos pos, @Nullable UUID owner) {

    public String toLine() {
        return name + ": " + pos.getX() + " , " + pos.getY() + " , " + pos.getZ();
    }
}
