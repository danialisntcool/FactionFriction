package me.danialisntcool.factionfriction.omni;

import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforgespi.ILaunchContext;
import net.neoforged.neoforgespi.locating.IDiscoveryPipeline;
import net.neoforged.neoforgespi.locating.IModFileCandidateLocator;
import net.neoforged.neoforgespi.locating.IncompatibleFileReporting;
import net.neoforged.neoforgespi.locating.ModFileDiscoveryAttributes;

public final class NeoForgeLocator implements IModFileCandidateLocator {
    private static String target() {
        try {
            Class.forName("cpw.mods.modlauncher.Launcher", false, NeoForgeLocator.class.getClassLoader());
            return "neoforge-1.21.1";
        } catch (ClassNotFoundException rewritten) {
            return "neoforge-26.2";
        }
    }

    @Override
    public void findCandidates(ILaunchContext context, IDiscoveryPipeline pipeline) {
        for (EmbeddedMod found : EmbeddedMod.all(FMLPaths.GAMEDIR.get(), FMLPaths.MODSDIR.get(), target())) {
            context.addLocated(found.outer());
            pipeline.addPath(found.mod(), ModFileDiscoveryAttributes.DEFAULT, IncompatibleFileReporting.ERROR);
        }
    }

    @Override
    public String toString() {
        return "Faction Friction";
    }
}
