package sunthin.surveying;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;

// The value here should match an entry in the META-INF/mods.toml file
@Mod(Surveying.MODID)
public class Surveying {
    // Define mod id in a common place for everything to reference
    public static final String MODID = "surveying";
    // Directly reference a slf4j logger
    public static final Logger LOGGER = LogUtils.getLogger();
    // Create a Deferred Register to hold Blocks which will all be registered under the "surveying" namespace
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    // Create a Deferred Register to hold Items which will all be registered under the "surveying" namespace
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    // Create a Deferred Register to hold CreativeModeTabs which will all be registered under the "surveying" namespace
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    // Create a Deferred Register to hold EntityTypes which will all be registered under the "surveying" namespace
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, MODID);

    // A client-side camera marker with the player's eye height, used by the total station view.
    public static final RegistryObject<EntityType<Marker>> CAMERA_MARKER = ENTITY_TYPES.register("camera_marker",
            () -> EntityType.Builder.of(Marker::new, MobCategory.MISC).sized(0.0F, 1.9F).noSave().noSummon().build("camera_marker"));

    // The surveying probe, used to anchor coordinates by right-clicking a block.
    public static final RegistryObject<ProbeItem> PROBE = ITEMS.register("probe", () -> new ProbeItem(new Item.Properties()));

    // The creative probe, reports a block's coordinates on right-click.
    public static final RegistryObject<CreativeProbeItem> CREATIVE_PROBE = ITEMS.register("creative_probe",
            () -> new CreativeProbeItem(new Item.Properties().rarity(Rarity.EPIC)));

    // Dedicated icon item for the creative tab; has no gameplay use and is not listed in the tab.
    public static final RegistryObject<Item> TAB_ICON = ITEMS.register("tab_icon", () -> new Item(new Item.Properties()));

    // The laser rangefinder, a handheld tool item (functionality to be added).
    public static final RegistryObject<Item> LASER_RANGEFINDER = ITEMS.register("laser_rangefinder", () -> new Item(new Item.Properties()));

    // The angle ruler, a handheld tool item (functionality to be added).
    public static final RegistryObject<Item> ANGLE_RULER = ITEMS.register("angle_ruler", () -> new Item(new Item.Properties()));

    // The survey workbook: right-click to open the reference coordinate system image.
    public static final RegistryObject<SurveyWorkbookItem> SURVEY_WORKBOOK = ITEMS.register("survey_workbook", () -> new SurveyWorkbookItem(new Item.Properties()));

    // The tripod, a placeable full block that ignores the Safe Work restriction.
    public static final RegistryObject<TripodBlock> TRIPOD = BLOCKS.register("tripod", () -> new TripodBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.ANVIL).strength(3.0F, 6.0F).requiresCorrectToolForDrops().noOcclusion()));
    public static final RegistryObject<Item> TRIPOD_ITEM = ITEMS.register("tripod", () -> new BlockItem(TRIPOD.get(), new Item.Properties()));

    // The prism, a non-full block whose collision matches its model; ignores the Safe Work restriction.
    public static final RegistryObject<PrismBlock> PRISM = BLOCKS.register("prism", () -> new PrismBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.ANVIL).strength(3.0F, 5.0F).requiresCorrectToolForDrops().pushReaction(PushReaction.DESTROY)));
    public static final RegistryObject<Item> PRISM_ITEM = ITEMS.register("prism", () -> new TripodMountedBlockItem(PRISM.get(), new Item.Properties().stacksTo(1)));

    // The total station (measuring instrument), a non-full block that ignores the Safe Work restriction.
    public static final RegistryObject<TotalStationBlock> TOTAL_STATION = BLOCKS.register("total_station", () -> new TotalStationBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.ANVIL).strength(2.5F, 6.0F).requiresCorrectToolForDrops().pushReaction(PushReaction.DESTROY)));
    public static final RegistryObject<Item> TOTAL_STATION_ITEM = ITEMS.register("total_station", () -> new TripodMountedBlockItem(TOTAL_STATION.get(), new Item.Properties().stacksTo(1)));

    // The creative tab holding all the surveying items, placed after the combat tab.
    public static final RegistryObject<CreativeModeTab> SURVEYING_TAB = CREATIVE_MODE_TABS.register("surveying_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.surveying")) // The language key for the title of the CreativeModeTab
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
    // Forge 1.20.1 only supports a no-arg constructor; get the mod event bus from the loading context.
    public Surveying() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        // Register the Deferred Registers to the mod event bus.
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        CREATIVE_MODE_TABS.register(modEventBus);
        ENTITY_TYPES.register(modEventBus);

        // Register the client config. Forge 1.20.1's registerConfig returns void, so build the
        // ModConfig by hand to keep a reference we can call save() on later (see FeatureRegistry).
        ModContainer container = ModLoadingContext.get().getActiveContainer();
        ModConfig clientConfig = new ModConfig(ModConfig.Type.CLIENT, FeatureRegistry.SPEC, container);
        container.addConfig(clientConfig);
        FeatureRegistry.init(clientConfig);

        // Register the network channel messages.
        SurveyingNetwork.register();
    }
}
