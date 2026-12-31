package sunthin.surveying;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class PrismBlock extends Block {
    // 8 horizontal directions: 0=north, 1=northeast, 2=east, 3=southeast, 4=south, 5=southwest, 6=west, 7=northwest.
    public static final IntegerProperty ROTATION = IntegerProperty.create("rotation", 0, 7);

    // Collision matches the prism model: base + pillar + upper structure (back/mirror/supports).
    private static final VoxelShape SHAPE = Shapes.or(
            Shapes.or(
                    Block.box(3, 0, 3, 13, 5, 13),
                    Block.box(6.5, 5, 6.5, 9.5, 10, 9.5)
            ),
            Block.box(2.5, 10, 4.5, 13.5, 16, 9.5)
    );

    public PrismBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(ROTATION, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ROTATION);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    // The prism can only be placed on top of a tripod.
    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(Surveying.TRIPOD.get());
    }

    // 三脚架被移除时，棱镜也随之掉落。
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

    // Sneak + right-click cycles the direction clockwise (viewed from above).
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                int next = (state.getValue(ROTATION) + 1) % 8;
                level.setBlock(pos, state.setValue(ROTATION, next), 3);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        return InteractionResult.PASS;
    }
}
