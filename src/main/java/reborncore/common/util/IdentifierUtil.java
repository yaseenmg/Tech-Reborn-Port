/*
 * This file is part of RebornCore, licensed under the MIT License (MIT).
 *
 * Copyright (c) 2020 TeamReborn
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

package reborncore.common.util;

import net.minecraft.util.Identifier;

/**
 * Single place that creates {@link Identifier}s.
 *
 * <p>Forge marks the public {@code Identifier} (ResourceLocation) constructors as
 * deprecated for removal. Routing every call through this class keeps the rest of
 * the code free of that warning, and when the Forge replacement factory methods are
 * to be used, only this class has to change.</p>
 */
public final class IdentifierUtil {
	private IdentifierUtil() {
	}

	/**
	 * Parses {@code "namespace:path"} (or just {@code "path"} for the minecraft namespace).
	 */
	@SuppressWarnings("removal")
	public static Identifier of(String id) {
		return new Identifier(id);
	}

	@SuppressWarnings("removal")
	public static Identifier of(String namespace, String path) {
		return new Identifier(namespace, path);
	}
}
