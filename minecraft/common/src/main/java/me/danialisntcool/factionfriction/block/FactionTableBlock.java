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

public final class FactionTableBlock extends ModBlock {
    private static final VoxelShape FOOT = Shapes.or(Block.box(0, 0, 0, 16, 3, 16), Block.box(3, 3, 3, 13, 9, 13));
    private static final VoxelShape NORTH = Shapes.or(FOOT, Block.box(0, 8, 0, 16, 11, 5), Block.box(0, 9, 5, 16, 14, 11), Block.box(0, 11, 11, 16, 16, 16));
    private static final VoxelShape SOUTH = Shapes.or(FOOT, Block.box(0, 8, 11, 16, 11, 16), Block.box(0, 9, 5, 16, 14, 11), Block.box(0, 11, 0, 16, 16, 5));
    private static final VoxelShape WEST = Shapes.or(FOOT, Block.box(0, 8, 0, 5, 11, 16), Block.box(5, 9, 0, 11, 14, 16), Block.box(11, 11, 0, 16, 16, 16));
    private static final VoxelShape EAST = Shapes.or(FOOT, Block.box(11, 8, 0, 16, 11, 16), Block.box(5, 9, 0, 11, 14, 16), Block.box(0, 11, 0, 5, 16, 16));

    public FactionTableBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (context.getPlayer() instanceof ServerPlayer player && FactionMod.server() != null) {
            var actor = FactionMod.bridge().describe(player);
            if (!FactionMod.server().territory.canPlaceTable(actor, Guard.site(context.getLevel(), context.getClickedPos()))) {
                return null;
            }
        }
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!(placer instanceof ServerPlayer player) || FactionMod.server() == null) {
            return;
        }
        FactionMod.later(() -> {
            if (level.hasChunkAt(pos) && level.getBlockState(pos).is(this)) {
                FactionMod.server().territory.tablePlaced(FactionMod.bridge().describe(player), Guard.site(level, pos));
            }
        });
    }

    @Override
    protected void removed(BlockState state, ServerLevel level, BlockPos pos) {
        if (FactionMod.server() != null) {
            FactionMod.server().territory.tableRemoved(Guard.site(level, pos), state.getValue(FACING).get2DDataValue());
        }
    }

    @Override
    protected void used(Level level, BlockPos pos, Player player) {
        if (player instanceof ServerPlayer user && FactionMod.server() != null) {
            FactionMod.server().territory.useTable(FactionMod.bridge().describe(user), Guard.site(level, pos));
        }
    }

    @Override
    protected VoxelShape outline(BlockState state) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case EAST -> EAST;
            default -> NORTH;
        };
    }
}
