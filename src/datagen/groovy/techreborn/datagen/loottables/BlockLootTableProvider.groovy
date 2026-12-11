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

package techreborn.datagen.loottables

import net.minecraft.data.DataOutput
import net.minecraft.block.Block
import net.minecraft.data.server.loottable.BlockLootTableGenerator
import net.minecraft.data.server.loottable.LootTableProvider
import net.minecraft.loot.context.LootContextTypes
import net.minecraft.item.Item
import net.minecraft.registry.Registries
import net.minecraft.resource.featuretoggle.FeatureFlags
import net.minecraft.util.Identifier
import techreborn.init.TRContent
import techreborn.TechReborn

import java.util.Collections
import java.util.IdentityHashMap
import java.util.List
import java.util.Set

class BlockLootTableProvider extends LootTableProvider {
    BlockLootTableProvider(DataOutput output) {
        super(output, Collections.<Identifier>emptySet(), List.of(
            new LootTableProvider.LootTypeGenerator(TRBlockLootTableGenerator::new, LootContextTypes.BLOCK)
        ))
    }
}

class TRBlockLootTableGenerator extends BlockLootTableGenerator {
    private final Set<Block> strictValidationExcluded = Collections.newSetFromMap(new IdentityHashMap<Block, Boolean>())

    TRBlockLootTableGenerator() {
        super(Collections.<Item>emptySet(), FeatureFlags.DEFAULT_ENABLED_FEATURES)
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return super.getKnownBlocks().findAll { Block block ->
            Identifier blockId = Registries.BLOCK.getId(block)
            blockId != null && TechReborn.MOD_ID.equals(blockId.getNamespace()) && !strictValidationExcluded.contains(block)
        }
    }

    private void excludeFromStrictValidation(Block block) {
        strictValidationExcluded.add(block)
    }

    @Override
    protected void generate() {
        TRContent.StorageBlocks.values().each {
            addDrop(it.block)
            addDrop(it.slabBlock)
            addDrop(it.stairsBlock)
            addDrop(it.wallBlock)
        }
        TRContent.Cables.values().each { addDrop(it.block) }
        TRContent.Machine.values().each { addDrop(it.block) }
        TRContent.SolarPanels.values().each { addDrop(it.block) }
        TRContent.StorageUnit.values().each { addDrop(it.block) }
        TRContent.TankUnit.values().each { addDrop(it.block) }
        TRContent.MachineBlocks.values().each {
            addDrop(it.frame)
            addDrop(it.casing)
        }
        addDrop(TRContent.RUBBER_BUTTON)
        addDrop(TRContent.RUBBER_DOOR, doorDrops(TRContent.RUBBER_DOOR))
        addDrop(TRContent.RUBBER_FENCE)
        addDrop(TRContent.RUBBER_FENCE_GATE)
        addDrop(TRContent.RUBBER_LOG)
        addDrop(TRContent.RUBBER_LOG_STRIPPED)
        addDrop(TRContent.RUBBER_PLANKS)
        addDrop(TRContent.RUBBER_PRESSURE_PLATE)
        addDrop(TRContent.RUBBER_SAPLING)
        addDrop(TRContent.RUBBER_SLAB)
        addDrop(TRContent.RUBBER_STAIR)
        addDrop(TRContent.RUBBER_TRAPDOOR)
        addDrop(TRContent.RUBBER_WOOD)
        addDrop(TRContent.RUBBER_LOG_STRIPPED)
        addDrop(TRContent.RUBBER_LEAVES, leavesDrops(
            TRContent.RUBBER_LEAVES,
            TRContent.RUBBER_SAPLING,
            [0.05F, 0.0625F, 0.083333336F, 0.1F] as float[]
        ))
        addPottedPlantDrops(TRContent.POTTED_RUBBER_SAPLING)
        addDrop(TRContent.NUKE)
        addDrop(TRContent.REFINED_IRON_FENCE)
        addDrop(TRContent.REINFORCED_GLASS)
        addOreDrop(TRContent.Ores.BAUXITE)
        addOreDrop(TRContent.Ores.GALENA)
        addOreDrop(TRContent.Ores.SHELDONITE)

        for (Block block : Registries.BLOCK) {
            Identifier blockId = Registries.BLOCK.getId(block)
            if (blockId == null || !TechReborn.MOD_ID.equals(blockId.getNamespace())) continue

            Identifier lootTableId = new Identifier(blockId.getNamespace(), "blocks/${blockId.getPath()}")
            if (lootTables.containsKey(lootTableId)) continue

            if (hasStaticLootTable(blockId) || !Item.BLOCK_ITEMS.containsKey(block)) {
                excludeFromStrictValidation(block)
                continue
            }

            // Any registered TechReborn BlockItem not covered by a specialized or static table
            // uses the normal self-drop behavior instead of being left without a loot table.
            addDrop(block)
        }
    }

    private boolean hasStaticLootTable(Identifier blockId) {
        String resourcePath = "/data/${blockId.getNamespace()}/loot_tables/blocks/${blockId.getPath()}.json"
        return TRBlockLootTableGenerator.class.getResource(resourcePath) != null
    }

    private void addOreDrop(TRContent.Ores ore) {
        addDrop(ore.block)
        def deepslate = ore.getDeepslate()
        if (deepslate != null) addDrop(deepslate.block)
    }
}
