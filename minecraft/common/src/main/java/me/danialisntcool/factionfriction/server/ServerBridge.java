package me.danialisntcool.factionfriction.server;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.ModContent;
import me.danialisntcool.factionfriction.Platform;
import me.danialisntcool.factionfriction.compat.Compat;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.server.Actor;
import me.danialisntcool.factionfriction.core.server.ServerPort;
import me.danialisntcool.factionfriction.mc.Mc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ServerBridge implements ServerPort {
    private final MinecraftServer minecraft;

    public ServerBridge(MinecraftServer minecraft) {
        this.minecraft = minecraft;
    }

    public MinecraftServer minecraft() {
        return minecraft;
    }

    public Actor describe(ServerPlayer player) {
        UUID account = player.getUUID();
        return new Actor(account, Compat.persona(player), player.getScoreboardName(), Mc.operator(player),
            FactionMod.bypassing(account), player.isSpectator(), Guard.chunk(player.level(), player.blockPosition()));
    }

    public boolean present(ServerPlayer player) {
        return minecraft.getPlayerList().getPlayer(player.getUUID()) == player;
    }

    @Override
    public List<Actor> online() {
        return minecraft.getPlayerList().getPlayers().stream().map(this::describe).toList();
    }

    @Override
    public Actor actor(UUID account) {
        ServerPlayer player = minecraft.getPlayerList().getPlayer(account);
        return player == null ? null : describe(player);
    }

    @Override
    public void send(UUID account, byte[] payload) {
        ServerPlayer player = minecraft.getPlayerList().getPlayer(account);
        if (player != null && Platform.get().reaches(player)) {
            Platform.get().send(player, payload);
        }
    }

    @Override
    public long ticks() {
        return minecraft.overworld().getGameTime();
    }

    @Override
    public long now() {
        return System.currentTimeMillis();
    }

    @Override
    public void force(ChunkRef chunk, boolean enabled) {
        var level = Mc.level(minecraft, chunk.world());
        if (level != null) {
            level.setChunkForced(chunk.x(), chunk.z(), enabled);
        }
    }

    @Override
    public boolean worldExists(String world) {
        return Mc.level(minecraft, world) != null;
    }

    @Override
    public CampState camp(Site site) {
        var level = Mc.level(minecraft, site.world());
        if (level == null) {
            return CampState.MISSING;
        }
        var pos = new BlockPos(site.x(), site.y(), site.z());
        if (!level.hasChunkAt(pos)) {
            return CampState.UNLOADED;
        }
        return level.getBlockState(pos).is(ModContent.camp()) ? CampState.STANDING : CampState.MISSING;
    }

    @Override
    public boolean tableStands(Site site) {
        var level = Mc.level(minecraft, site.world());
        var pos = new BlockPos(site.x(), site.y(), site.z());
        return level != null && level.hasChunkAt(pos) && level.getBlockState(pos).is(ModContent.table());
    }

    @Override
    public Site raiseTable(Site site, int turn, boolean surface) {
        var level = Mc.level(minecraft, site.world());
        if (level == null) {
            return null;
        }
        var pos = new BlockPos(site.x(), site.y(), site.z());
        level.getChunk(pos);
        if (surface) {
            pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
        }
        if (!level.isInWorldBounds(pos)) {
            return null;
        }
        if (!level.getBlockState(pos).isAir()) {
            level.destroyBlock(pos, true);
        }
        var state = ModContent.table().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.from2DDataValue(turn));
        level.setBlock(pos, state, Block.UPDATE_ALL);
        return level.getBlockState(pos).is(ModContent.table()) ? Guard.site(level, pos) : null;
    }

    @Override
    public Site place(UUID account) {
        ServerPlayer player = minecraft.getPlayerList().getPlayer(account);
        return player == null ? null : Guard.site(player.level(), player.blockPosition());
    }

    @Override
    public boolean toggleBypass(UUID account) {
        return FactionMod.toggleBypass(account);
    }

    @Override
    public void visit(UUID account, Site site) {
        ServerPlayer player = minecraft.getPlayerList().getPlayer(account);
        var level = Mc.level(minecraft, site.world());
        if (player != null && level != null) {
            Mc.teleport(player, level, site.x() + 0.5, site.y() + 1, site.z() + 0.5);
        }
    }

    @Override
    public void audit(String text) {
        FactionMod.LOGGER.info("{}", text);
    }

    @Override
    public void clearCamp(Site site) {
        if (camp(site) == CampState.STANDING) {
            Mc.level(minecraft, site.world()).setBlock(new BlockPos(site.x(), site.y(), site.z()),
                Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    public boolean charge(UUID account, List<String> price, int times) {
        ServerPlayer player = minecraft.getPlayerList().getPlayer(account);
        if (price.isEmpty() || player != null && player.isCreative()) {
            return true;
        }
        if (player == null) {
            return false;
        }
        Map<Item, Integer> needed = new LinkedHashMap<>();
        for (String entry : price) {
            int split = entry.lastIndexOf('=');
            Item item = Mc.item(entry.substring(0, split));
            if (item == null) {
                FactionMod.LOGGER.warn("Unknown item in claims.price: {}", entry);
                return false;
            }
            needed.merge(item, Integer.parseInt(entry.substring(split + 1)) * times, Integer::sum);
        }
        var inventory = player.getInventory();
        for (var cost : needed.entrySet()) {
            int held = 0;
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                var stack = inventory.getItem(slot);
                held += stack.is(cost.getKey()) ? stack.getCount() : 0;
            }
            if (held < cost.getValue()) {
                return false;
            }
        }
        for (var cost : needed.entrySet()) {
            int left = cost.getValue();
            for (int slot = 0; slot < inventory.getContainerSize() && left > 0; slot++) {
                var stack = inventory.getItem(slot);
                if (stack.is(cost.getKey())) {
                    int taken = Math.min(left, stack.getCount());
                    stack.shrink(taken);
                    left -= taken;
                }
            }
        }
        inventory.setChanged();
        return true;
    }

    @Override
    public void rulesChanged() {
        FactionMod.saveRules();
    }
}
