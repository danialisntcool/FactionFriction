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
    private static final VoxelShape FLOOR = Shapes.or(Block.box(1, 0, 1, 15, 1, 15), Block.box(2, 1, 2, 14, 3, 14));
    private static final VoxelShape ALONG_Z = Shapes.or(FLOOR, Block.box(4, 3, 2, 12, 6, 14), Block.box(6, 6, 2, 10, 9, 14));
    private static final VoxelShape ALONG_X = Shapes.or(FLOOR, Block.box(2, 3, 4, 14, 6, 12), Block.box(2, 6, 6, 14, 9, 10));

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
