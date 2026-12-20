package com.aeroporto;

import com.aeroporto.aircraft.AircraftItem;
import com.aeroporto.aircraft.DroneEntity;
import com.aeroporto.aircraft.HelicopterEntity;
import com.aeroporto.aircraft.PlaneEntity;
import com.aeroporto.block.ApproachLightBlock;
import com.aeroporto.network.AeroNetwork;
import com.aeroporto.block.FuelPumpBlock;
import com.aeroporto.block.HangarDoorBlock;
import com.aeroporto.block.RadarBlock;
import com.aeroporto.block.entity.FuelPumpBlockEntity;
import com.aeroporto.block.entity.RadarBlockEntity;
import com.aeroporto.block.LampBlock;
import com.aeroporto.block.LightBlock;
import com.aeroporto.block.MarkingBlock;
import com.aeroporto.block.TaxiSignBlock;
import com.aeroporto.block.WindsockBlock;
import com.aeroporto.compat.ShaderPackCompat;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.aeroporto.block.DistillerBlock;
import com.aeroporto.block.PumpDistillerBlock;
import com.aeroporto.menu.FuelPumpMenu;
import com.aeroporto.block.entity.DistillerBlockEntity;
import com.aeroporto.fuel.AvgasItem;
import com.aeroporto.menu.DistillerMenu;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import com.aeroporto.blueprint.Blueprint;
import com.aeroporto.blueprint.BlueprintItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

@Mod(Aeroporto.MODID)
public class Aeroporto {
    public static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();

    public static final String MODID = "aeroporto";

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MODID);
    public static final RegistryObject<SoundEvent> PLANE_ENGINE_SOUND = sound("plane_engine");
    public static final RegistryObject<SoundEvent> HELICOPTER_START_SOUND = sound("helicopter_start");
    public static final RegistryObject<SoundEvent> HELICOPTER_ROTOR_SOUND = sound("helicopter_rotor");
    public static final RegistryObject<SoundEvent> HELICOPTER_STOP_SOUND = sound("helicopter_stop");
    public static final RegistryObject<SoundEvent> DRONE_ROTOR_SOUND = sound("drone_rotor");
    public static final RegistryObject<SoundEvent> STALL_WARNING_SOUND = sound("stall_warning");
    public static final RegistryObject<SoundEvent> OVERSPEED_WARNING_SOUND = sound("overspeed_warning");
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, MODID);
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    /** Ordem em que os itens aparecem na aba criativa. */
    private static final List<RegistryObject<? extends Block>> TAB_ORDER = new ArrayList<>();

    /** Marcações de linha que também têm versão desgastada. */
    public static final String[] LINE_MARKINGS = {
            "marking_center", "marking_edge", "marking_threshold", "marking_arrow", "marking_full_white",
            "marking_taxi", "marking_taxi_curve", "marking_hold_short", "marking_full_yellow"};
    /** Números e letras de cabeceira. */
    public static final String[] RUNWAY_GLYPHS = {"0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "l", "r", "c"};
    public static final String[] LIGHT_COLORS = {"white", "blue", "red", "green", "yellow"};

    // ---------- Pista ----------
    public static final RegistryObject<Block> ASPHALT = block("asphalt", () -> new Block(asphalt()));
    public static final RegistryObject<Block> ASPHALT_WORN = block("asphalt_worn", () -> new Block(asphalt()));
    public static final RegistryObject<SlabBlock> ASPHALT_SLAB = block("asphalt_slab", () -> new SlabBlock(asphalt()));
    public static final RegistryObject<SlabBlock> ASPHALT_WORN_SLAB = block("asphalt_worn_slab", () -> new SlabBlock(asphalt()));

    static {
        for (String m : LINE_MARKINGS) block(m, () -> new MarkingBlock(asphalt()));
        for (String g : RUNWAY_GLYPHS) block("marking_number_" + g, () -> new MarkingBlock(asphalt()));
        for (String m : LINE_MARKINGS) block(m + "_worn", () -> new MarkingBlock(asphalt()));
    }

    // ---------- Iluminação ----------
    private static final VoxelShape EDGE_LIGHT_SHAPE = Block.box(5, 0, 5, 11, 10, 11);

    static {
        for (String c : LIGHT_COLORS) block("edge_light_" + c, () -> new LightBlock(light(10), EDGE_LIGHT_SHAPE));
    }

    public static final RegistryObject<ApproachLightBlock> APPROACH_LIGHT = block("approach_light",
            () -> new ApproachLightBlock(light(9)));
    public static final RegistryObject<LightBlock> ROTATING_BEACON = block("rotating_beacon",
            () -> new LightBlock(light(13), Block.box(4, 0, 4, 12, 10, 12)));
    public static final RegistryObject<LightBlock> OBSTRUCTION_LIGHT = block("obstruction_light",
            () -> new LightBlock(light(7), Block.box(5.5, 0, 5.5, 10.5, 7.5, 10.5)));
    /** Cores extras da luz de obstáculo (a vermelha é a {@link #OBSTRUCTION_LIGHT}). */
    public static final String[] OBSTRUCTION_COLORS = {"white", "orange", "yellow", "lime", "green", "cyan",
            "light_blue", "blue", "purple", "magenta", "pink", "brown", "light_gray", "gray", "black"};

    static {
        for (String c : OBSTRUCTION_COLORS) block("obstruction_light_" + c,
                () -> new LightBlock(light(7), Block.box(5.5, 0, 5.5, 10.5, 7.5, 10.5)));
    }

    // ---------- Sinalização ----------
    public static final RegistryObject<TaxiSignBlock> TAXIWAY_SIGN = block("taxiway_sign",
            () -> new TaxiSignBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW)
                    .strength(1.0F).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 4)));
    public static final RegistryObject<WindsockBlock> WINDSOCK = block("windsock",
            () -> new WindsockBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE)
                    .strength(1.0F).sound(SoundType.METAL).noOcclusion().randomTicks()));
    public static final RegistryObject<LampBlock> TRAFFIC_CONE = block("traffic_cone",
            () -> new LampBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE)
                    .strength(0.3F).sound(SoundType.WOOL).noOcclusion(),
                    Shapes.or(Block.box(2, 0, 2, 14, 1, 14), Block.box(4, 1, 4, 12, 13, 12))));

    // ---------- Estruturas ----------
    public static final RegistryObject<HangarDoorBlock> HANGAR_DOOR = block("hangar_door",
            () -> new HangarDoorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(3.0F, 8.0F).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<RadarBlock> RADAR = block("radar",
            () -> new RadarBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(2.5F, 6.0F).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<FuelPumpBlock> FUEL_PUMP = block("fuel_pump",
            () -> new FuelPumpBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED)
                    .strength(2.5F, 6.0F).sound(SoundType.METAL).noOcclusion()));

    // ---------- Hangar e heliponto ----------
    public static final String[] CORRUGATED_COLORS = {"gray", "white", "olive", "rusty"};

    static {
        for (String c : CORRUGATED_COLORS) block("corrugated_metal_" + c, () -> new Block(metal()));
    }

    public static final RegistryObject<Block> HANGAR_ROOF = block("hangar_roof", () -> new Block(metal()));
    public static final RegistryObject<StairBlock> HANGAR_ROOF_STAIRS = block("hangar_roof_stairs",
            () -> new StairBlock(() -> HANGAR_ROOF.get().defaultBlockState(), metal()));
    public static final RegistryObject<SlabBlock> HANGAR_ROOF_SLAB = block("hangar_roof_slab", () -> new SlabBlock(metal()));
    public static final RegistryObject<RotatedPillarBlock> STEEL_BEAM = block("steel_beam",
            () -> new RotatedPillarBlock(metal().strength(4.0F, 8.0F)));
    public static final RegistryObject<Block> HANGAR_FLOOR = block("hangar_floor", () -> new Block(floor(MapColor.STONE)));
    public static final RegistryObject<MarkingBlock> HANGAR_FLOOR_LINE = block("hangar_floor_line",
            () -> new MarkingBlock(floor(MapColor.STONE)));
    public static final RegistryObject<Block> HAZARD_STRIPES = block("hazard_stripes", () -> new Block(floor(MapColor.COLOR_YELLOW)));
    public static final RegistryObject<LightBlock> HANGAR_LAMP = block("hangar_lamp",
            () -> new LightBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.0F)
                    .sound(SoundType.LANTERN).noOcclusion().lightLevel(s -> LightBlock.emission(s, 15)), Block.box(4, 8, 4, 12, 16, 12),
                    net.minecraft.core.Direction.DOWN));
    public static final RegistryObject<Block> HELIPAD_CONCRETE = block("helipad_concrete", () -> new Block(floor(MapColor.COLOR_GREEN)));
    public static final RegistryObject<MarkingBlock> HELIPAD_EDGE = block("helipad_edge", () -> new MarkingBlock(floor(MapColor.COLOR_GREEN)));
    public static final RegistryObject<MarkingBlock> HELIPAD_CORNER = block("helipad_corner", () -> new MarkingBlock(floor(MapColor.COLOR_GREEN)));
    public static final RegistryObject<MarkingBlock> HELIPAD_H_SIDE = block("helipad_h_side", () -> new MarkingBlock(floor(MapColor.COLOR_GREEN)));
    public static final RegistryObject<MarkingBlock> HELIPAD_H_CENTER = block("helipad_h_center", () -> new MarkingBlock(floor(MapColor.COLOR_GREEN)));
    public static final RegistryObject<LightBlock> HELIPORT_BEACON = block("heliport_beacon",
            () -> new LightBlock(light(13), Block.box(4, 0, 4, 12, 10, 12)));

    public static final RegistryObject<DistillerBlock> DISTILLER = block("distiller",
            () -> new DistillerBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(3.0F, 6.0F)
                    .sound(SoundType.COPPER).noOcclusion().lightLevel(s -> s.getValue(DistillerBlock.LIT) ? 9 : 0)));

    public static final RegistryObject<PumpDistillerBlock> PUMP_DISTILLER = block("pump_distiller",
            () -> new PumpDistillerBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(3.0F, 6.0F)
                    .sound(SoundType.COPPER).noOcclusion().lightLevel(s -> s.getValue(DistillerBlock.LIT) ? 9 : 0)));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<RadarBlockEntity>> RADAR_BE = BLOCK_ENTITIES.register("radar",
            () -> BlockEntityType.Builder.of(RadarBlockEntity::new, RADAR.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<FuelPumpBlockEntity>> FUEL_PUMP_BE = BLOCK_ENTITIES.register("fuel_pump",
            () -> BlockEntityType.Builder.of(FuelPumpBlockEntity::new, FUEL_PUMP.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<DistillerBlockEntity>> DISTILLER_BE = BLOCK_ENTITIES.register("distiller",
            () -> BlockEntityType.Builder.of(DistillerBlockEntity::new, DISTILLER.get(), PUMP_DISTILLER.get()).build(null));
    public static final RegistryObject<MenuType<FuelPumpMenu>> FUEL_PUMP_MENU = MENUS.register("fuel_pump",
            () -> new MenuType<>(FuelPumpMenu::new, FeatureFlags.VANILLA_SET));
    public static final RegistryObject<MenuType<DistillerMenu>> DISTILLER_MENU = MENUS.register("distiller",
            () -> new MenuType<>(DistillerMenu::new, FeatureFlags.VANILLA_SET));

    // ---------- Aeronaves ----------
    public static final RegistryObject<EntityType<PlaneEntity>> PLANE = ENTITY_TYPES.register("plane",
            () -> EntityType.Builder.<PlaneEntity>of(PlaneEntity::new, MobCategory.MISC).sized(2.5F, 2.2F)
                    .clientTrackingRange(12).updateInterval(1).build("plane"));
    public static final RegistryObject<EntityType<HelicopterEntity>> HELICOPTER = ENTITY_TYPES.register("helicopter",
            () -> EntityType.Builder.<HelicopterEntity>of(HelicopterEntity::new, MobCategory.MISC).sized(2.0F, 2.1F)
                    .clientTrackingRange(12).updateInterval(1).build("helicopter"));
    public static final RegistryObject<EntityType<com.aeroporto.aircraft.ParachuteEntity>> PARACHUTE = ENTITY_TYPES.register("parachute",
            () -> EntityType.Builder.<com.aeroporto.aircraft.ParachuteEntity>of(com.aeroporto.aircraft.ParachuteEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F).clientTrackingRange(10).updateInterval(1).build("parachute"));
    public static final RegistryObject<EntityType<DroneEntity>> DRONE = ENTITY_TYPES.register("drone",
            () -> EntityType.Builder.<DroneEntity>of(DroneEntity::new, MobCategory.MISC).sized(2.2F, 0.9F)
                    .clientTrackingRange(10).updateInterval(1).build("drone"));

    private static final List<RegistryObject<? extends Item>> TAB_ITEMS = new ArrayList<>();
    public static final RegistryObject<Item> JERRYCAN = item("jerrycan", () -> new Item(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<AvgasItem> AVGAS = item("avgas",
            () -> new AvgasItem(new Item.Properties().stacksTo(16).craftRemainder(JERRYCAN.get())));
    public static final RegistryObject<Item> AIRCRAFT_ENGINE = item("aircraft_engine", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> PROPELLER = item("propeller", () -> new Item(new Item.Properties()));
    public static final RegistryObject<AircraftItem> PLANE_ITEM = item("plane",
            () -> new AircraftItem(PLANE, "plane", new Item.Properties().stacksTo(1)));
    public static final RegistryObject<AircraftItem> HELICOPTER_ITEM = item("helicopter",
            () -> new AircraftItem(HELICOPTER, "helicopter", new Item.Properties().stacksTo(1)));
    public static final RegistryObject<AircraftItem> DRONE_ITEM = item("drone",
            () -> new AircraftItem(DRONE, "drone", new Item.Properties().stacksTo(1)));

    public static final RegistryObject<BlueprintItem> BLUEPRINT_HANGAR = item("blueprint_hangar",
            () -> new BlueprintItem(Blueprint.HANGAR, new Item.Properties().stacksTo(16)));
    public static final RegistryObject<BlueprintItem> BLUEPRINT_SMALL_HANGAR = item("blueprint_small_hangar",
            () -> new BlueprintItem(Blueprint.SMALL_HANGAR, new Item.Properties().stacksTo(16)));
    public static final RegistryObject<BlueprintItem> BLUEPRINT_HELIPAD = item("blueprint_helipad",
            () -> new BlueprintItem(Blueprint.HELIPAD, new Item.Properties().stacksTo(16)));

    public static final RegistryObject<CreativeModeTab> TAB = CREATIVE_TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.aeroporto"))
            .icon(() -> new ItemStack(WINDSOCK.get()))
            .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
            .displayItems((params, output) -> {
                TAB_ITEMS.forEach(i -> output.accept(i.get()));
                TAB_ORDER.forEach(b -> output.accept(b.get()));
            })
            .build());

    public Aeroporto(FMLJavaModLoadingContext context) {
        IEventBus bus = context.getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        ENTITY_TYPES.register(bus);
        MENUS.register(bus);
        SOUNDS.register(bus);
        AeroNetwork.register();
        CREATIVE_TABS.register(bus);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            // Cedo, para o Oculus já ler o shaderpack com as luzes do mod; de novo no client setup para pegar
            // uma pasta que o Euphoria Patcher tenha acabado de criar nesta mesma abertura.
            ShaderPackCompat.run();
            bus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(ShaderPackCompat::run));
        }
    }

    private static <B extends Block> RegistryObject<B> block(String name, Supplier<B> factory) {
        RegistryObject<B> reg = BLOCKS.register(name, factory);
        ITEMS.register(name, () -> new BlockItem(reg.get(), new Item.Properties()));
        TAB_ORDER.add(reg);
        return reg;
    }

    @SuppressWarnings("removal")
    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(MODID, name)));
    }

    private static <I extends Item> RegistryObject<I> item(String name, Supplier<I> factory) {
        RegistryObject<I> reg = ITEMS.register(name, factory);
        TAB_ITEMS.add(reg);
        return reg;
    }

    private static BlockBehaviour.Properties asphalt() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASEDRUM)
                .strength(1.5F, 6.0F).sound(SoundType.STONE);
    }

    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0F, 6.0F).sound(SoundType.METAL);
    }

    private static BlockBehaviour.Properties floor(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).instrument(NoteBlockInstrument.BASEDRUM)
                .strength(1.8F, 6.0F).sound(SoundType.STONE);
    }

    private static BlockBehaviour.Properties light(int level) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(0.8F).sound(SoundType.LANTERN)
                .noOcclusion().lightLevel(s -> LightBlock.emission(s, level));
    }
}
