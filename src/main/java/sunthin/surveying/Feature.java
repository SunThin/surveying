package sunthin.surveying;

import net.neoforged.neoforge.common.ModConfigSpec;

public record Feature(String id, ModConfigSpec.BooleanValue enabled) {

    public boolean isEnabled() {
        return enabled.get();
    }

    public void setEnabled(boolean value) {
        enabled.set(value);
    }
}
