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

package reborncore.common.multiblock;

import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;

/**
 * Forge lifecycle bridge for the multiblock registry. These notifications must
 * be delivered on both logical sides because multiblock parts can be created
 * while either a client or server world is loading. Multiblock ticking itself
 * remains server-only in {@link reborncore.RebornCore}.
 */
public final class MultiblockEventHandler {
    private static boolean installed;

    private MultiblockEventHandler() {
    }

    public static synchronized void install() {
        if (installed) {
            return;
        }
        installed = true;
        MinecraftForge.EVENT_BUS.addListener(MultiblockEventHandler::onChunkLoad);
        MinecraftForge.EVENT_BUS.addListener(MultiblockEventHandler::onWorldUnload);
    }

    private static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof World world) {
            // This callback only reads the chunk position and moves pending
            // parts between in-memory queues; it does not query/load blocks.
            MultiblockRegistry.onChunkLoaded(world, event.getChunk());
        }
    }

    private static void onWorldUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof World world) {
            MultiblockRegistry.onWorldUnloaded(world);
        }
    }
}
