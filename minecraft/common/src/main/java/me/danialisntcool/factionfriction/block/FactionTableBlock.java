package me.danialisntcool.factionfriction.block;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.core.net.ToClient;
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
    private static final VoxelShape FOOT = Shapes.or(Block.box(2, 0, 2, 14, 2, 14), Block.box(5, 2, 5, 11, 9, 11));
    private static final VoxelShape ALONG_Z = Shapes.or(FOOT, Block.box(1, 8, 3, 15, 13, 13));
    private static final VoxelShape ALONG_X = Shapes.or(FOOT, Block.box(3, 8, 1, 13, 13, 15));

    public FactionTableBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (context.getPlayer() instanceof ServerPlayer player && FactionMod.server() != null) {
            var actor = FactionMod.bridge().describe(player);
            String problem = FactionMod.server().territory.tableProblem(actor, Guard.site(context.getLevel(), context.getClickedPos()));
            if (problem != null) {
                FactionMod.server().sync.deny(actor, problem);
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
            FactionMod.server().territory.tableRemoved(Guard.site(level, pos));
        }
    }

    @Override
    protected void used(Level level, BlockPos pos, Player player) {
        if (player instanceof ServerPlayer user && FactionMod.server() != null) {
            FactionMod.server().sync.open(user.getUUID(), ToClient.Page.MENU);
        }
    }

    @Override
    protected VoxelShape outline(BlockState state) {
        return state.getValue(FACING).getAxis() == Direction.Axis.X ? ALONG_X : ALONG_Z;
    }
}
