/*
 * This file is part of TechReborn, licensed under the MIT License (MIT).
 */
package techreborn.forge.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.feature.PlacedFeature;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.common.world.ModifiableBiomeInfo;
import techreborn.config.TechRebornConfig;
import techreborn.world.TROreFeatureConfig;
import techreborn.world.WorldGenerator;

import java.util.List;
import java.util.Optional;

/**
 * Forge-native replacement for Fabric BiomeModifications.
 *
 * <p>Placed features are decoded as real registry references from the
 * datapack registry. This is important: a RegistryKey's Identifier is not a
 * RegistryEntry and must never be wrapped in RegistryEntry.of().
 */
public final class TechRebornBiomeModifier implements BiomeModifier {
    private final List<RegistryEntry<PlacedFeature>> oreFeatures;
    private final RegistryEntry<PlacedFeature> rubberTreePatch;
    private final RegistryEntry<PlacedFeature> oilLake;

    public static final Codec<TechRebornBiomeModifier> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            PlacedFeature.REGISTRY_CODEC.listOf().fieldOf("ore_features").forGetter(modifier -> modifier.oreFeatures),
            PlacedFeature.REGISTRY_CODEC.fieldOf("rubber_tree_patch").forGetter(modifier -> modifier.rubberTreePatch),
            PlacedFeature.REGISTRY_CODEC.fieldOf("oil_lake").forGetter(modifier -> modifier.oilLake)
    ).apply(instance, TechRebornBiomeModifier::new));

    private TechRebornBiomeModifier(List<RegistryEntry<PlacedFeature>> oreFeatures,
                                    RegistryEntry<PlacedFeature> rubberTreePatch,
                                    RegistryEntry<PlacedFeature> oilLake) {
        this.oreFeatures = List.copyOf(oreFeatures);
        this.rubberTreePatch = rubberTreePatch;
        this.oilLake = oilLake;
    }

    @Override
    public Codec<? extends BiomeModifier> codec() {
        return CODEC;
    }

    @Override
    public void modify(RegistryEntry<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (phase != Phase.ADD) {
            return;
        }

        if (TechRebornConfig.enableOreGeneration) {
            for (RegistryEntry<PlacedFeature> placedFeature : oreFeatures) {
                Optional<RegistryKey<PlacedFeature>> key = placedFeature.getKey();
                if (key.isEmpty()) {
                    continue;
                }

                Identifier featureId = key.get().getValue();
                for (TROreFeatureConfig oreConfig : WorldGenerator.ORE_FEATURES) {
                    if (oreConfig.placedFeature().getValue().equals(featureId)
                            && oreConfig.ore().distribution.isGenerating()
                            && oreConfig.ore().distribution.dimension.matches(biome)) {
                        builder.getGenerationSettings().addFeature(
                                GenerationStep.Feature.UNDERGROUND_ORES.ordinal(), placedFeature);
                        break;
                    }
                }
            }
        }

        // Match the original Fabric selector: forest OR taiga OR the swamp biome.
        if (TechRebornConfig.enableRubberTreeGeneration
                && (biome.isIn(net.minecraft.registry.tag.BiomeTags.IS_FOREST)
                || biome.isIn(net.minecraft.registry.tag.BiomeTags.IS_TAIGA)
                || biome.matchesKey(BiomeKeys.SWAMP))) {
            builder.getGenerationSettings().addFeature(
                    GenerationStep.Feature.VEGETAL_DECORATION.ordinal(), rubberTreePatch);
        }

        if (TechRebornConfig.enableOilLakeGeneration
                && biome.isIn(net.minecraft.registry.tag.BiomeTags.IS_OVERWORLD)) {
            builder.getGenerationSettings().addFeature(
                    GenerationStep.Feature.LAKES.ordinal(), oilLake);
        }
    }
}
