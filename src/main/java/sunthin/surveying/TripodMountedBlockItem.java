package sunthin.surveying;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

public class TripodMountedBlockItem extends BlockItem {
    public TripodMountedBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    // These instruments can only be placed on top of a tripod; otherwise warn the player and cancel placement.
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos placePos = context.getClickedPos().relative(context.getClickedFace());
        if (!level.getBlockState(placePos.below()).is(Surveying.TRIPOD.get())) {
            if (level.isClientSide() && context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(
                        Component.translatable("message.surveying.place_on_tripod", Component.translatable(this.getDescriptionId())),
                        false
                );
            }
            return InteractionResult.FAIL;
        }
        return super.useOn(context);
    }
}
