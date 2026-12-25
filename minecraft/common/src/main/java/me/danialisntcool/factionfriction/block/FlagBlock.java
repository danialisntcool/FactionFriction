package me.danialisntcool.factionfriction.block;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class FlagBlock extends ModBlock implements EntityBlock {
    public static final int HEIGHT = 5;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, HEIGHT - 1);
    private static final VoxelShape BASE = Shapes.or(Block.box(0, 0, 0, 16, 4, 16), Block.box(6.5, 4, 6.5, 9.5, 16, 9.5));
    private static final VoxelShape MAST = Block.box(6.5, 0, 6.5, 9.5, 16, 9.5);

    public FlagBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 0));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos base = context.getClickedPos();
        for (int i = 1; i < HEIGHT; i++) {
            BlockPos above = base.above(i);
            if (!Level.isInSpawnableBounds(above) || !level.isInWorldBounds(above) || !level.getBlockState(above).canBeReplaced()) {
                return null;
            }
        }
        if (context.getPlayer() instanceof ServerPlayer player && FactionMod.server() != null) {
            var server = FactionMod.server();
            var actor = FactionMod.bridge().describe(player);
            var own = server.realm.factionId(actor.persona());
            if (own == null) {
                server.sync.deny(actor, "no_faction");
                return null;
            }
            if (server.rules.flagLand.get() && !own.equals(server.realm.claims.owner(Guard.chunk(level, base)))) {
                server.sync.deny(actor, "flag_land");
                return null;
            }
        }
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        for (int i = 1; i < HEIGHT; i++) {
            level.setBlock(pos.above(i), state.setValue(PART, i), Block.UPDATE_ALL);
        }
        FlagBlockEntity.assign(level, pos, placer);
    }

    @Override
    protected void removed(BlockState state, ServerLevel level, BlockPos pos) {
        BlockPos base = pos.below(state.getValue(PART));
        for (int i = 0; i < HEIGHT; i++) {
            BlockPos part = base.above(i);
            BlockState other = level.getBlockState(part);
            if (!part.equals(pos) && other.is(this) && other.getValue(PART) == i) {
                level.removeBlock(part, false);
            }
        }
    }

    @Override
    protected VoxelShape outline(BlockState state) {
        return state.getValue(PART) == 0 ? BASE : MAST;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == 0 ? new FlagBlockEntity(pos, state) : null;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }
}
