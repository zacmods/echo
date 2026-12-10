package com.zacmods.echo.block;

import eu.pb4.polymer.core.api.block.PolymerBlock;
import eu.pb4.polymer.virtualentity.api.BlockWithElementHolder;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Echo Arcade: place it anywhere and right-click it to open the Echo menu,
 * where you pick your sword and an arena. Server-side only: vanilla clients see a lodestone with a floating label.
 */
public final class EchoArcadeBlock extends Block implements PolymerBlock, BlockWithElementHolder {
    /** The vanilla block clients are shown in its place. */
    public static final Block LOOKS_LIKE = Blocks.LODESTONE;

    public EchoArcadeBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockState getPolymerBlockState(BlockState state, @Nullable PacketContext context) {
        return LOOKS_LIKE.defaultBlockState();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        // Holding an item also lands here: the default useItemOn falls through to the empty-hand use
        if (player instanceof ServerPlayer serverPlayer) {
            ArcadeMenu.open(serverPlayer);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable ElementHolder createElementHolder(ServerLevel level, BlockPos pos, BlockState initialBlockState) {
        ElementHolder holder = new ElementHolder();
        TextDisplayElement label = new TextDisplayElement(Component.empty()
                .append(Component.literal("ECHO").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.literal("\nRight-click to play").withStyle(ChatFormatting.GRAY)));
        label.setBillboardMode(Display.BillboardConstraints.CENTER);
        // Holder sits at the block's center; this puts the label just above the top face
        label.setOffset(new Vec3(0.0, 0.95, 0.0));
        holder.addElement(label);
        return holder;
    }
}
