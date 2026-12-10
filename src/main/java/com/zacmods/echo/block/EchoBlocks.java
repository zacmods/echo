package com.zacmods.echo.block;

import com.zacmods.echo.Echo;
import eu.pb4.polymer.core.api.item.PolymerBlockItem;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class EchoBlocks {
    public static final Identifier ARCADE_ID = Echo.id("arcade");

    public static final Block ARCADE = Registry.register(BuiltInRegistries.BLOCK, ARCADE_ID,
            new EchoArcadeBlock(BlockBehaviour.Properties.ofFullCopy(EchoArcadeBlock.LOOKS_LIKE)
                    .setId(ResourceKey.create(Registries.BLOCK, ARCADE_ID))));

    public static final Item ARCADE_ITEM = Registry.register(BuiltInRegistries.ITEM, ARCADE_ID,
            new PolymerBlockItem(ARCADE, new Item.Properties()
                    .setId(ResourceKey.create(Registries.ITEM, ARCADE_ID))
                    .component(DataComponents.ITEM_NAME, Component.literal("Echo Arcade")),
                    EchoArcadeBlock.LOOKS_LIKE.asItem()));

    private EchoBlocks() {
    }

    /** Loads the class so the block and item register during mod init. */
    public static void register() {
    }
}
