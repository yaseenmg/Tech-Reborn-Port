package reborncore.forge.api.energy.base;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import reborncore.forge.api.energy.EnergyStorage;
import reborncore.forge.api.transfer.v1.context.ContainerItemContext;
import reborncore.forge.api.transfer.v1.item.ItemVariant;
import reborncore.forge.api.transfer.v1.item.base.SingleStackStorage;
import reborncore.forge.api.transfer.v1.transaction.TransactionContext;

/**
 * Energy view over a SimpleBatteryItem NBT.
 * Prefers in-place mutation on a SingleStackStorage so external chargers
 * (Forge FE / Chargers mod) never see a transient empty stack.
 */
public final class SimpleBatteryItemStorage implements EnergyStorage {
	private final ContainerItemContext context;
	private final SimpleBatteryItem item;

	public SimpleBatteryItemStorage(ContainerItemContext context, SimpleBatteryItem item) {
		this.context = context;
		this.item = item;
	}

	private ItemStack stack() {
		if (context.getMainSlot() instanceof SingleStackStorage mutable) {
			return mutable.getStackReference();
		}
		return context.getMainSlot().getResource().toStack();
	}

	private long amount() {
		return SimpleBatteryItem.getStoredEnergyUnchecked(stack());
	}

	private void setAmount(long value, TransactionContext tx) {
		long clamped = Math.max(0, Math.min(value, item.getEnergyCapacity()));

		// Fast path: mutate the live stack NBT in place. This avoids the
		// extract(1)+insert(1) dance that briefly empties the stack and can
		// void items when a third-party FE charger reads mid-transaction.
		if (context.getMainSlot() instanceof SingleStackStorage mutable) {
			ItemStack live = mutable.getStackReference();
			if (live == null || live.isEmpty()) {
				return;
			}
			mutable.updateSnapshots(tx);
			NbtCompound tag = live.getOrCreateNbt();
			if (clamped <= 0) {
				tag.remove(SimpleBatteryItem.ENERGY_KEY);
				if (tag.isEmpty()) {
					live.setNbt(null);
				}
			} else {
				tag.putLong(SimpleBatteryItem.ENERGY_KEY, clamped);
			}
			return;
		}

		// Slow path for non-mutable contexts
		ItemVariant old = context.getMainSlot().getResource();
		if (old.isBlank()) {
			return;
		}
		ItemStack changed = old.toStack();
		NbtCompound tag = changed.getOrCreateNbt();
		if (clamped <= 0) {
			tag.remove(SimpleBatteryItem.ENERGY_KEY);
		} else {
			tag.putLong(SimpleBatteryItem.ENERGY_KEY, clamped);
		}
		if (context.getMainSlot().extract(old, 1, tx) == 1) {
			context.insert(ItemVariant.of(changed), 1, tx);
		}
	}

	@Override
	public long insert(long max, TransactionContext tx) {
		long before = amount();
		long accepted = Math.min(Math.max(0, max), Math.min(item.getEnergyMaxInput(), item.getEnergyCapacity() - before));
		if (accepted <= 0) {
			return 0;
		}
		setAmount(before + accepted, tx);
		return accepted;
	}

	@Override
	public long extract(long max, TransactionContext tx) {
		long before = amount();
		long extracted = Math.min(Math.max(0, max), Math.min(item.getEnergyMaxOutput(), before));
		if (extracted <= 0) {
			return 0;
		}
		setAmount(before - extracted, tx);
		return extracted;
	}

	@Override
	public long getAmount() {
		return amount();
	}

	@Override
	public long getCapacity() {
		return item.getEnergyCapacity();
	}

	@Override
	public boolean supportsInsertion() {
		return amount() < getCapacity() && item.getEnergyMaxInput() > 0;
	}

	@Override
	public boolean supportsExtraction() {
		return amount() > 0 && item.getEnergyMaxOutput() > 0;
	}
}
