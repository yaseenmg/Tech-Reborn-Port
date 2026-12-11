/*
 * This file is part of TechReborn, licensed under the MIT License (MIT).
 *
 * Copyright (c) 2022 TechReborn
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

package techreborn.init;

import com.google.common.collect.ImmutableSet;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.SoundEvents;
import net.minecraft.structure.pool.StructurePool;
import net.minecraft.structure.pool.StructurePoolElement;
import net.minecraft.util.Identifier;
import reborncore.common.util.IdentifierUtil;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.village.TradeOffer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.village.WandererTradesEvent;
import net.minecraft.village.VillagerProfession;
import net.minecraft.world.poi.PointOfInterestType;
import net.minecraft.world.poi.PointOfInterestTypes;
import reborncore.common.util.TradeUtils;
import techreborn.TechReborn;
import techreborn.config.TechRebornConfig;

import java.util.LinkedList;
import java.util.List;

public class TRVillager {

	public static final Identifier METALLURGIST_ID = IdentifierUtil.of(TechReborn.MOD_ID, "metallurgist");
	public static final Identifier ELECTRICIAN_ID = IdentifierUtil.of(TechReborn.MOD_ID, "electrician");

	public static final PointOfInterestType METALLURGIST_POI = registerPointOfInterest(
		METALLURGIST_ID, 1, 1, TRContent.Machine.IRON_ALLOY_FURNACE.block
	);
	public static final PointOfInterestType ELECTRICIAN_POI = registerPointOfInterest(
		ELECTRICIAN_ID, 1, 1, TRContent.Machine.SOLID_FUEL_GENERATOR.block
	);

	/**
	 * Forge-safe equivalent of Fabric's PointOfInterestHelper.register.
	 * The Fabric helper calls the vanilla registry directly, which is unsafe
	 * during the Forge mod initialization window because POI registries are
	 * frozen except while their RegisterEvent is being dispatched.
	 */
	private static PointOfInterestType registerPointOfInterest(Identifier id, int ticketCount, int searchDistance, Block... blocks) {
		ImmutableSet.Builder<BlockState> statesBuilder = ImmutableSet.builder();
		for (Block block : blocks) {
			statesBuilder.addAll(block.getStateManager().getStates());
		}
		ImmutableSet<BlockState> states = statesBuilder.build();
		PointOfInterestType pointOfInterestType = new PointOfInterestType(states, ticketCount, searchDistance);
		PointOfInterestType registered = reborncore.forge.ForgeCompatRegistries.register(
			Registries.POINT_OF_INTEREST_TYPE, id, pointOfInterestType
		);
		reborncore.forge.ForgeCompatRegistries.afterRegistryEvent(TechReborn.MOD_ID,
			RegistryKeys.POINT_OF_INTEREST_TYPE, () -> {
				RegistryEntry<PointOfInterestType> entry = Registries.POINT_OF_INTEREST_TYPE.getEntry(registered);
				PointOfInterestTypes.registerStates(entry, states);
			}
		);
		return registered;
	}

	public static final VillagerProfession METALLURGIST_PROFESSION = registerProfession(
		METALLURGIST_ID, SoundEvents.ENTITY_VILLAGER_WORK_TOOLSMITH
	);

	public static final VillagerProfession ELECTRICIAN_PROFESSION = registerProfession(
		ELECTRICIAN_ID, ModSounds.CABLE_SHOCK
	);

	private static VillagerProfession registerProfession(Identifier id, net.minecraft.sound.SoundEvent workSound) {
		RegistryKey<PointOfInterestType> workstation = RegistryKey.of(RegistryKeys.POINT_OF_INTEREST_TYPE, id);
		java.util.function.Predicate<RegistryEntry<PointOfInterestType>> isWorkstation = entry -> entry.matchesKey(workstation);
		return reborncore.forge.ForgeCompatRegistries.register(Registries.VILLAGER_PROFESSION, id,
			new VillagerProfession(id.toString(), isWorkstation, isWorkstation,
				ImmutableSet.of(), ImmutableSet.of(), workSound));
	}

	private TRVillager() {/* No instantiation. */}

	public static void registerVillagerTrades() {
		// metallurgist
		TradeUtils.registerTradesForLevel(METALLURGIST_PROFESSION, TradeUtils.Level.NOVICE, false,
			TradeUtils.createBuy(TRContent.RawMetals.TIN, 1, 6, 12, 2),
			TradeUtils.createBuy(TRContent.RawMetals.LEAD, 1, 4, 12, 2),
			TradeUtils.createSell(TRContent.Parts.RUBBER, 2, 3, 16, 2)
		);
		TradeUtils.registerTradesForLevel(METALLURGIST_PROFESSION, TradeUtils.Level.APPRENTICE, false,
			TradeUtils.createSell(TRContent.Ingots.BRONZE, 2, 1, 12, 10),
			TradeUtils.createSell(TRContent.Ingots.BRASS, 5, 1, 12, 10),
			TradeUtils.createSell(TRContent.Parts.ELECTRONIC_CIRCUIT, 3, 2, 12, 10)
		);
		TradeUtils.registerTradesForLevel(METALLURGIST_PROFESSION, TradeUtils.Level.JOURNEYMAN, false,
			TradeUtils.createSell(TRContent.Ingots.ELECTRUM, 7, 3, 12, 20),
			TradeUtils.createBuy(TRContent.Parts.CARBON_FIBER, 1, 3, 12, 20)
		);
		TradeUtils.registerTradesForLevel(METALLURGIST_PROFESSION, TradeUtils.Level.EXPERT, false,
			TradeUtils.createSell(TRContent.Ingots.ADVANCED_ALLOY, 7, 4, 12, 20),
			TradeUtils.createBuy(TRContent.Ingots.NICKEL, 1, 1, 12, 30)
		);
		TradeUtils.registerTradesForLevel(METALLURGIST_PROFESSION, TradeUtils.Level.MASTER, false,
			TradeUtils.createSell(TRContent.Parts.ADVANCED_CIRCUIT, 7, 3, 12, 30)
		);
		// electrician
		TradeUtils.registerTradesForLevel(ELECTRICIAN_PROFESSION, TradeUtils.Level.NOVICE, false,
			TradeUtils.createBuy(TRContent.Parts.RUBBER, 1, 6, 12, 2),
			TradeUtils.createBuy(Items.COPPER_INGOT, 1, 3, 12, 2),
			TradeUtils.createSell(TRContent.Cables.INSULATED_COPPER, 1, 3, 12, 2)
		);
		TradeUtils.registerTradesForLevel(ELECTRICIAN_PROFESSION, TradeUtils.Level.APPRENTICE, false,
			TradeUtils.createBuy(Items.GOLD_INGOT, 1, 4, 12, 10),
			TradeUtils.createSell(TRContent.Cables.INSULATED_GOLD, 5, 3, 12, 10),
			TradeUtils.createSell(TRContent.Parts.ELECTRONIC_CIRCUIT, 3, 2, 12, 10)
		);
		TradeUtils.registerTradesForLevel(ELECTRICIAN_PROFESSION, TradeUtils.Level.JOURNEYMAN, false,
			TradeUtils.createBuy(TRContent.RED_CELL_BATTERY, 1, 1, 12, 20),
			TradeUtils.createSell(TRContent.Machine.LOW_VOLTAGE_SU, 8, 1, 12, 20),
			TradeUtils.createSell(TRContent.Machine.SOLID_FUEL_GENERATOR, 8, 1, 12, 20)
		);
		TradeUtils.registerTradesForLevel(ELECTRICIAN_PROFESSION, TradeUtils.Level.EXPERT, false,
			TradeUtils.createSell(TRContent.Parts.ADVANCED_CIRCUIT, 7, 3, 12, 20),
			TradeUtils.createBuy(TRContent.Gems.RUBY, 1, 6, 12, 20),
			TradeUtils.createSell(TRContent.Cables.GLASSFIBER, 4, 1, 8, 30)
		);
		TradeUtils.registerTradesForLevel(ELECTRICIAN_PROFESSION, TradeUtils.Level.MASTER, false,
			TradeUtils.createSell(TRContent.Machine.LAMP_LED, 8, 1, 12, 20),
			TradeUtils.createSell(TRContent.LITHIUM_ION_BATTERY, 30, 1, 8, 30)
		);
	}

	public static void registerWanderingTraderTrades() {
		List<TradeOffer> extraCommonTrades = new LinkedList<>();
		List<TradeOffer> extraRareTrades = new LinkedList<>();
		// specify extra trades below here
		extraCommonTrades.add(TradeUtils.createSell(TRContent.RUBBER_SAPLING, 5, 1, 8, 1));
		// registration of the trades, no changes necessary for new trades
		MinecraftForge.EVENT_BUS.addListener((WandererTradesEvent event) -> {
			event.getGenericTrades().addAll(extraCommonTrades.stream().map(TradeUtils::asFactory).toList());
			event.getRareTrades().addAll(extraRareTrades.stream().map(TradeUtils::asFactory).toList());
		});
	}

	public static void registerVillagerHouses() {
		MinecraftForge.EVENT_BUS.addListener(TRVillager::addVillagerHousesToPools);
	}

	private static void addVillagerHousesToPools(ServerAboutToStartEvent event) {
		Registry<StructurePool> pools = event.getServer().getRegistryManager().get(RegistryKeys.TEMPLATE_POOL);
		if (pools == null) {
			TechReborn.LOGGER.warn("Village template-pool registry was unavailable while adding Tech Reborn villager houses");
			return;
		}
		final String[] types = new String[] {"desert", "plains", "savanna", "snowy", "taiga"};
		for (String type : types) {
			Identifier poolId = IdentifierUtil.of("minecraft", "village/" + type + "/houses");
			StructurePool pool = pools.get(poolId);
			if (pool == null) {
				TechReborn.LOGGER.warn("Missing vanilla village house pool {}", poolId);
				continue;
			}
			if (TechRebornConfig.enableMetallurgistGeneration) {
				pool.elements.add(StructurePoolElement.ofSingle(TechReborn.MOD_ID + ":village/" + type + "/houses/" + type + "_metallurgist").apply(StructurePool.Projection.RIGID));
			}
			if (TechRebornConfig.enableElectricianGeneration) {
				pool.elements.add(StructurePoolElement.ofSingle(TechReborn.MOD_ID + ":village/" + type + "/houses/" + type + "_electrician").apply(StructurePool.Projection.RIGID));
			}
		}
	}
}
