/*
 * This file is part of RebornCore, licensed under the MIT License (MIT).
 *
 * Copyright (c) 2022 TeamReborn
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

package reborncore.common.powerSystem;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import reborncore.common.util.ItemUtils;
import reborncore.forge.api.energy.EnergyStorage;
import reborncore.forge.api.energy.base.SimpleBatteryItem;
import reborncore.forge.api.energy.base.SimpleBatteryItemStorage;
import net.minecraftforge.common.extensions.IForgeItem;

/**
 * Implement on simple energy-containing items and (on top of what {@link SimpleBatteryItem} does):
 * <ul>
 *     <li>A tooltip will be added for the item, indicating the stored power,
 *     the max power and the extraction rates.</li>
 *     <li>Any {@link RcEnergyItem} input in a crafting recipe input will automatically
 *     give its energy to the output if the output implements {@link RcEnergyItem}.</li>
 * </ul>
 * TODO: consider moving this functionality to the energy API?
 */
public interface RcEnergyItem extends SimpleBatteryItem, IForgeItem {
	long getEnergyCapacity();

	/**
	 * @return {@link RcEnergyTier} the tier of this {@link EnergyStorage}, used to have standard I/O rates.
	 */
	RcEnergyTier getTier();

	/**
	 * Reads the energy stored in the given item stack, backed by the
	 * {@link SimpleBatteryItem#ENERGY_KEY} NBT entry.
	 *
	 * @param stack {@link ItemStack} Stack to read from
	 * @return {@code long} Energy currently stored on the stack
	 */
	default long getStoredEnergy(ItemStack stack) {
		return SimpleBatteryItem.getStoredEnergyUnchecked(stack);
	}

	/**
	 * Writes the energy stored on the given item stack, backed by the
	 * {@link SimpleBatteryItem#ENERGY_KEY} NBT entry.
	 *
	 * @param stack  {@link ItemStack} Stack to write to
	 * @param amount {@code long} Energy amount to store, clamped to the stack's capacity
	 */
	default void setStoredEnergy(ItemStack stack, long amount) {
		if (stack == null || stack.isEmpty()) {
			return;
		}
		long clamped = Math.max(0, Math.min(amount, getEnergyCapacity()));
		NbtCompound tag = stack.getOrCreateNbt();
		if (clamped <= 0) {
			tag.remove(SimpleBatteryItem.ENERGY_KEY);
		} else {
			tag.putLong(SimpleBatteryItem.ENERGY_KEY, clamped);
		}
	}

	/**
	 * Attempts to remove a cost of energy from the stack, like
	 * {@link SimpleBatteryItemStorage#extract}.
	 *
	 * @param stack {@link ItemStack} Stack to take energy from
	 * @param cost  {@code long} Cost of the operation
	 * @return {@code boolean} True when enough energy was stored and was removed
	 */
	default boolean tryUseEnergy(ItemStack stack, long cost) {
		long stored = getStoredEnergy(stack);
		if (stored < cost) {
			return false;
		}
		setStoredEnergy(stack, stored - cost);
		return true;
	}

	default long getEnergyMaxInput() {
		return getTier().getMaxInput();
	}

	default long getEnergyMaxOutput() {
		return getTier().getMaxOutput();
	}

	@Override
	default boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
		return !ItemUtils.isEqualIgnoreEnergy(oldStack, newStack);
	}

	@Override
	default boolean shouldCauseBlockBreakReset(ItemStack oldStack, ItemStack newStack) {
		return !ItemUtils.isEqualIgnoreEnergy(oldStack, newStack);
	}
}
