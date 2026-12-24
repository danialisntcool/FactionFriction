package me.danialisntcool.factionfriction.omni;

import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.fml.loading.moddiscovery.AbstractJarFileModProvider;
import net.minecraftforge.forgespi.locating.IModLocator;

import java.util.List;
import java.util.Map;

public final class ForgeLocator extends AbstractJarFileModProvider implements IModLocator {
    @Override
    public List<ModFileOrException> scanMods() {
        return EmbeddedMod.all(FMLPaths.GAMEDIR.get(), FMLPaths.MODSDIR.get(), "forge-1.20.1").stream().map(found -> createMod(found.mod())).toList();
    }

    @Override
    public String name() {
        return "Faction Friction";
    }

    @Override
    public void initArguments(Map<String, ?> arguments) {}
}
