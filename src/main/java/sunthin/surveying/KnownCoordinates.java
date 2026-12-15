package sunthin.surveying;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * 按世界持久化的"已知坐标"名单，存为 SavedData（saves/世界/data/…dat），玩家接触不到。
 * 玩家只能添加（测钎）或改名；坐标本身是权威的、不可通过界面修改。
 */
public final class KnownCoordinates extends SavedData {
    public static final String WORLD_ORIGIN_NAME = "世界基点";
    private static final String NAME = "surveying_coordinates";

    private static final SavedData.Factory<KnownCoordinates> FACTORY =
            new SavedData.Factory<>(KnownCoordinates::new, KnownCoordinates::load);

    private final List<KnownCoordinate> coordinates = new ArrayList<>();

    public KnownCoordinates() {
    }

    public static KnownCoordinates get(ServerLevel level) {
        return level.getDataStorage().get(FACTORY, NAME);
    }

    public static KnownCoordinates getOrCreate(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public List<KnownCoordinate> getCoordinates() {
        return List.copyOf(coordinates);
    }

    public void addOrUpdate(String name, BlockPos pos, UUID owner) {
        coordinates.removeIf(c -> c.name().equals(name));
        coordinates.add(new KnownCoordinate(name, pos, owner));
        setDirty(true);
    }

    // 只改名字，坐标与归属者保持不变。
    public void rename(String oldName, String newName) {
        KnownCoordinate target = null;
        for (KnownCoordinate c : coordinates) {
            if (c.name().equals(oldName)) {
                target = c;
                break;
            }
        }
        if (target == null) {
            return;
        }
        coordinates.removeIf(c -> c.name().equals(oldName) || c.name().equals(newName));
        coordinates.add(new KnownCoordinate(newName, target.pos(), target.owner()));
        setDirty(true);
    }

    public void remove(String name) {
        if (coordinates.removeIf(c -> c.name().equals(name))) {
            setDirty(true);
        }
    }

    // 判断某条坐标是否由指定玩家添加。
    public boolean isOwner(String name, UUID owner) {
        for (KnownCoordinate c : coordinates) {
            if (c.name().equals(name)) {
                return c.owner() != null && c.owner().equals(owner);
            }
        }
        return false;
    }

    // 世界基点条目始终跟随实际世界基点坐标（每次进世界校验）。
    public static void restoreWorldOriginIfNeeded(ServerLevel level) {
        KnownCoordinates data = getOrCreate(level);
        WorldFeatureSavedData world = WorldFeatureSavedData.get(level);
        BlockPos originPos = (world != null && world.isWorldOriginEnabled()) ? world.getWorldOriginPos() : null;

        KnownCoordinate existing = null;
        for (KnownCoordinate c : data.coordinates) {
            if (WORLD_ORIGIN_NAME.equals(c.name())) {
                existing = c;
                break;
            }
        }
        boolean changed = false;
        if (existing == null) {
            if (originPos != null) {
                data.coordinates.add(new KnownCoordinate(WORLD_ORIGIN_NAME, originPos, null));
                changed = true;
            }
        } else if (originPos == null || !existing.pos().equals(originPos)) {
            data.coordinates.remove(existing);
            if (originPos != null) {
                data.coordinates.add(new KnownCoordinate(WORLD_ORIGIN_NAME, originPos, null));
            }
            changed = true;
        }
        if (changed) {
            data.setDirty(true);
        }
    }

    public static boolean isInRange(KnownCoordinate coordinate, double range, BlockPos pos) {
        double dx = Math.abs(pos.getX() - coordinate.pos().getX());
        double dy = Math.abs(pos.getY() - coordinate.pos().getY());
        double dz = Math.abs(pos.getZ() - coordinate.pos().getZ());
        return dx <= range && dy <= range && dz <= range;
    }

    public static KnownCoordinate findNearestInRange(List<KnownCoordinate> coordinates, double range, BlockPos pos) {
        KnownCoordinate nearest = null;
        double nearestDistSqr = Double.MAX_VALUE;
        for (KnownCoordinate c : coordinates) {
            if (isInRange(c, range, pos)) {
                double dx = pos.getX() - c.pos().getX();
                double dy = pos.getY() - c.pos().getY();
                double dz = pos.getZ() - c.pos().getZ();
                double d = dx * dx + dy * dy + dz * dz;
                if (d < nearestDistSqr) {
                    nearest = c;
                    nearestDistSqr = d;
                }
            }
        }
        return nearest;
    }

    private static KnownCoordinates load(CompoundTag tag, HolderLookup.Provider provider) {
        KnownCoordinates data = new KnownCoordinates();
        ListTag list = tag.getList("coordinates", 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            String name = entry.getString("name");
            BlockPos pos = BlockPos.of(entry.getLong("pos"));
            UUID owner = entry.contains("owner") ? UUID.fromString(entry.getString("owner")) : null;
            data.coordinates.add(new KnownCoordinate(name, pos, owner));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (KnownCoordinate c : coordinates) {
            CompoundTag entry = new CompoundTag();
            entry.putString("name", c.name());
            entry.putLong("pos", c.pos().asLong());
            if (c.owner() != null) {
                entry.putString("owner", c.owner().toString());
            }
            list.add(entry);
        }
        tag.put("coordinates", list);
        return tag;
    }

    @EventBusSubscriber
    public static final class Handler {
        @SubscribeEvent
        public static void onLevelLoad(LevelEvent.Load event) {
            if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
                restoreWorldOriginIfNeeded(level);
            }
        }
    }
}
