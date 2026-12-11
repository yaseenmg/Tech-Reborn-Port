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

package techreborn.init;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.item.ItemConvertible;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.LootPool;
import net.minecraft.loot.context.LootContext;
import net.minecraft.util.Identifier;
import net.minecraft.item.Items;
import net.minecraft.loot.entry.ItemEntry;
import net.minecraft.loot.entry.LootPoolEntry;
import net.minecraft.loot.function.SetCountLootFunction;
import net.minecraft.loot.function.SetDamageLootFunction;
import net.minecraft.loot.provider.number.UniformLootNumberProvider;
import net.minecraftforge.eventbus.api.IEventBus;
import techreborn.config.TechRebornConfig;
import techreborn.forge.loot.TechRebornLootModifier;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import com.mojang.serialization.Codec;
import techreborn.init.TRContent.Ingots;
import techreborn.init.TRContent.Parts;

public class ModLoot {

	private static LootPool poolBasic;
	private static LootPool poolAdvanced;
	private static LootPool poolIndustrial;
	private static LootPool poolTrailRuins;
	private static LootPool poolCatGift;
	private static LootPool poolFishingJunk;

	private static final DeferredRegister<Codec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
		DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, "techreborn");
	private static final RegistryObject<Codec<TechRebornLootModifier>> TECH_REBORN_LOOT =
		LOOT_MODIFIERS.register("techreborn_loot", () -> TechRebornLootModifier.CODEC);

	public static void init() {
		LootPoolEntry.Builder<?> copperIngot = makeEntry(Items.COPPER_INGOT);
		LootPoolEntry.Builder<?> tinIngot = makeEntry(Ingots.TIN);
		LootPoolEntry.Builder<?> leadIngot = makeEntry(Ingots.LEAD);
		LootPoolEntry.Builder<?> silverIngot = makeEntry(Ingots.SILVER);
		LootPoolEntry.Builder<?> refinedIronIngot = makeEntry(Ingots.REFINED_IRON);
		LootPoolEntry.Builder<?> advancedAlloyIngot = makeEntry(Ingots.ADVANCED_ALLOY);
		LootPoolEntry.Builder<?> basicFrame = makeEntry(TRContent.MachineBlocks.BASIC.frame.asItem());
		LootPoolEntry.Builder<?> basicCircuit = makeEntry(Parts.ELECTRONIC_CIRCUIT);
		LootPoolEntry.Builder<?> rubberSapling = makeEntry(TRContent.RUBBER_SAPLING, 25);

		poolBasic = LootPool.builder().with(copperIngot).with(tinIngot)
			.with(leadIngot).with(silverIngot).with(refinedIronIngot).with(advancedAlloyIngot)
			.with(basicFrame).with(basicCircuit).with(rubberSapling)
			.rolls(UniformLootNumberProvider.create(1.0f, 2.0f)).build();

		LootPoolEntry.Builder<?> aluminumIngot = makeEntry(Ingots.ALUMINUM);
		LootPoolEntry.Builder<?> electrumIngot = makeEntry(Ingots.ELECTRUM);
		LootPoolEntry.Builder<?> invarIngot = makeEntry(Ingots.INVAR);
		LootPoolEntry.Builder<?> nickelIngot = makeEntry(Ingots.NICKEL);
		LootPoolEntry.Builder<?> steelIngot = makeEntry(Ingots.STEEL);
		LootPoolEntry.Builder<?> zincIngot = makeEntry(Ingots.ZINC);
		LootPoolEntry.Builder<?> advancedFrame = makeEntry(TRContent.MachineBlocks.ADVANCED.frame.asItem());
		LootPoolEntry.Builder<?> advancedCircuit = makeEntry(Parts.ADVANCED_CIRCUIT);
		LootPoolEntry.Builder<?> dataStorageChip = makeEntry(Parts.DATA_STORAGE_CHIP);

		poolAdvanced = LootPool.builder().with(aluminumIngot).with(electrumIngot)
			.with(invarIngot).with(nickelIngot).with(steelIngot).with(zincIngot)
			.with(advancedFrame).with(advancedCircuit).with(dataStorageChip)
			.rolls(UniformLootNumberProvider.create(1.0f, 3.0f)).build();

		LootPoolEntry.Builder<?> chromeIngot = makeEntry(Ingots.CHROME);
		LootPoolEntry.Builder<?> iridiumIngot = makeEntry(Ingots.IRIDIUM);
		LootPoolEntry.Builder<?> platinumIngot = makeEntry(Ingots.PLATINUM);
		LootPoolEntry.Builder<?> titaniumIngot = makeEntry(Ingots.TITANIUM);
		LootPoolEntry.Builder<?> tungstenIngot = makeEntry(Ingots.TUNGSTEN);
		LootPoolEntry.Builder<?> tungstensteelIngot = makeEntry(Ingots.TUNGSTENSTEEL);
		LootPoolEntry.Builder<?> industrialFrame = makeEntry(TRContent.MachineBlocks.INDUSTRIAL.frame.asItem());
		LootPoolEntry.Builder<?> industrialCircuit = makeEntry(Parts.INDUSTRIAL_CIRCUIT);
		LootPoolEntry.Builder<?> energyFlowChip = makeEntry(Parts.ENERGY_FLOW_CHIP);

		poolIndustrial = LootPool.builder().with(chromeIngot).with(iridiumIngot)
			.with(platinumIngot).with(titaniumIngot).with(tungstenIngot).with(tungstensteelIngot)
			.with(industrialFrame).with(industrialCircuit).with(energyFlowChip)
			.rolls(UniformLootNumberProvider.create(1.0f, 3.0f)).build();

		poolTrailRuins = LootPool.builder().with(ItemEntry.builder(Parts.RUBBER)).build();
		poolCatGift = LootPool.builder().with(ItemEntry.builder(Parts.SCRAP).weight(5)).build();
		LootPoolEntry.Builder<?> rubber = ItemEntry.builder(Parts.RUBBER).weight(10);
		LootPoolEntry.Builder<?> treeTap = ItemEntry.builder(TRContent.TREE_TAP).weight(10)
			.apply(SetDamageLootFunction.builder(UniformLootNumberProvider.create(0.0f, 0.9f)));
		LootPoolEntry.Builder<?> scrap = ItemEntry.builder(Parts.SCRAP).weight(10);
		poolFishingJunk = LootPool.builder().with(rubber).with(treeTap).with(scrap).build();

	}

	/** Attach the modifier serializer before Forge begins registry dispatch. */
	public static void registerForge(IEventBus modBus) {
		LOOT_MODIFIERS.register(modBus);
	}

	/**
	 * Forge Global Loot Modifier replacement for Fabric LootTableEvents.MODIFY.
	 * Pools are generated against the original loot context, preserving each
	 * entry's weights, counts, damage function, and configured roll ranges.
	 */
	public static void addLoot(Identifier tableId, LootContext context, ObjectArrayList<ItemStack> generatedLoot) {
		if (tableId == null) return;
		String id = tableId.toString();
		if (!TechRebornConfig.enableOverworldLoot && !TechRebornConfig.enableNetherLoot
			&& !TechRebornConfig.enableEndLoot && !TechRebornConfig.enableFishingJunkLoot) return;

		if (TechRebornConfig.enableOverworldLoot) {
			switch (id) {
				case "minecraft:chests/abandoned_mineshaft":
				case "minecraft:chests/desert_pyramid":
				case "minecraft:chests/igloo_chest":
				case "minecraft:chests/jungle_temple":
				case "minecraft:chests/simple_dungeon":
				case "minecraft:chests/shipwreck_treasure":
				case "minecraft:chests/underwater_ruin_small":
				case "minecraft:chests/village/village_weaponsmith":
				case "minecraft:chests/village/village_armorer":
				case "minecraft:chests/village/village_toolsmith":
					poolBasic.addGeneratedLoot(generatedLoot::add, context);
					break;
				case "minecraft:chests/stronghold_corridor":
				case "minecraft:chests/stronghold_crossing":
				case "minecraft:chests/stronghold_library":
				case "minecraft:chests/underwater_ruin_big":
				case "minecraft:chests/pillager_outpost":
					poolAdvanced.addGeneratedLoot(generatedLoot::add, context);
					break;
				case "minecraft:chests/woodland_mansion":
				case "minecraft:chests/ancient_city":
					poolIndustrial.addGeneratedLoot(generatedLoot::add, context);
					break;
				case "minecraft:archeology/trail_ruins_common":
					poolTrailRuins.addGeneratedLoot(generatedLoot::add, context);
					break;
				case "minecraft:gameplay/cat_morning_gift":
					poolCatGift.addGeneratedLoot(generatedLoot::add, context);
					break;
			}
		}

		if (TechRebornConfig.enableNetherLoot
			&& (id.equals("minecraft:chests/nether_bridge") || id.equals("minecraft:chests/bastion_bridge")
			|| id.equals("minecraft:chests/bastion_hoglin_stable") || id.equals("minecraft:chests/bastion_treasure")
			|| id.equals("minecraft:chests/bastion_other"))) {
			poolAdvanced.addGeneratedLoot(generatedLoot::add, context);
		}

		if (TechRebornConfig.enableEndLoot && id.equals("minecraft:chests/end_city_treasure")) {
			poolIndustrial.addGeneratedLoot(generatedLoot::add, context);
		}

		if (TechRebornConfig.enableFishingJunkLoot && id.equals("minecraft:gameplay/fishing/junk")) {
			poolFishingJunk.addGeneratedLoot(generatedLoot::add, context);
		}
	}

	/**
	 * Makes loot entry from item provided
	 *
	 * @param item {@link ItemConvertible} Item to include into LootEntry
	 * @return {@link LootPoolEntry} Entry for item provided
	 */
	private static LootPoolEntry.Builder<?> makeEntry(ItemConvertible item) {
		return makeEntry(item, 5);
	}

	/**
	 * Makes loot entry from item provided with weight provided
	 *
	 * @param item   {@link ItemConvertible} Item to include into LootEntry
	 * @param weight {@code int} Weight of that item
	 * @return {@link LootPoolEntry} Entry for item and weight provided
	 */
	private static LootPoolEntry.Builder<?> makeEntry(ItemConvertible item, int weight) {
		return ItemEntry.builder(item).weight(weight)
				.apply(SetCountLootFunction.builder(UniformLootNumberProvider.create(1.0f, 2.0f)));
	}


}
