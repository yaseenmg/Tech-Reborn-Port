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

package reborncore.common.fluid.container;

import reborncore.forge.api.transfer.v1.fluid.FluidVariant;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.Fluids;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import reborncore.common.util.IdentifierUtil;
import reborncore.common.fluid.FluidValue;
import reborncore.common.util.NBTSerializable;

public class FluidInstance implements NBTSerializable {
	public static final String FLUID_KEY = "Fluid";
	public static final String AMOUNT_KEY = "Amount";
	public static final String TAG_KEY = "Tag";

	public static final FluidInstance EMPTY = new FluidInstance(Fluids.EMPTY, FluidValue.EMPTY);

	// TODO: move to FluidVariant
	protected Fluid fluid;
	protected FluidValue amount;
	protected NbtCompound tag;

	public FluidInstance(Fluid fluid, FluidValue amount) {
		this.fluid = fluid;
		this.amount = amount;
	}

	public FluidInstance(Fluid fluid) {
		this(fluid, FluidValue.EMPTY);
	}

	public FluidInstance() {
		this(Fluids.EMPTY);
	}

	public FluidInstance(NbtCompound tag) {
		this();
		read(tag);
	}

	public Fluid getFluid() {
		return fluid;
	}

	public FluidValue getAmount() {
		return amount;
	}

	public NbtCompound getTag() {
		return tag == null ? new NbtCompound() : tag;
	}

	public FluidInstance setFluid(Fluid fluid) {
		this.fluid = fluid;
		return this;
	}

	public FluidInstance setAmount(FluidValue value) {
		this.amount = value;
		return this;
	}

	public FluidInstance subtractAmount(FluidValue amount) {
		this.amount = this.amount.subtract(amount);
		return this;
	}

	public FluidInstance addAmount(FluidValue amount) {
		this.amount = this.amount.add(amount);
		return this;
	}

	public void setTag(NbtCompound tag) {
		this.tag = tag;
	}

	public boolean isEmpty() {
		return isEmptyFluid() || this.getAmount().isEmpty();
	}

	public boolean isEmptyFluid() {
		return this.getFluid() == Fluids.EMPTY;
	}

	public FluidInstance copy() {
		FluidInstance copy = new FluidInstance().setFluid(fluid).setAmount(amount);
		copy.setTag(tag == null ? null : tag.copy());
		return copy;
	}

	@Override
	public NbtCompound write() {
		NbtCompound tag = new NbtCompound();
		tag.putString(FLUID_KEY, Registries.FLUID.getId(fluid).toString());
		tag.putLong(AMOUNT_KEY, amount.getRawValue());
		if (this.tag != null && !this.tag.isEmpty()) {
			tag.put(TAG_KEY, this.tag.copy());
		}
		return tag;
	}

	@Override
	public void read(NbtCompound tag) {
		fluid = Registries.FLUID.get(IdentifierUtil.of(tag.getString(FLUID_KEY)));
		amount = FluidValue.fromRaw(tag.getLong(AMOUNT_KEY));
		// Clear previous fluid metadata when reading a tag without a fluid TAG.
		this.tag = tag.contains(TAG_KEY) ? tag.getCompound(TAG_KEY).copy() : null;
	}

	@Override
	public boolean equals(Object obj) {
		return obj instanceof FluidInstance other
				&& fluid == other.getFluid()
				&& amount.equals(other.getAmount())
				&& java.util.Objects.equals(tag, other.tag);
	}

	@Override
	public int hashCode() {
		return java.util.Objects.hash(System.identityHashCode(fluid), amount, tag);
	}

	public boolean isFluidEqual(FluidInstance instance) {
		return (isEmpty() && instance.isEmpty()) || fluid.equals(instance.getFluid());
	}

	public FluidVariant getVariant() {
		if (isEmpty()) return FluidVariant.blank();
		else return FluidVariant.of(fluid, tag);
	}
}
