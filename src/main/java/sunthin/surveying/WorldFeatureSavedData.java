package sunthin.surveying;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

public final class WorldFeatureSavedData extends SavedData {
    private static final String NAME = "surveying_features";

    public static WorldFeatureSavedData get(ServerLevel level) {
        return level.getDataStorage().get(WorldFeatureSavedData::load, NAME);
    }

    public static WorldFeatureSavedData getOrCreate(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(WorldFeatureSavedData::load, WorldFeatureSavedData::new, NAME);
    }

    private boolean worldOriginEnabled;
    @Nullable
    private BlockPos worldOriginPos;
    private boolean realCoordsEnabled;
    private boolean safeWorkEnabled;

    public WorldFeatureSavedData() {
    }

    private static WorldFeatureSavedData load(CompoundTag tag) {
        WorldFeatureSavedData data = new WorldFeatureSavedData();
        data.worldOriginEnabled = tag.getBoolean("worldOriginEnabled");
        if (tag.contains("worldOriginPos")) {
            data.worldOriginPos = BlockPos.of(tag.getLong("worldOriginPos"));
        }
        data.realCoordsEnabled = tag.getBoolean("realCoordsEnabled");
        data.safeWorkEnabled = tag.getBoolean("safeWorkEnabled");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("worldOriginEnabled", worldOriginEnabled);
        if (worldOriginPos != null) {
            tag.putLong("worldOriginPos", worldOriginPos.asLong());
        }
        tag.putBoolean("realCoordsEnabled", realCoordsEnabled);
        tag.putBoolean("safeWorkEnabled", safeWorkEnabled);
        return tag;
    }

    public boolean isWorldOriginEnabled() {
        return worldOriginEnabled;
    }

    @Nullable
    public BlockPos getWorldOriginPos() {
        return worldOriginPos;
    }

    public void enableWorldOrigin(BlockPos pos) {
        this.worldOriginEnabled = true;
        this.worldOriginPos = pos;
        setDirty(true);
    }

    public boolean isRealCoordsEnabled() {
        return realCoordsEnabled;
    }

    public void setRealCoordsEnabled(boolean enabled) {
        if (this.realCoordsEnabled != enabled) {
            this.realCoordsEnabled = enabled;
            setDirty(true);
        }
    }

    public boolean isSafeWorkEnabled() {
        return safeWorkEnabled;
    }

    public void setSafeWorkEnabled(boolean enabled) {
        if (this.safeWorkEnabled != enabled) {
            this.safeWorkEnabled = enabled;
            setDirty(true);
        }
    }
}
