package me.danialisntcool.factionfriction.mc;

import me.danialisntcool.factionfriction.core.ModInfo;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class Mc {
    private static final Map<ResourceKey<Level>, String> NAMES = new ConcurrentHashMap<>();
    public static Identifier resource(String path) {
        return Identifier.fromNamespaceAndPath(ModInfo.ID, path);
    }

    public static String dimension(Level level) {
        return dimension(level.dimension());
    }

    public static String dimension(ResourceKey<Level> key) {
        return NAMES.computeIfAbsent(key, id -> id.identifier().toString());
    }

    public static ServerLevel level(MinecraftServer server, String dimension) {
        Identifier id = Identifier.tryParse(dimension);
        return id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    public static boolean operator(ServerPlayer player) {
        return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    public static boolean operator(CommandSourceStack source) {
        return source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    public static MutableComponent glyph(String font, char symbol) {
        return Component.literal(String.valueOf(symbol))
            .withStyle(style -> style.withFont(new FontDescription.Resource(resource(font))).withColor(0xFFFFFF).withShadowColor(0));
    }

    public static String id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    public static Item item(String name) {
        Identifier id = Identifier.tryParse(name);
        return id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
    }

    public static void teleport(ServerPlayer player, ServerLevel level, double x, double y, double z) {
        player.teleportTo(level, x, y, z, java.util.Set.of(), player.getYRot(), player.getXRot(), false);
    }

    public static boolean beneficial(net.minecraft.world.effect.MobEffectInstance effect) {
        return effect.getEffect().value().isBeneficial();
    }

    public static int minY(Level level) {
        return level.getMinY();
    }

    private Mc() {}
}
