package sunthin.surveying;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Per-world registry of placed surveying instruments (prism / total station).
 * Maps each instrument's position to a short random id, purely for internal
 * bookkeeping and later world calculations; players never see this data.
 */
public final class InstrumentRegistry extends SavedData {
    private static final String NAME = "surveying_instruments";

    private static final SavedData.Factory<InstrumentRegistry> FACTORY =
            new SavedData.Factory<>(InstrumentRegistry::new, InstrumentRegistry::load);

    public static InstrumentRegistry get(ServerLevel level) {
        return level.getDataStorage().get(FACTORY, NAME);
    }

    public static InstrumentRegistry getOrCreate(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    // Records an instrument placed at pos (server-side only).
    public static void recordPlacement(Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel) {
            getOrCreate(serverLevel).add(pos, serverLevel.random);
            SurveyingNetwork.broadcastInstruments(serverLevel);
        }
    }

    // Removes the record for an instrument that is no longer a block at pos (server-side only).
    public static void recordRemoval(Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel) {
            InstrumentRegistry registry = get(serverLevel);
            if (registry != null) {
                registry.remove(pos);
                SurveyingNetwork.broadcastInstruments(serverLevel);
            }
        }
    }

    private final Map<BlockPos, Integer> instruments = new HashMap<>();

    public InstrumentRegistry() {
    }

    private static InstrumentRegistry load(CompoundTag tag, HolderLookup.Provider provider) {
        InstrumentRegistry data = new InstrumentRegistry();
        ListTag list = tag.getList("instruments", 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            data.instruments.put(BlockPos.of(entry.getLong("pos")), entry.getInt("id"));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (Map.Entry<BlockPos, Integer> entry : instruments.entrySet()) {
            CompoundTag t = new CompoundTag();
            t.putLong("pos", entry.getKey().asLong());
            t.putInt("id", entry.getValue());
            list.add(t);
        }
        tag.put("instruments", list);
        return tag;
    }

    // Registers an instrument at pos with a fresh short random id (4 digits), returning that id.
    public int add(BlockPos pos, RandomSource random) {
        int id;
        do {
            id = random.nextInt(9000) + 1000;
        } while (instruments.containsValue(id));
        instruments.put(pos, id);
        setDirty(true);
        return id;
    }

    public void remove(BlockPos pos) {
        if (instruments.remove(pos) != null) {
            setDirty(true);
        }
    }

    // Sets a specific id for pos (used when restoring an existing record).
    public void put(BlockPos pos, int id) {
        instruments.put(pos, id);
        setDirty(true);
    }

    public boolean contains(BlockPos pos) {
        return instruments.containsKey(pos);
    }

    public Integer getId(BlockPos pos) {
        return instruments.get(pos);
    }

    public Map<BlockPos, Integer> getInstruments() {
        return Collections.unmodifiableMap(instruments);
    }
}
