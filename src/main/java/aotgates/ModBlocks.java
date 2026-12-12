package aotgates;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

public final class ModBlocks {
    public static final Block GATE_PANEL = register("gate_panel", new GatePanelBlock(gateProperties()));
    public static final Block GATE_CREST = register("gate_crest", new GatePanelBlock(gateProperties()));
    public static final Block CONTROL_PANEL = register("control_panel", new ControlPanelBlock(
            BlockBehaviour.Properties.of()
                    .strength(5.0f, 1200.0f)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(ControlPanelBlock.LIT) ? 12 : 0)));

    public static final BlockEntityType<ControlPanelBlockEntity> CONTROL_PANEL_BE = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            id("control_panel"),
            BlockEntityType.Builder.of(ControlPanelBlockEntity::new, CONTROL_PANEL).build(null));

    private static BlockBehaviour.Properties gateProperties() {
        return BlockBehaviour.Properties.of()
                .strength(50.0f, 1200.0f)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops()
                .pushReaction(PushReaction.BLOCK);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(AotGates.MOD_ID, path);
    }

    private static Block register(String name, Block block) {
        Registry.register(BuiltInRegistries.BLOCK, id(name), block);
        Registry.register(BuiltInRegistries.ITEM, id(name), new BlockItem(block, new Item.Properties()));
        return block;
    }

    public static void init() {
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.BUILDING_BLOCKS).register(entries -> {
            entries.accept(GATE_PANEL);
            entries.accept(GATE_CREST);
            entries.accept(CONTROL_PANEL);
        });
    }

    private ModBlocks() {}
}
