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

package reborncore.common.screen;

import net.minecraft.screen.ScreenHandlerListener;
import net.minecraft.server.network.ServerPlayerEntity;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.util.Optional;

/**
 * Finds the player captured by the vanilla ScreenHandlerListener implementation.
 *
 * Do not resolve the listener's synthetic class or captured field by name: both
 * names are compiler/mapping details and are not stable across Forge runtimes.
 */
public final class ServerPlayerEntityScreenHandlerHelper {
	private static final ClassValue<Optional<VarHandle>> PLAYER_HANDLE_BY_LISTENER_CLASS = new ClassValue<>() {
		@Override
		protected Optional<VarHandle> computeValue(final Class<?> listenerClass) {
			for (Class<?> current = listenerClass; current != null; current = current.getSuperclass()) {
				for (Field field : current.getDeclaredFields()) {
					if (!ServerPlayerEntity.class.isAssignableFrom(field.getType())) {
						continue;
					}

					try {
						return Optional.of(MethodHandles.privateLookupIn(current, MethodHandles.lookup())
							.findVarHandle(current, field.getName(), field.getType()));
					} catch (IllegalAccessException | NoSuchFieldException ignored) {
						// Try another candidate field or superclass. No mapping-sensitive names are used.
					}
				}
			}

			return Optional.empty();
		}
	};

	private ServerPlayerEntityScreenHandlerHelper() {
	}

	public static Optional<ServerPlayerEntity> getServerPlayerEntity(final ScreenHandlerListener screenHandlerListener) {
		if (screenHandlerListener == null) {
			return Optional.empty();
		}

		return PLAYER_HANDLE_BY_LISTENER_CLASS.get(screenHandlerListener.getClass())
			.map(handle -> handle.get(screenHandlerListener))
			.filter(ServerPlayerEntity.class::isInstance)
			.map(ServerPlayerEntity.class::cast);
	}
}
