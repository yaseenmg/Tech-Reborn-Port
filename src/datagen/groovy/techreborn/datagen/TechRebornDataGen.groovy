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

package techreborn.datagen

import groovy.transform.CompileStatic
import net.minecraft.data.DataOutput
import net.minecraft.data.DataGenerator
import net.minecraft.data.DataProvider
import net.minecraft.registry.RegistryBuilder
import net.minecraft.registry.RegistryKeys
import net.minecraft.registry.RegistryWrapper
import net.minecraft.data.server.advancement.AdvancementProvider
import net.minecraft.data.server.recipe.RecipeProvider
import net.minecraftforge.data.event.GatherDataEvent
import net.minecraftforge.eventbus.api.SubscribeEvent
import net.minecraftforge.fml.common.Mod
import net.minecraftforge.common.data.DatapackBuiltinEntriesProvider
import techreborn.TechReborn
import techreborn.datagen.advancement.TRAdvancementProvider
import techreborn.datagen.loottables.BlockLootTableProvider
import techreborn.datagen.models.TRBlockStateProvider
import techreborn.datagen.models.TRItemModelProvider
import techreborn.datagen.recipes.crafting.CraftingRecipesProvider
import techreborn.datagen.recipes.machine.alloy_smelter.AlloySmelterRecipesProvider
import techreborn.datagen.recipes.machine.assembling_machine.AssemblingMachineRecipesProvider
import techreborn.datagen.recipes.machine.blast_furnace.BlastFurnaceRecipesProvider
import techreborn.datagen.recipes.machine.centrifuge.CentrifugeRecipesProvider
import techreborn.datagen.recipes.machine.chemical_reactor.ChemicalReactorRecipesProvider
import techreborn.datagen.recipes.machine.compressor.CompressorRecipesProvider
import techreborn.datagen.recipes.machine.extractor.ExtractorRecipesProvider
import techreborn.datagen.recipes.machine.fluid_generator.FluidGeneratorRecipeProvider
import techreborn.datagen.recipes.machine.grinder.GrinderRecipesProvider
import techreborn.datagen.recipes.machine.implosion_compressor.ImplosionCompressorRecipesProvider
import techreborn.datagen.recipes.machine.industrial_grinder.IndustrialGrinderRecipesProvider
import techreborn.datagen.recipes.machine.industrial_sawmill.IndustrialSawmillRecipesProvider
import techreborn.datagen.recipes.smelting.SmeltingRecipesProvider
import techreborn.datagen.tags.TRBlockTagProvider
import techreborn.datagen.tags.TRItemTagProvider
import techreborn.datagen.tags.TRPointOfInterestTagProvider
import techreborn.datagen.dynamic.TRDynamicContent

import java.util.List
import java.util.Set

@Mod.EventBusSubscriber(modid = TechReborn.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
class TechRebornDataGen {

    @SubscribeEvent
    static void onGatherData(GatherDataEvent event) {
        DataGenerator generator = event.generator
        def lookupProvider = event.lookupProvider
        def existingFileHelper = event.existingFileHelper

        // One native datapack keeps provider ordering/dependencies deterministic.
        // createVanillaPack writes straight into <output>/data and <output>/assets. createVanillaSubPack would
        // nest everything under data/minecraft/datapacks/<name>/, a path Minecraft never reads from a mod jar.
        DataGenerator.Pack serverPack = generator.createVanillaPack(event.includeServer())
        def blockTags = serverPack.addProvider({ DataOutput packOutput ->
            new TRBlockTagProvider(packOutput, lookupProvider, existingFileHelper)
        } as DataProvider.Factory<TRBlockTagProvider>)
        serverPack.addProvider({ DataOutput packOutput ->
            new TRItemTagProvider(packOutput, lookupProvider, blockTags.getTagLookupFuture())
        } as DataProvider.Factory<TRItemTagProvider>)
        serverPack.addProvider({ DataOutput packOutput ->
            new TRPointOfInterestTagProvider(packOutput, lookupProvider)
        } as DataProvider.Factory<TRPointOfInterestTagProvider>)

        // Vanilla recipe provider API; all TechReborn serializers and recipes stay intact.
        serverPack.addProvider({ DataOutput packOutput -> new NamedDataProvider(new SmeltingRecipesProvider(packOutput, lookupProvider), "Recipes / SmeltingRecipesProvider") } as DataProvider.Factory<NamedDataProvider>)
        serverPack.addProvider({ DataOutput packOutput -> new NamedDataProvider(new CraftingRecipesProvider(packOutput, lookupProvider), "Recipes / CraftingRecipesProvider") } as DataProvider.Factory<NamedDataProvider>)
        serverPack.addProvider({ DataOutput packOutput -> new NamedDataProvider(new GrinderRecipesProvider(packOutput, lookupProvider), "Recipes / GrinderRecipesProvider") } as DataProvider.Factory<NamedDataProvider>)
        serverPack.addProvider({ DataOutput packOutput -> new NamedDataProvider(new CompressorRecipesProvider(packOutput, lookupProvider), "Recipes / CompressorRecipesProvider") } as DataProvider.Factory<NamedDataProvider>)
        serverPack.addProvider({ DataOutput packOutput -> new NamedDataProvider(new ExtractorRecipesProvider(packOutput, lookupProvider), "Recipes / ExtractorRecipesProvider") } as DataProvider.Factory<NamedDataProvider>)
        serverPack.addProvider({ DataOutput packOutput -> new NamedDataProvider(new ChemicalReactorRecipesProvider(packOutput, lookupProvider), "Recipes / ChemicalReactorRecipesProvider") } as DataProvider.Factory<NamedDataProvider>)
        serverPack.addProvider({ DataOutput packOutput -> new NamedDataProvider(new AssemblingMachineRecipesProvider(packOutput, lookupProvider), "Recipes / AssemblingMachineRecipesProvider") } as DataProvider.Factory<NamedDataProvider>)
        serverPack.addProvider({ DataOutput packOutput -> new NamedDataProvider(new BlastFurnaceRecipesProvider(packOutput, lookupProvider), "Recipes / BlastFurnaceRecipesProvider") } as DataProvider.Factory<NamedDataProvider>)
        serverPack.addProvider({ DataOutput packOutput -> new NamedDataProvider(new CentrifugeRecipesProvider(packOutput, lookupProvider), "Recipes / CentrifugeRecipesProvider") } as DataProvider.Factory<NamedDataProvider>)
        serverPack.addProvider({ DataOutput packOutput -> new NamedDataProvider(new IndustrialGrinderRecipesProvider(packOutput, lookupProvider), "Recipes / IndustrialGrinderRecipesProvider") } as DataProvider.Factory<NamedDataProvider>)
        serverPack.addProvider({ DataOutput packOutput -> new NamedDataProvider(new IndustrialSawmillRecipesProvider(packOutput, lookupProvider), "Recipes / IndustrialSawmillRecipesProvider") } as DataProvider.Factory<NamedDataProvider>)
        serverPack.addProvider({ DataOutput packOutput -> new NamedDataProvider(new ImplosionCompressorRecipesProvider(packOutput, lookupProvider), "Recipes / ImplosionCompressorRecipesProvider") } as DataProvider.Factory<NamedDataProvider>)
        serverPack.addProvider({ DataOutput packOutput -> new NamedDataProvider(new AlloySmelterRecipesProvider(packOutput, lookupProvider), "Recipes / AlloySmelterRecipesProvider") } as DataProvider.Factory<NamedDataProvider>)
        serverPack.addProvider({ DataOutput packOutput -> new NamedDataProvider(new FluidGeneratorRecipeProvider(packOutput, lookupProvider), "Recipes / FluidGeneratorRecipeProvider") } as DataProvider.Factory<NamedDataProvider>)

        serverPack.addProvider({ DataOutput packOutput -> new BlockLootTableProvider(packOutput) } as DataProvider.Factory<BlockLootTableProvider>)
        serverPack.addProvider({ DataOutput packOutput -> new AdvancementProvider(packOutput, lookupProvider, List.of(new TRAdvancementProvider())) } as DataProvider.Factory<AdvancementProvider>)

        RegistryBuilder registryBuilder = createRegistryBuilder()
        serverPack.addProvider({ DataOutput packOutput ->
            new DatapackBuiltinEntriesProvider(packOutput, lookupProvider, registryBuilder, Set.of(TechReborn.MOD_ID))
        } as DataProvider.Factory<DatapackBuiltinEntriesProvider>)

        DataGenerator.Pack clientPack = generator.createVanillaPack(event.includeClient())
        clientPack.addProvider({ DataOutput packOutput -> new TRBlockStateProvider(packOutput, existingFileHelper) } as DataProvider.Factory<TRBlockStateProvider>)
        clientPack.addProvider({ DataOutput packOutput -> new TRItemModelProvider(packOutput, existingFileHelper) } as DataProvider.Factory<TRItemModelProvider>)
    }

    @CompileStatic
    private static RegistryBuilder createRegistryBuilder() {
        RegistryBuilder registryBuilder = new RegistryBuilder()
        registryBuilder.addRegistry(RegistryKeys.DAMAGE_TYPE, TRDynamicContent::damageTypes)
        registryBuilder.addRegistry(RegistryKeys.CONFIGURED_FEATURE, TRDynamicContent::configuredFeatures)
        registryBuilder.addRegistry(RegistryKeys.PLACED_FEATURE, TRDynamicContent::placedFeatures)
        return registryBuilder
    }
}
