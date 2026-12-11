/*
 * This file is part of RebornCore, licensed under the MIT License (MIT).
 */
package reborncore.client;

import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderHighlightEvent;
import reborncore.common.misc.MultiBlockBreakingTool;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Forge event implementation of RebornCore's multi-block selection outline. */
public class BlockOutlineRenderer {

    public void onBlockOutline(RenderHighlightEvent.Block event) {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player == null) return;

        ItemStack stack = player.getMainHandStack();
        if (stack.isEmpty() || !(stack.getItem() instanceof MultiBlockBreakingTool tool)) return;

        World world = player.getWorld();
        BlockHitResult hit = event.getTarget();
        BlockPos targetPos = hit.getBlockPos();
        Set<BlockPos> positions = tool.getBlocksToBreak(stack, world, targetPos, player);
        List<VoxelShape> shapes = new ArrayList<>();

        for (BlockPos pos : positions) {
            if (pos.equals(targetPos)) continue;
            BlockState state = world.getBlockState(pos);
            shapes.add(state.getOutlineShape(world, pos, ShapeContext.of(player)).offset(
                    pos.getX() - targetPos.getX(),
                    pos.getY() - targetPos.getY(),
                    pos.getZ() - targetPos.getZ()));
        }

        if (shapes.isEmpty()) return;

        VoxelShape shape = world.getBlockState(targetPos).getOutlineShape(world, targetPos, ShapeContext.of(player));
        for (VoxelShape extraShape : shapes) {
            shape = VoxelShapes.union(shape, extraShape);
        }

        Vec3d cameraPosition = event.getCamera().getPos();
        WorldRenderer.drawShapeOutline(
                event.getPoseStack(),
                event.getMultiBufferSource().getBuffer(RenderLayer.getLines()),
                shape,
                targetPos.getX() - cameraPosition.x,
                targetPos.getY() - cameraPosition.y,
                targetPos.getZ() - cameraPosition.z,
                0.0F, 0.0F, 0.0F, 0.4F, true);
    }
}
