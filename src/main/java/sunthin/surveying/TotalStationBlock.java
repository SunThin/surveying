package sunthin.surveying;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class TotalStationBlock extends Block {
    public static final DirectionProperty FACING = DirectionProperty.create("facing", Direction.NORTH, Direction.EAST);

    // Collision matches the total station model: base + upper structure.
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(3, 0, 3, 13, 4, 13),
            Block.box(3, 4, 4, 13, 16, 12)
    );

    public TotalStationBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, snapToNorthEast(context.getHorizontalDirection().getOpposite()));
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, snapToNorthEast(rotation.rotate(state.getValue(FACING))));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    // Only two facing directions are used (north and east).
    private static Direction snapToNorthEast(Direction direction) {
        return direction.getAxis() == Direction.Axis.X ? Direction.EAST : Direction.NORTH;
    }

    // Right-clicking the total station enters its view when the clicked face matches its facing axis.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (!canEnterView(state, hitResult.getDirection())) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel && player instanceof ServerPlayer) {
            ServerPlayer serverPlayer = (ServerPlayer) player;
            if (!TotalStationView.tryEnter(serverPlayer, pos)) {
                serverPlayer.displayClientMessage(Component.translatable("message.surveying.total_station_occupied"), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    private static boolean canEnterView(BlockState state, Direction clickedFace) {
        Direction facing = state.getValue(FACING);
        if (facing == Direction.NORTH) {
            return clickedFace == Direction.NORTH || clickedFace == Direction.SOUTH;
        }
        return clickedFace == Direction.EAST || clickedFace == Direction.WEST;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    // The total station can only be placed on top of a tripod.
    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(Surveying.TRIPOD.get());
    }

    // 三脚架被移除时，全站仪也随之掉落。
    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos, boolean movedByPiston) {
        if (!state.canSurvive(level, pos)) {
            level.destroyBlock(pos, true);
        }
    }

    // Track this instrument's position while it exists as a placed block (state changes are not removals).
    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!oldState.is(this)) {
            InstrumentRegistry.recordPlacement(level, pos);
        }
        super.onPlace(state, level, pos, oldState, movedByPiston);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!newState.is(this)) {
            InstrumentRegistry.recordRemoval(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
