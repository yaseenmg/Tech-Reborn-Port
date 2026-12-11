/*
 * This file is part of TechReborn, licensed under the MIT License (MIT).
 *
 * Copyright (c) 2020 TechReborn
 */
package techreborn.datagen.models;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import techreborn.init.TRContent;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Shared custom texture path table used by the upstream model providers and the
 * data-generation TextureMap mixin. Kept in Java/main so the client mixin does
 * not depend on the Groovy runtime or a development-only source set.
 */
public final class TexturePaths {
    public static final Map<Block, String> blockPaths = new LinkedHashMap<>();
    public static final Map<Item, String> itemPaths = new LinkedHashMap<>();

    static {
        blockPaths.put(TRContent.RUBBER_DOOR, "misc/rubber_door");

        for (var ore : TRContent.Ores.values()) {
            String path = ore.name().toLowerCase(Locale.ROOT) + "_ore";
            blockPaths.put(ore.block, (ore.isDeepslate() ? "ore/deepslate/" : "ore/") + path);
        }

        for (var storage : TRContent.StorageBlocks.values()) {
            blockPaths.put(storage.getBlock(), "storage/" + storage.name().toLowerCase(Locale.ROOT) + "_storage_block");
        }

        for (var dust : TRContent.Dusts.values()) {
            itemPaths.put(dust.asItem(), "dust/" + dust.name().toLowerCase(Locale.ROOT) + "_dust");
        }
        for (var dust : TRContent.SmallDusts.values()) {
            itemPaths.put(dust.asItem(), "smalldust/" + dust.name().toLowerCase(Locale.ROOT) + "_small_dust");
        }
        for (var ingot : TRContent.Ingots.values()) {
            itemPaths.put(ingot.asItem(), "ingot/" + ingot.name().toLowerCase(Locale.ROOT) + "_ingot");
        }
        for (var plate : TRContent.Plates.values()) {
            itemPaths.put(plate.asItem(), "plate/" + plate.name().toLowerCase(Locale.ROOT) + "_plate");
        }
        for (var nugget : TRContent.Nuggets.values()) {
            itemPaths.put(nugget.asItem(), "nugget/" + nugget.name().toLowerCase(Locale.ROOT) + "_nugget");
        }
    }

    private TexturePaths() {
    }
}
