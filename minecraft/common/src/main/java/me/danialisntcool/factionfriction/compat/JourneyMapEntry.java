package me.danialisntcool.factionfriction.compat;

import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.common.JourneyMapPlugin;
import me.danialisntcool.factionfriction.core.ModInfo;

@JourneyMapPlugin(apiVersion = "2.0.0")
public final class JourneyMapEntry implements IClientPlugin {
    @Override
    public void initialize(IClientAPI api) {
        JourneyMapLink.start(api);
    }

    @Override
    public String getModId() {
        return ModInfo.ID;
    }
}
