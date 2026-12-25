package me.danialisntcool.factionfriction.block;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class SiegeCampBlock extends ModBlock {
    private static final VoxelShape WALLS = Block.box(0, 0, 0, 16, 8, 16);
    private static final VoxelShape ALONG_Z = Shapes.or(WALLS, Block.box(2.5, 8, 0, 13.5, 11, 16), Block.box(5.5, 11, 0, 10.5, 16, 16));
    private static final VoxelShape ALONG_X = Shapes.or(WALLS, Block.box(0, 8, 2.5, 16, 11, 13.5), Block.box(0, 11, 5.5, 16, 16, 10.5));

    public SiegeCampBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (context.getPlayer() instanceof ServerPlayer player && FactionMod.server() != null
            && !FactionMod.server().conflict.canPlace(FactionMod.bridge().describe(player), Guard.site(context.getLevel(), context.getClickedPos()))) {
            return null;
        }
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!(placer instanceof ServerPlayer player) || FactionMod.server() == null) {
            return;
        }
        var site = Guard.site(level, pos);
        FactionMod.later(() -> {
            if (level.hasChunkAt(pos) && level.getBlockState(pos).is(this) && FactionMod.server().realm.siegeAt(site) == null) {
                FactionMod.server().conflict.campPlaced(FactionMod.bridge().describe(player), site);
            }
        });
    }

    @Override
    protected void removed(BlockState state, ServerLevel level, BlockPos pos) {
        if (FactionMod.server() != null) {
            FactionMod.server().conflict.campRemoved(Guard.site(level, pos));
        }
    }

    @Override
    protected void used(Level level, BlockPos pos, Player player) {
        if (player instanceof ServerPlayer user && FactionMod.server() != null) {
            FactionMod.server().conflict.openCamp(FactionMod.bridge().describe(user), Guard.site(level, pos));
        }
    }

    @Override
    protected VoxelShape outline(BlockState state) {
        return state.getValue(FACING).getAxis() == Direction.Axis.X ? ALONG_X : ALONG_Z;
    }
}
