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

package techreborn.world;

import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import reborncore.common.util.IdentifierUtil;
import net.minecraft.world.gen.feature.ConfiguredFeature;
import net.minecraft.world.gen.feature.PlacedFeature;
import net.minecraft.world.gen.treedecorator.TreeDecoratorType;
import techreborn.init.TRContent;

import java.util.Arrays;
import java.util.List;

/**
 * Registry keys and source definitions used by the Forge BiomeModifier.
 * Biome injection itself is data-driven through Forge's biome modifier registry.
 */
public final class WorldGenerator {
	// Keep every distribution-backed placed feature in the datapack registry.
	// The Forge BiomeModifier applies the individual enable*OreGeneration
	// settings at runtime; filtering here would make its JSON references
	// disappear when DataGen runs with one of those settings disabled.
	public static final List<TROreFeatureConfig> ORE_FEATURES = Arrays.stream(TRContent.Ores.values())
			.filter(ores -> ores.distribution != null)
			.map(TROreFeatureConfig::of)
			.toList();

	public static final Identifier OIL_LAKE_ID = IdentifierUtil.of("techreborn", "oil_lake");
	public static final RegistryKey<ConfiguredFeature<?, ?>> OIL_LAKE_FEATURE = RegistryKey.of(RegistryKeys.CONFIGURED_FEATURE, OIL_LAKE_ID);
	public static final RegistryKey<PlacedFeature> OIL_LAKE_PLACED_FEATURE = RegistryKey.of(RegistryKeys.PLACED_FEATURE, OIL_LAKE_ID);

	public static final Identifier RUBBER_TREE_ID = IdentifierUtil.of("techreborn", "rubber_tree");
	public static final RegistryKey<ConfiguredFeature<?, ?>> RUBBER_TREE_FEATURE = RegistryKey.of(RegistryKeys.CONFIGURED_FEATURE, RUBBER_TREE_ID);
	public static final RegistryKey<PlacedFeature> RUBBER_TREE_PLACED_FEATURE = RegistryKey.of(RegistryKeys.PLACED_FEATURE, RUBBER_TREE_ID);

	public static final Identifier RUBBER_TREE_PATCH_ID = IdentifierUtil.of("techreborn", "rubber_tree_patch");
	public static final RegistryKey<ConfiguredFeature<?, ?>> RUBBER_TREE_PATCH_FEATURE = RegistryKey.of(RegistryKeys.CONFIGURED_FEATURE, RUBBER_TREE_PATCH_ID);
	public static final RegistryKey<PlacedFeature> RUBBER_TREE_PATCH_PLACED_FEATURE = RegistryKey.of(RegistryKeys.PLACED_FEATURE, RUBBER_TREE_PATCH_ID);

	public static final TreeDecoratorType<RubberTreeSpikeDecorator> RUBBER_TREE_SPIKE =
			reborncore.forge.ForgeCompatRegistries.register(
				net.minecraft.registry.Registries.TREE_DECORATOR_TYPE,
				IdentifierUtil.of("techreborn", "rubber_tree_spike"),
				new TreeDecoratorType<>(RubberTreeSpikeDecorator.CODEC));

	/**
	 * Kept as the initialization touchpoint used by TechReborn. Calling this
	 * method forces the class's tree-decorator type to be registered during the
	 * Forge registry initialization window; biome injection itself is handled
	 * by the registered Forge BiomeModifier codec and its JSON entry.
	 */
	public static void initWorldGen() {
	}

	private WorldGenerator() {
	}
}
