package sunthin.surveying;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(Surveying.MODID)
public class Surveying {
    // Define mod id in a common place for everything to reference
    public static final String MODID = "surveying";
    // Directly reference a slf4j logger
    public static final Logger LOGGER = LogUtils.getLogger();
    // Create a Deferred Register to hold Blocks which will all be registered under the "surveying" namespace
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    // Create a Deferred Register to hold Items which will all be registered under the "surveying" namespace
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    // Create a Deferred Register to hold CreativeModeTabs which will all be registered under the "surveying" namespace
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, MODID);

    // A client-side camera marker with the player's eye height, used by the total station view.
    public static final DeferredHolder<EntityType<?>, EntityType<Marker>> CAMERA_MARKER = ENTITY_TYPES.register("camera_marker",
            () -> EntityType.Builder.of(Marker::new, MobCategory.MISC).sized(0.0F, 1.9F).noSave().noSummon().build("camera_marker"));

    // Creates a new Block with the id "surveying:example_block", combining the namespace and path
    public static final DeferredBlock<Block> EXAMPLE_BLOCK = BLOCKS.registerSimpleBlock("example_block", BlockBehaviour.Properties.of().mapColor(MapColor.STONE));
    // Creates a new BlockItem with the id "surveying:example_block", combining the namespace and path
    public static final DeferredItem<BlockItem> EXAMPLE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem("example_block", EXAMPLE_BLOCK);

    // Creates a new food item with the id "surveying:example_item", nutrition 1 and saturation 2
    public static final DeferredItem<Item> EXAMPLE_ITEM = ITEMS.registerSimpleItem("example_item", new Item.Properties().food(new FoodProperties.Builder()
            .alwaysEdible().nutrition(1).saturationModifier(2f).build()));

    // The surveying probe, used to anchor coordinates by right-clicking a block.
    public static final DeferredItem<ProbeItem> PROBE = ITEMS.register("probe", () -> new ProbeItem(new Item.Properties()));

    // The creative probe, reports a block's coordinates on right-click.
    public static final DeferredItem<CreativeProbeItem> CREATIVE_PROBE = ITEMS.register("creative_probe", () -> new CreativeProbeItem(new Item.Properties()
            .component(DataComponents.RARITY, Rarity.EPIC)
            .component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)));

    // Dedicated icon item for the creative tab; has no gameplay use and is not listed in the tab.
    public static final DeferredItem<Item> TAB_ICON = ITEMS.register("tab_icon", () -> new Item(new Item.Properties()));

    // The laser rangefinder, a handheld tool item (functionality to be added).
    public static final DeferredItem<Item> LASER_RANGEFINDER = ITEMS.registerSimpleItem("laser_rangefinder", new Item.Properties());

    // The angle ruler, a handheld tool item (functionality to be added).
    public static final DeferredItem<Item> ANGLE_RULER = ITEMS.registerSimpleItem("angle_ruler", new Item.Properties());

    // The survey workbook: right-click to open the reference coordinate system image.
    public static final DeferredItem<SurveyWorkbookItem> SURVEY_WORKBOOK = ITEMS.register("survey_workbook", () -> new SurveyWorkbookItem(new Item.Properties()));

    // The tripod, a placeable full block that ignores the Safe Work restriction.
    public static final DeferredBlock<TripodBlock> TRIPOD = BLOCKS.register("tripod", () -> new TripodBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.ANVIL).strength(3.0F, 6.0F).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredItem<BlockItem> TRIPOD_ITEM = ITEMS.registerSimpleBlockItem("tripod", TRIPOD);

    // The prism, a non-full block whose collision matches its model; ignores the Safe Work restriction.
    public static final DeferredBlock<PrismBlock> PRISM = BLOCKS.register("prism", () -> new PrismBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.ANVIL).strength(3.0F, 5.0F).requiresCorrectToolForDrops().pushReaction(PushReaction.DESTROY)));
    public static final DeferredItem<BlockItem> PRISM_ITEM = ITEMS.register("prism", () -> new TripodMountedBlockItem(PRISM.get(), new Item.Properties().stacksTo(1)));

    // The total station (measuring instrument), a non-full block that ignores the Safe Work restriction.
    public static final DeferredBlock<TotalStationBlock> TOTAL_STATION = BLOCKS.register("total_station", () -> new TotalStationBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.ANVIL).strength(2.5F, 6.0F).requiresCorrectToolForDrops().pushReaction(PushReaction.DESTROY)));
    public static final DeferredItem<BlockItem> TOTAL_STATION_ITEM = ITEMS.register("total_station", () -> new TripodMountedBlockItem(TOTAL_STATION.get(), new Item.Properties().stacksTo(1)));

    // Creates a creative tab with the id "surveying:example_tab" for the example item, that is placed after the combat tab
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> EXAMPLE_TAB = CREATIVE_MODE_TABS.register("example_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.surveying")) //The language key for the title of your CreativeModeTab
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .icon(() -> TAB_ICON.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                output.accept(PROBE.get());
                output.accept(CREATIVE_PROBE.get());
                output.accept(LASER_RANGEFINDER.get());
                output.accept(ANGLE_RULER.get());
                output.accept(SURVEY_WORKBOOK.get());
                output.accept(TRIPOD_ITEM.get());
                output.accept(PRISM_ITEM.get());
                output.accept(TOTAL_STATION_ITEM.get());
            }).build());

    // The constructor for the mod class is the first code that is run when your mod is loaded.
    // FML will recognize some parameter types like IEventBus or ModContainer and pass them in automatically.
    public Surveying(IEventBus modEventBus, ModContainer modContainer) {
        // Register the commonSetup method for modloading
        modEventBus.addListener(this::commonSetup);

        // Register the Deferred Register to the mod event bus so blocks get registered
        BLOCKS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so items get registered
        ITEMS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so tabs get registered
        CREATIVE_MODE_TABS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so entity types get registered
        ENTITY_TYPES.register(modEventBus);

        // Register ourselves for server and other game events we are interested in.
        // Note that this is necessary if and only if we want *this* class (Surveying) to respond directly to events.
        // Do not add this line if there are no @SubscribeEvent-annotated functions in this class, like onServerStarting() below.
        NeoForge.EVENT_BUS.register(this);

        // Register the item to a creative tab
        modEventBus.addListener(this::addCreative);

        // Register our mod's ModConfigSpec so that FML can create and load the config file for us
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        modContainer.registerConfig(ModConfig.Type.CLIENT, FeatureRegistry.SPEC);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        // Some common setup code
        LOGGER.info("HELLO FROM COMMON SETUP");

        if (Config.LOG_DIRT_BLOCK.getAsBoolean()) {
            LOGGER.info("DIRT BLOCK >> {}", BuiltInRegistries.BLOCK.getKey(Blocks.DIRT));
        }

        LOGGER.info("{}{}", Config.MAGIC_NUMBER_INTRODUCTION.get(), Config.MAGIC_NUMBER.getAsInt());

        Config.ITEM_STRINGS.get().forEach((item) -> LOGGER.info("ITEM >> {}", item));
    }

    // Add the example block item to the building blocks tab
    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            event.accept(EXAMPLE_BLOCK_ITEM);
        }
    }

    // You can use SubscribeEvent and let the Event Bus discover methods to call
    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        // Do something when the server starts
        LOGGER.info("HELLO from server starting");
    }

    // You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
    @EventBusSubscriber(modid = Surveying.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    static class ClientModEvents {
        @SubscribeEvent
        static void onClientSetup(FMLClientSetupEvent event) {
            // Some client setup code
            LOGGER.info("HELLO FROM CLIENT SETUP");
            LOGGER.info("MINECRAFT NAME >> {}", Minecraft.getInstance().getUser().getName());
        }
    }
}
