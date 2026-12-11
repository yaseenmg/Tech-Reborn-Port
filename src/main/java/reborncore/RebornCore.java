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

package reborncore;

import reborncore.forge.api.transfer.v1.fluid.FluidStorage;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import reborncore.common.util.IdentifierUtil;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.chunk.WorldChunk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reborncore.forge.api.ToolManager;
import reborncore.forge.api.blockentity.UnloadHandler;
import reborncore.forge.api.items.ArmorRemoveHandler;
import reborncore.common.RebornCoreCommands;
import reborncore.common.RebornCoreConfig;
import reborncore.common.blockentity.MachineBaseBlockEntity;
import reborncore.common.blocks.BlockWrenchEventHandler;
import reborncore.common.chunkloading.ChunkLoaderManager;
import reborncore.common.config.Configuration;
import reborncore.common.misc.ModSounds;
import reborncore.common.misc.RebornCoreTags;
import reborncore.common.multiblock.MultiblockRegistry;
import reborncore.common.multiblock.MultiblockEventHandler;
import reborncore.common.network.ServerBoundPackets;
import reborncore.common.powerSystem.PowerAcceptorBlockEntity;
import reborncore.common.recipes.PaddedShapedRecipe;
import reborncore.common.screen.ServerPlayerEntityScreenHandlerHelper;
import reborncore.common.util.CalenderUtils;
import reborncore.common.util.GenericWrenchHelper;
import reborncore.forge.api.energy.EnergyStorage;

import java.util.Locale;

public class RebornCore {
	public static final String MOD_NAME = "Reborn Core";
	public static final String MOD_ID = "reborncore";

	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Locale locale = Locale.ROOT;

	public void onInitialize() {
		new Configuration(RebornCoreConfig.class, MOD_ID);
		CalenderUtils.loadCalender(); // Done early as some features need this

		ToolManager.INSTANCE.customToolHandlerList.add(new GenericWrenchHelper(IdentifierUtil.of("ic2:wrench"), true));
		ToolManager.INSTANCE.customToolHandlerList.add(new GenericWrenchHelper(IdentifierUtil.of("forestry:wrench"), false));
		ToolManager.INSTANCE.customToolHandlerList.add(new GenericWrenchHelper(IdentifierUtil.of("actuallyadditions:item_laser_wrench"), false));
		ToolManager.INSTANCE.customToolHandlerList.add(new GenericWrenchHelper(IdentifierUtil.of("thermalfoundation:wrench"), false));
		ToolManager.INSTANCE.customToolHandlerList.add(new GenericWrenchHelper(IdentifierUtil.of("charset:wrench"), false));
		ToolManager.INSTANCE.customToolHandlerList.add(new GenericWrenchHelper(IdentifierUtil.of("teslacorelib:wrench"), false));
		ToolManager.INSTANCE.customToolHandlerList.add(new GenericWrenchHelper(IdentifierUtil.of("rftools:smartwrench"), false));
		ToolManager.INSTANCE.customToolHandlerList.add(new GenericWrenchHelper(IdentifierUtil.of("intergrateddynamics:smartwrench"), false));
		ToolManager.INSTANCE.customToolHandlerList.add(new GenericWrenchHelper(IdentifierUtil.of("correlated:weldthrower"), false));
		ToolManager.INSTANCE.customToolHandlerList.add(new GenericWrenchHelper(IdentifierUtil.of("chiselsandbits:wrench_wood"), false));
		ToolManager.INSTANCE.customToolHandlerList.add(new GenericWrenchHelper(IdentifierUtil.of("redstonearsenal:tool.wrench_flux"), false));

		ModSounds.setup();
		BlockWrenchEventHandler.setup();
		MultiblockEventHandler.install();

		/*
		This is a generic multiblock tick handler. If you are using this code on your
		own, you will need to register this with the Forge TickRegistry on both the
		client AND server sides. Note that different types of ticks run on different
		parts of the system. CLIENT ticks only run on the client, at the start/end of
		each game loop. SERVER and WORLD ticks only run on the server. WORLDLOAD
		ticks run only on the server, and only when worlds are loaded.
		 */
		MinecraftForge.EVENT_BUS.addListener((TickEvent.LevelTickEvent event) -> {
			if (event.phase == TickEvent.Phase.START && event.side == LogicalSide.SERVER
				&& event.level instanceof ServerWorld world) {
				MultiblockRegistry.tickStart(world);
			}
		});

		// packets
		ServerBoundPackets.init();

		RebornCoreCommands.setup();

		RebornCoreTags.WATER_EXPLOSION_ITEM.toString();
		PaddedShapedRecipe.PADDED.toString();

		/* register UnloadHandler */
		// Forge lifecycle equivalents for the former Fabric server callbacks.
		MinecraftForge.EVENT_BUS.addListener((ChunkEvent.Unload event) -> {
			if (event.getLevel() instanceof ServerWorld && event.getChunk() instanceof WorldChunk chunk) {
				for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
					if (blockEntity instanceof UnloadHandler unloadHandler) {
						unloadHandler.onUnload();
					}
				}
			}
		});

		MinecraftForge.EVENT_BUS.addListener((LevelEvent.Load event) -> {
			if (event.getLevel() instanceof ServerWorld world) {
				ChunkLoaderManager.get(world).onServerWorldLoad(world);
			}
		});
		MinecraftForge.EVENT_BUS.addListener((TickEvent.LevelTickEvent event) -> {
			if (event.phase == TickEvent.Phase.START && event.side == LogicalSide.SERVER
				&& event.level instanceof ServerWorld world) {
				ChunkLoaderManager.get(world).onServerWorldTick(world);
			}
		});

		MinecraftForge.EVENT_BUS.addListener((LivingEquipmentChangeEvent event) -> {
			if (event.getEntity() instanceof PlayerEntity playerEntity
				&& event.getFrom().getItem() instanceof ArmorRemoveHandler armorRemoveHandler
				&& !ItemStack.areItemsEqual(event.getFrom(), event.getTo())) {
				armorRemoveHandler.onRemoved(playerEntity);
			}
		});

		FluidStorage.SIDED.registerFallback((world, pos, state, be, direction) -> {
			if (be instanceof MachineBaseBlockEntity machineBase) {
				return machineBase.getTank();
			}
			return null;
		});
		EnergyStorage.SIDED.registerFallback((world, pos, state, be, direction) -> {
			if (be instanceof PowerAcceptorBlockEntity powerAcceptor) {
				return powerAcceptor.getSideEnergyStorage(direction);
			}
			return null;
		});

		ServerPlayerEntityScreenHandlerHelper.class.getName();
	}

}
