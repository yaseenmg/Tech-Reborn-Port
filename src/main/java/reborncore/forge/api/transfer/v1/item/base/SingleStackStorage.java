package reborncore.forge.api.transfer.v1.item.base;

import net.minecraft.item.ItemStack;
import reborncore.forge.api.transfer.v1.item.ItemVariant;
import reborncore.forge.api.transfer.v1.storage.base.SingleSlotStorage;
import reborncore.forge.api.transfer.v1.transaction.TransactionContext;
import reborncore.forge.api.transfer.v1.transaction.base.SnapshotParticipant;

/** One mutable ItemStack slot with transactional rollback. */
public abstract class SingleStackStorage extends SnapshotParticipant<ItemStack> implements SingleSlotStorage<ItemVariant> {
    protected abstract ItemStack getStack();
    protected abstract void setStack(ItemStack stack);

    /**
     * Returns the live stack reference backing this slot. This is intended for
     * Forge capability adapters which must attach to the actual inventory stack
     * rather than a detached ItemVariant copy. Callers must not replace the
     * stack directly; mutate it through the slot's transactional operations.
     */
    public final ItemStack getStackReference() {
        return getStack();
    }

    /** Replace the complete stack (including Forge capability data) transactionally. */
    public final void setStackReference(ItemStack updated, TransactionContext transaction) {
        if (updated == null) updated = ItemStack.EMPTY;
        updateSnapshots(transaction);
        setStack(updated.isEmpty() ? ItemStack.EMPTY : updated.copy());
    }

    protected int getCapacity(ItemVariant variant) {
        return variant.isBlank() ? 64 : Math.min(64, variant.getItem().getMaxCount());
    }
    protected boolean canInsert(ItemVariant variant) { return true; }
    protected boolean canExtract(ItemVariant variant) { return true; }

    @Override public boolean isResourceBlank() { return getStack().isEmpty(); }
    @Override public ItemVariant getResource() { return ItemVariant.of(getStack()); }
    @Override public long getAmount() { return getStack().getCount(); }
    @Override public long getCapacity() { return getCapacity(getResource()); }

    @Override
    public long insert(ItemVariant resource, long maxAmount, TransactionContext transaction) {
        if (resource == null || resource.isBlank() || maxAmount <= 0 || !canInsert(resource)) return 0;
        ItemStack existing = getStack();
        if (!existing.isEmpty() && !ItemVariant.of(existing).equals(resource)) return 0;
        int limit = Math.min(getCapacity(resource), resource.getItem().getMaxCount());
        int inserted = (int) Math.min(Math.min(maxAmount, Integer.MAX_VALUE), Math.max(0, limit - existing.getCount()));
        if (inserted <= 0) return 0;
        updateSnapshots(transaction);
        ItemStack updated = existing.isEmpty() ? resource.toStack(inserted) : existing.copy();
        if (!existing.isEmpty()) updated.increment(inserted);
        setStack(updated);
        return inserted;
    }

    @Override
    public long extract(ItemVariant resource, long maxAmount, TransactionContext transaction) {
        if (resource == null || resource.isBlank() || maxAmount <= 0 || !canExtract(resource)) return 0;
        ItemStack existing = getStack();
        if (existing.isEmpty() || !ItemVariant.of(existing).equals(resource)) return 0;
        int extracted = (int) Math.min(Math.min(maxAmount, Integer.MAX_VALUE), existing.getCount());
        if (extracted <= 0) return 0;
        updateSnapshots(transaction);
        ItemStack updated = existing.copy();
        updated.decrement(extracted);
        setStack(updated.isEmpty() ? ItemStack.EMPTY : updated);
        return extracted;
    }

    @Override protected ItemStack createSnapshot() { return getStack().copy(); }
    @Override protected void readSnapshot(ItemStack snapshot) { setStack(snapshot.isEmpty() ? ItemStack.EMPTY : snapshot.copy()); }
}
