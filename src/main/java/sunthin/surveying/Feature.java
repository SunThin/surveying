package sunthin.surveying;

import net.minecraftforge.common.ForgeConfigSpec;

public final class Feature {
    private final String id;
    private final ForgeConfigSpec.BooleanValue enabled;

    public Feature(String id, ForgeConfigSpec.BooleanValue enabled) {
        this.id = id;
        this.enabled = enabled;
    }

    public String id() {
        return id;
    }

    public boolean isEnabled() {
        return enabled.get();
    }

    public void setEnabled(boolean value) {
        enabled.set(value);
    }
}
