/*
 * This file is part of RebornCore, licensed under the MIT License (MIT).
 *
 * Copyright (c) 2021 TeamReborn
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

package reborncore.common.blocks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import reborncore.forge.api.ToolManager;

import java.util.ArrayList;
import java.util.List;

public class BlockWrenchEventHandler {

	public static List<Block> wrenchableBlocks = new ArrayList<>();


	public static void setup() {
		MinecraftForge.EVENT_BUS.addListener(BlockWrenchEventHandler::onRightClickBlock);
	}


	private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
		if (event.getHand() == Hand.OFF_HAND) {
			// The wrench must be held in the main hand.
			return;
		}

		var player = event.getEntity();
		if (!ToolManager.INSTANCE.canHandleTool(player.getStackInHand(Hand.MAIN_HAND))) {
			return;
		}

		var world = event.getLevel();
		BlockState state = world.getBlockState(event.getPos());
		if (!wrenchableBlocks.contains(state.getBlock())) {
			return;
		}

		ActionResult result = state.onUse(world, player, event.getHand(), event.getHitVec());
		if (result != ActionResult.PASS) {
			event.setCancellationResult(result);
			event.setCanceled(true);
		}
	}
}
