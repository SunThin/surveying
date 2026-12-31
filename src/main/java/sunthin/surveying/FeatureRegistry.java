package sunthin.surveying;

import java.util.ArrayList;
import java.util.List;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.config.ModConfig;

public final class FeatureRegistry {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    private static final List<Feature> FEATURES = new ArrayList<>();
    private static ModConfig config;

    private static Feature register(String id, boolean defaultValue) {
        Feature feature = new Feature(id, BUILDER.define(id, defaultValue));
        FEATURES.add(feature);
        return feature;
    }

    // Global features (游戏外), applied when creating a world.
    public static final Feature WORLD_ORIGIN = register("world_origin", true);
    public static final Feature REAL_COORDS = register("real_coords", true);
    public static final Feature SAFE_WORK = register("safe_work", true);

    public static final List<Feature> ALL = List.copyOf(FEATURES);
    public static final ForgeConfigSpec SPEC = BUILDER.build();

    public static void init(ModConfig modConfig) {
        FeatureRegistry.config = modConfig;
    }

    public static void save() {
        if (config != null) {
            config.save();
        }
    }
}
