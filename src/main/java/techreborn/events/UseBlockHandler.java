/*
 * This file is part of TechReborn, licensed under the MIT License (MIT).
 *
 * Copyright (c) 2020 TechReborn
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package techreborn.events;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.PillarBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import techreborn.init.TRContent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

public final class UseBlockHandler {

	public static void init() {
		MinecraftForge.EVENT_BUS.addListener(UseBlockHandler::onRightClickBlock);
	}

	private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
		PlayerEntity playerEntity = event.getEntity();
		World world = event.getLevel();
		Hand hand = event.getHand();
		ItemStack stack = playerEntity.getStackInHand(hand);

		if (stack.getItem() instanceof AxeItem) {
			BlockPos pos = event.getPos();
			BlockState hitState = world.getBlockState(pos);
			Block hitBlock = hitState.getBlock();

			Block strippedBlock = null;
			if (hitBlock == TRContent.RUBBER_LOG) {
				strippedBlock = TRContent.RUBBER_LOG_STRIPPED;
			} else if (hitBlock == TRContent.RUBBER_WOOD) {
				strippedBlock = TRContent.STRIPPED_RUBBER_WOOD;
			}

			if (strippedBlock != null) {
				// Play stripping sound
				world.playSound(playerEntity, pos, SoundEvents.ITEM_AXE_STRIP, SoundCategory.BLOCKS, 1.0F, 1.0F);
				if (world.isClient) {
					event.setCancellationResult(ActionResult.SUCCESS);
					event.setCanceled(true);
					return;
				}

				world.setBlockState(pos, strippedBlock.getDefaultState().with(PillarBlock.AXIS, hitState.get(PillarBlock.AXIS)), 11);

				// Damage axe
				stack.damage(1, playerEntity, playerX ->
						playerX.sendToolBreakStatus(hand)
				);
				event.setCancellationResult(ActionResult.SUCCESS);
				event.setCanceled(true);
				return;
			}
		}

	}
}
