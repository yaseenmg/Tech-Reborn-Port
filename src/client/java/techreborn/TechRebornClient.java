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

package techreborn;

import net.minecraft.client.item.ClampedModelPredicateProvider;
import net.minecraft.client.item.ModelPredicateProviderRegistry;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import reborncore.common.util.IdentifierUtil;
import org.jetbrains.annotations.Nullable;
import reborncore.client.ClientJumpEvent;
import reborncore.client.gui.GuiBase;
import reborncore.client.multiblock.MultiblockRenderer;
import reborncore.common.powerSystem.RcEnergyItem;
import reborncore.common.util.ItemUtils;
import reborncore.forge.api.energy.base.SimpleBatteryItem;
import techreborn.api.generator.GeneratorRecipeHelper;
import techreborn.client.ClientGuiType;
import techreborn.client.ClientboundPacketHandlers;
import techreborn.client.events.ClientJumpHandler;
import techreborn.client.events.StackToolTipHandler;
import techreborn.client.keybindings.KeyBindings;
import techreborn.client.render.entitys.CableCoverRenderer;
import techreborn.client.render.entitys.NukeRenderer;
import techreborn.client.render.entitys.StorageUnitRenderer;
import techreborn.client.render.entitys.TurbineRenderer;
import techreborn.init.ModFluids;
import techreborn.init.TRBlockEntities;
import techreborn.init.TRContent;
import techreborn.items.BatteryItem;
import techreborn.items.DynamicCellItem;
import techreborn.items.FrequencyTransmitterItem;
import techreborn.items.armor.BatpackItem;
import techreborn.items.tool.ChainsawItem;
import techreborn.items.tool.industrial.NanosaberItem;

import java.util.Arrays;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraft.client.MinecraftClient;

public class TechRebornClient {

	/**
	 * Forge deprecates {@code RenderLayers.setRenderLayer} in favour of a {@code "render_type"} entry in each
	 * block model JSON. The calls still work on Forge 1.20.1, so they are kept in this one method (and the
	 * removal warning is suppressed here only) until the models are migrated and checked in game.
	 */
	@SuppressWarnings("removal")
	private static void registerRenderLayers() {
		Arrays.stream(TRContent.Cables.values()).forEach(cable -> RenderLayers.setRenderLayer(cable.block, RenderLayer.getCutout()));

		RenderLayers.setRenderLayer(TRContent.Machine.LAMP_INCANDESCENT.block, RenderLayer.getCutout());
		RenderLayers.setRenderLayer(TRContent.Machine.LAMP_LED.block, RenderLayer.getCutout());
		RenderLayers.setRenderLayer(TRContent.Machine.ALARM.block, RenderLayer.getCutout());
		RenderLayers.setRenderLayer(TRContent.RUBBER_SAPLING, RenderLayer.getCutout());
		RenderLayers.setRenderLayer(TRContent.REINFORCED_GLASS, RenderLayer.getCutout());
		RenderLayers.setRenderLayer(TRContent.Machine.RESIN_BASIN.block, RenderLayer.getCutout());
		RenderLayers.setRenderLayer(TRContent.POTTED_RUBBER_SAPLING, RenderLayer.getCutout());
		RenderLayers.setRenderLayer(TRContent.Machine.FISHING_STATION.block, RenderLayer.getCutout());

		RenderLayers.setRenderLayer(TRContent.RUBBER_LEAVES, RenderLayer.getCutoutMipped());

		for (ModFluids fluid : ModFluids.values()) {
			RenderLayers.setRenderLayer(fluid.getFluid(), RenderLayer.getTranslucent());
			RenderLayers.setRenderLayer(fluid.getFlowingFluid(), RenderLayer.getTranslucent());
		}
	}

	public void onInitializeClient() {
		MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
			if (event.phase != TickEvent.Phase.END) return;
			while (KeyBindings.suitNightVision.wasPressed()) {
				KeyBindings.handleSuitNVToggle();
			}
			while (KeyBindings.quantumSuitSprint.wasPressed()) {
				KeyBindings.handleQuantumSuitSprintToggle();
			}
		});

		StackToolTipHandler.setup();
		ClientboundPacketHandlers.init();

		GuiBase.wrenchStack = new ItemStack(TRContent.WRENCH);
		GuiBase.fluidCellProvider = DynamicCellItem::getCellWithFluid;

		registerRenderLayers();


		registerPredicateProvider(
				BatpackItem.class,
				IdentifierUtil.of("techreborn:empty"),
				(item, stack, world, entity, seed) -> {
					if (!stack.isEmpty() && SimpleBatteryItem.getStoredEnergyUnchecked(stack) == 0) {
						return 1.0F;
					}
					return 0.0F;
				}
		);

		registerPredicateProvider(
				BatteryItem.class,
				IdentifierUtil.of("techreborn:empty"),
				(item, stack, world, entity, seed) -> {
					if (!stack.isEmpty() && SimpleBatteryItem.getStoredEnergyUnchecked(stack) == 0) {
						return 1.0F;
					}
					return 0.0F;
				}
		);

		registerPredicateProvider(
				FrequencyTransmitterItem.class,
				IdentifierUtil.of("techreborn:coords"),
				(item, stack, world, entity, seed) -> {
					if (!stack.isEmpty() && stack.hasNbt() && stack.getOrCreateNbt().contains("x")
							&& stack.getOrCreateNbt().contains("y") && stack.getOrCreateNbt().contains("z")
							&& stack.getOrCreateNbt().contains("dim")) {
						return 1.0F;
					}
					return 0.0F;
				}
		);

		registerPredicateProvider(
				ChainsawItem.class,
				IdentifierUtil.of("techreborn:animated"),
				(item, stack, world, entity, seed) -> {
					if (!stack.isEmpty() && SimpleBatteryItem.getStoredEnergyUnchecked(stack) >= item.getCost() && entity != null && entity.getMainHandStack().equals(stack)) {
						return 1.0F;
					}
					return 0.0F;
				}
		);

		registerPredicateProvider(
				NanosaberItem.class,
				IdentifierUtil.of("techreborn:active"),
				(item, stack, world, entity, seed) -> {
					if (ItemUtils.isActive(stack)) {
						RcEnergyItem energyItem = (RcEnergyItem) stack.getItem();
						if (energyItem.getEnergyCapacity() - energyItem.getStoredEnergy(stack) >= 0.9 * item.getEnergyCapacity()) {
							return 0.5F;
						}
						return 1.0F;
					}
					return 0.0F;
				}
		);

		ClientGuiType.validate();

		ClientJumpEvent.EVENT.register(new ClientJumpHandler());

		// Compat recipe viewer
		MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn event) -> {
			MinecraftClient client = MinecraftClient.getInstance();
			if (client.world != null) {
				GeneratorRecipeHelper.updateRecipeManager(client.world.getRecipeManager());
			}
		});
	}

	private static <T extends Item> void registerPredicateProvider(Class<T> itemClass, Identifier identifier, ItemModelPredicateProvider<T> modelPredicateProvider) {
		Registries.ITEM.stream()
				.filter(itemClass::isInstance)
				.forEach(item -> ModelPredicateProviderRegistry.register(item, identifier, modelPredicateProvider));
	}

	//Need the item instance in a few places, this makes it easier
	private interface ItemModelPredicateProvider<T extends Item> extends ClampedModelPredicateProvider {

		float call(T item, ItemStack stack, @Nullable ClientWorld world, @Nullable LivingEntity entity, int seed);

		@Override
		default float unclampedCall(ItemStack stack, @Nullable ClientWorld world, @Nullable LivingEntity entity, int seed) {
			return call((T) stack.getItem(), stack, world, entity, seed);
		}

	}

}
