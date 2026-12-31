package sunthin.surveying;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public final class ModSettings {
    private static final String FILE_NAME = "surveying-server.toml";
    private static final LevelResource SERVERCONFIG = new LevelResource("serverconfig");
    private static final boolean RESTORE_ENABLED = true;

    private static final String SETTING_COORDINATE_RANGE = "坐标控制范围";

    private ModSettings() {
    }

    public static Path getFile(ServerLevel level) {
        return level.getServer().getWorldPath(SERVERCONFIG).resolve(FILE_NAME);
    }

    // Default mod settings.
    private static Map<String, Object> defaultSettings() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put(SETTING_COORDINATE_RANGE, 32);
        return map;
    }

    // Keys that the player may modify (excluded from restoration).
    private static Set<String> modifiableKeys() {
        return Set.of(SETTING_COORDINATE_RANGE);
    }

    public static int getCoordinateRange(ServerLevel level) {
        return ((Number) load(level).get(SETTING_COORDINATE_RANGE)).intValue();
    }

    public static void ensureFileExists(ServerLevel level) {
        Path file = getFile(level);
        if (Files.exists(file)) {
            return;
        }
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, serialize(defaultSettings()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException("Failed to create mod settings file", e);
        }
    }

    public static Map<String, Object> load(ServerLevel level) {
        ensureFileExists(level);
        try {
            return deserialize(Files.readString(getFile(level), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new RuntimeException("Failed to load mod settings", e);
        }
    }

    // Restore immutable settings to their defaults on world load; keep modifiable settings.
    public static void restoreIfNeeded(ServerLevel level) {
        if (!RESTORE_ENABLED) {
            return;
        }
        Map<String, Object> actual = load(level);
        Map<String, Object> defaults = defaultSettings();
        Set<String> modifiable = modifiableKeys();
        boolean changed = false;

        for (Map.Entry<String, Object> e : defaults.entrySet()) {
            String key = e.getKey();
            if (modifiable.contains(key)) {
                if (!actual.containsKey(key)) {
                    actual.put(key, e.getValue());
                    changed = true;
                }
            } else {
                if (!e.getValue().equals(actual.get(key))) {
                    actual.put(key, e.getValue());
                    changed = true;
                }
            }
        }

        for (String key : new ArrayList<>(actual.keySet())) {
            if (!defaults.containsKey(key)) {
                actual.remove(key);
                changed = true;
            }
        }

        if (changed) {
            save(level, actual);
        }
    }

    private static void save(ServerLevel level, Map<String, Object> settings) {
        try {
            Files.writeString(getFile(level), serialize(settings), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException("Failed to save mod settings", e);
        }
    }

    private static String serialize(Map<String, Object> settings) {
        List<String> lines = new ArrayList<>();
        for (Map.Entry<String, Object> e : settings.entrySet()) {
            lines.add(e.getKey() + ": " + e.getValue());
        }
        return String.join("\n", lines);
    }

    private static Map<String, Object> deserialize(String content) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (String raw : content.split("\n")) {
            String line = raw.strip();
            if (line.isEmpty()) {
                continue;
            }
            int idx = line.indexOf(':');
            if (idx < 0) {
                continue;
            }
            String key = line.substring(0, idx).strip();
            String value = line.substring(idx + 1).strip();
            try {
                result.put(key, Integer.parseInt(value));
            } catch (NumberFormatException e) {
                result.put(key, value);
            }
        }
        return result;
    }

    @Mod.EventBusSubscriber
    public static final class Handler {
        @SubscribeEvent
        public static void onCreateSpawnPosition(LevelEvent.CreateSpawnPosition event) {
            if (event.getLevel() instanceof ServerLevel) {
                ServerLevel level = (ServerLevel) event.getLevel();
                ensureFileExists(level);
            }
        }

        @SubscribeEvent
        public static void onLevelLoad(LevelEvent.Load event) {
            if (event.getLevel() instanceof ServerLevel) {
                ServerLevel level = (ServerLevel) event.getLevel();
                if (level.dimension() == Level.OVERWORLD) {
                    restoreIfNeeded(level);
                }
            }
        }
    }
}
