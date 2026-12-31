package sunthin.surveying;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

public final class KnownCoordinate {
    private final String name;
    private final BlockPos pos;
    @Nullable
    private final UUID owner;

    public KnownCoordinate(String name, BlockPos pos, @Nullable UUID owner) {
        this.name = name;
        this.pos = pos;
        this.owner = owner;
    }

    public String name() {
        return name;
    }

    public BlockPos pos() {
        return pos;
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    public String toLine() {
        return name + ": " + pos.getX() + " , " + pos.getY() + " , " + pos.getZ();
    }
}
