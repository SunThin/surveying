package sunthin.surveying;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

public final class WorldFeatureSavedData extends SavedData {
    private static final String NAME = "surveying_features";

    private static final SavedData.Factory<WorldFeatureSavedData> FACTORY =
            new SavedData.Factory<>(WorldFeatureSavedData::new, WorldFeatureSavedData::load);

    public static WorldFeatureSavedData get(ServerLevel level) {
        return level.getDataStorage().get(FACTORY, NAME);
    }

    public static WorldFeatureSavedData getOrCreate(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    private boolean worldOriginEnabled;
    @Nullable
    private BlockPos worldOriginPos;
    private boolean realCoordsEnabled;
    private boolean safeWorkEnabled;

    public WorldFeatureSavedData() {
    }

    private static WorldFeatureSavedData load(CompoundTag tag, HolderLookup.Provider provider) {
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
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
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
