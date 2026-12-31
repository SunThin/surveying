package sunthin.surveying.client;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import sunthin.surveying.Surveying;

@Mod.EventBusSubscriber(value = Dist.CLIENT)
public final class ItemTooltipHandler {
    private ItemTooltipHandler() {
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        Item item = event.getItemStack().getItem();
        if (item == Surveying.PROBE.get()) {
            addItemTooltip(event, "probe");
        } else if (item == Surveying.CREATIVE_PROBE.get()) {
            event.getToolTip().add(Component.translatable("tooltip.surveying.item.creative_probe"));
            event.getToolTip().add(Component.translatable("tooltip.surveying.item.creative_probe.extra").withStyle(ChatFormatting.DARK_GRAY));
            event.getToolTip().add(Component.translatable("tooltip.surveying.item.creative_probe.extra2").withStyle(ChatFormatting.DARK_GRAY));
        } else if (item == Surveying.LASER_RANGEFINDER.get()) {
            addItemTooltip(event, "laser_rangefinder");
        } else if (item == Surveying.TRIPOD_ITEM.get()) {
            event.getToolTip().add(Component.translatable("tooltip.surveying.item.tripod"));
            event.getToolTip().add(Component.translatable("tooltip.surveying.item.tripod.extra").withStyle(ChatFormatting.DARK_GRAY));
            event.getToolTip().add(Component.translatable("tooltip.surveying.item.tripod.extra2").withStyle(ChatFormatting.DARK_GRAY));
        } else if (item == Surveying.PRISM_ITEM.get()) {
            addItemTooltip(event, "prism");
        } else if (item == Surveying.TOTAL_STATION_ITEM.get()) {
            addItemTooltip(event, "total_station");
        } else if (item == Surveying.SURVEY_WORKBOOK.get()) {
            addItemTooltip(event, "survey_workbook");
        }
    }

    private static void addItemTooltip(ItemTooltipEvent event, String id) {
        event.getToolTip().add(Component.translatable("tooltip.surveying.item." + id));
        event.getToolTip().add(Component.translatable("tooltip.surveying.item." + id + ".extra").withStyle(ChatFormatting.DARK_GRAY));
    }
}
