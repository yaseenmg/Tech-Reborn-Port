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

package techreborn.datagen.models

import net.minecraft.data.DataOutput
import net.minecraft.registry.Registries
import net.minecraft.util.Identifier
import net.minecraftforge.client.model.generators.BlockStateProvider
import net.minecraftforge.client.model.generators.ItemModelProvider
import net.minecraftforge.common.data.ExistingFileHelper
import techreborn.init.TRContent

class TRBlockStateProvider extends BlockStateProvider {
    TRBlockStateProvider(DataOutput output, ExistingFileHelper helper) {
        super(output, "techreborn", helper)
    }

    @Override
    protected void registerStatesAndModels() {
        doorBlock(TRContent.RUBBER_DOOR,
            modLoc("block/rubber_door_bottom"),
            modLoc("block/rubber_door_top"))

        TRContent.Ores.values().each { ore ->
            String name = Registries.BLOCK.getId(ore.block).path
            String texturePath = name.startsWith("deepslate_") ? "block/ore/deepslate/${name}" : "block/ore/${name}"
            simpleBlockWithItem(ore.block, models().cubeAll(name, modLoc(texturePath)))
        }

        TRContent.StorageBlocks.values().each { storage ->
            String name = Registries.BLOCK.getId(storage.block).path
            def texture = modLoc("block/storage/${name}")
            simpleBlockWithItem(storage.block, models().cubeAll(name, texture))

            String stairsName = Registries.BLOCK.getId(storage.stairsBlock).path
            stairsBlock(storage.stairsBlock, texture)
            itemModels().withExistingParent(stairsName, modLoc("block/${stairsName}"))

            String slabName = Registries.BLOCK.getId(storage.slabBlock).path
            slabBlock(storage.slabBlock, modLoc("block/${name}"), texture)
            itemModels().withExistingParent(slabName, modLoc("block/${slabName}"))

            String wallName = Registries.BLOCK.getId(storage.wallBlock).path
            wallBlock(storage.wallBlock, texture)
            itemModels().wallInventory(wallName, texture)
        }
    }
}

class TRItemModelProvider extends ItemModelProvider {
    TRItemModelProvider(DataOutput output, ExistingFileHelper helper) {
        super(output, "techreborn", helper)
    }

    @Override
    protected void registerModels() {
        TRContent.Dusts.values().each { generated(it.asItem(), "dust") }
        TRContent.SmallDusts.values().each { generated(it.asItem(), "smalldust") }
        TRContent.Ingots.values().each { generated(it.asItem(), "ingot") }
        TRContent.Plates.values().each { generated(it.asItem(), "plate") }
        TRContent.Nuggets.values().each { generated(it.asItem(), "nugget") }
        singleTexture("rubber_door", mcLoc("item/generated"), "layer0", modLoc("item/misc/rubber_door"))
    }

    private void generated(net.minecraft.item.Item item, String textureFolder) {
        String path = Registries.ITEM.getId(item).path
        singleTexture(path, mcLoc("item/generated"), "layer0", modLoc("item/${textureFolder}/${path}"))
    }
}
