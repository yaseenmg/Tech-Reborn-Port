/*
 * This file is part of TechReborn, licensed under the MIT License (MIT).
 *
 * Copyright (c) 2022 TechReborn
 */
package techreborn.datagen.mixin;

import net.minecraft.block.Block;
import net.minecraft.data.client.TextureMap;
import net.minecraft.item.Item;
import net.minecraft.util.Identifier;
import reborncore.common.util.IdentifierUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import techreborn.datagen.models.TexturePaths;

/** Supplies TechReborn's non-standard texture paths while Forge datagen runs. */
@Mixin(TextureMap.class)
public abstract class MixinTextureMap {
    @Inject(method = "getId(Lnet/minecraft/item/Item;)Lnet/minecraft/util/Identifier;", at = @At("HEAD"), cancellable = true)
    private static void techreborn$customItemTexture(Item item, CallbackInfoReturnable<Identifier> cir) {
        for (var entry : TexturePaths.blockPaths.entrySet()) {
            if (entry.getKey().asItem() == item) {
                cir.setReturnValue(IdentifierUtil.of("techreborn", "item/" + entry.getValue()));
                return;
            }
        }
        String itemPath = TexturePaths.itemPaths.get(item);
        if (itemPath != null) {
            cir.setReturnValue(IdentifierUtil.of("techreborn", "item/" + itemPath));
        }
    }

    @Inject(method = "getId(Lnet/minecraft/block/Block;)Lnet/minecraft/util/Identifier;", at = @At("HEAD"), cancellable = true)
    private static void techreborn$customBlockTexture(Block block, CallbackInfoReturnable<Identifier> cir) {
        String blockPath = TexturePaths.blockPaths.get(block);
        if (blockPath != null) {
            cir.setReturnValue(IdentifierUtil.of("techreborn", "block/" + blockPath));
        }
    }
}
