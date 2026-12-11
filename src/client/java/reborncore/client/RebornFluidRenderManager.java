/*
 * This file is part of RebornCore, licensed under the MIT License (MIT).
 *
 * Copyright (c) 2021 TeamReborn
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

package reborncore.client;

import net.minecraft.client.texture.Sprite;
import net.minecraft.fluid.Fluid;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.SynchronousResourceReloader;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraft.util.Identifier;
import reborncore.common.fluid.FluidSettings;
import reborncore.common.fluid.RebornFluid;
import reborncore.common.fluid.RebornFluidManager;
import reborncore.common.util.TemporaryLazy;

import java.util.HashMap;
import java.util.Map;

public class RebornFluidRenderManager implements SynchronousResourceReloader {

	private static final Map<Fluid, TemporaryLazy<Sprite[]>> spriteMap = new HashMap<>();

	public static void setupClient() {
		RebornFluidManager.getFluidStream().forEach(RebornFluidRenderManager::setupFluidRenderer);
	}

	private static void setupFluidRenderer(RebornFluid fluid) {
		// Done lazy as we want to ensure we get the sprite at the correct time,
		// but also don't want to be making these calls every time its required.
		TemporaryLazy<Sprite[]> sprites = new TemporaryLazy<>(() -> {
			FluidSettings fluidSettings = fluid.getFluidSettings();
			return new Sprite[]{RenderUtil.getSprite(fluidSettings.getStillTexture()), RenderUtil.getSprite(fluidSettings.getFlowingTexture())};
		});

		spriteMap.put(fluid, sprites);
	}

	/**
	 * Returns the source and flowing sprites for a RebornCore fluid.
	 * RebornCore fluids intentionally use their FluidSettings textures directly;
	 * their original Fabric handler supplied no tint (opaque white).
	 */
	public static Sprite[] getFluidSprites(Fluid fluid) {
		TemporaryLazy<Sprite[]> sprites = spriteMap.get(fluid);
		return sprites == null ? null : sprites.get();
	}

	public static Sprite getStillSprite(Fluid fluid) {
		Sprite[] sprites = getFluidSprites(fluid);
		return sprites == null || sprites.length == 0 ? null : sprites[0];
	}

	public static int getFluidColor(Fluid fluid) {
		return spriteMap.containsKey(fluid) ? 0xFFFFFFFF : 0;
	}


	@Override
	public void reload(ResourceManager manager) {
		// Reset the cached fluid sprites
		spriteMap.forEach((key, value) -> value.reset());
	}

	public static void registerReloadListener(RegisterClientReloadListenersEvent event) {
		event.registerReloadListener(new RebornFluidRenderManager());
	}
}
