package reborncore.forge.api.transfer.v1.storage.base;

import java.util.Collections;
import java.util.Iterator;
import reborncore.forge.api.transfer.v1.context.ContainerItemContext;
import reborncore.forge.api.transfer.v1.item.ItemVariant;
import reborncore.forge.api.transfer.v1.storage.Storage;
import reborncore.forge.api.transfer.v1.storage.StorageView;
import reborncore.forge.api.transfer.v1.transaction.TransactionContext;

/** A one-resource fluid-like storage encoded in a container item's variant/NBT. */
public abstract class SingleVariantItemStorage<T> implements Storage<T>, StorageView<T> {
    protected final ContainerItemContext context;
    protected SingleVariantItemStorage(ContainerItemContext context) { this.context = context; }
    protected abstract T getBlankResource();
    protected abstract T getResource(ItemVariant currentVariant);
    protected abstract long getAmount(ItemVariant currentVariant);
    protected abstract long getCapacity(T variant);
    protected abstract ItemVariant getUpdatedVariant(ItemVariant currentVariant, T newResource, long newAmount);

    @Override public Iterator<StorageView<T>> iterator() { return Collections.<StorageView<T>>singleton(this).iterator(); }

    @Override public boolean isResourceBlank() { return getAmount(context.getMainSlot().getResource()) <= 0; }
    @Override public T getResource() { return getResource(context.getMainSlot().getResource()); }
    @Override public long getAmount() { return getAmount(context.getMainSlot().getResource()); }
    @Override public long getCapacity() { T r=getResource(); return getCapacity(r == null ? getBlankResource() : r); }

    @Override public long insert(T insertedResource, long maxAmount, TransactionContext tx) {
        if (insertedResource == null || insertedResource.equals(getBlankResource()) || maxAmount <= 0) return 0;
        ItemVariant currentItem = context.getMainSlot().getResource();
        T currentResource = getResource(currentItem);
        long currentAmount = getAmount(currentItem);
        if (currentAmount > 0 && !insertedResource.equals(currentResource)) return 0;
        long capacity = getCapacity(insertedResource);
        long inserted = Math.min(maxAmount, Math.max(0, capacity - currentAmount));
        if (inserted <= 0) return 0;
        ItemVariant updated = getUpdatedVariant(currentItem, insertedResource, currentAmount + inserted);
        long removed = currentItem.isBlank() ? 0 : context.getMainSlot().extract(currentItem, 1, tx);
        if (!currentItem.isBlank() && removed != 1) return 0;
        long placed = context.insert(updated, 1, tx);
        return placed == 1 ? inserted : 0;
    }

    @Override public long extract(T extractedResource, long maxAmount, TransactionContext tx) {
        if (extractedResource == null || maxAmount <= 0) return 0;
        ItemVariant currentItem = context.getMainSlot().getResource();
        T currentResource = getResource(currentItem);
        long currentAmount = getAmount(currentItem);
        if (currentAmount <= 0 || !extractedResource.equals(currentResource)) return 0;
        long extracted = Math.min(maxAmount, currentAmount);
        ItemVariant updated = getUpdatedVariant(currentItem, currentAmount == extracted ? getBlankResource() : currentResource, currentAmount - extracted);
        if (context.getMainSlot().extract(currentItem, 1, tx) != 1) return 0;
        return context.insert(updated, 1, tx) == 1 ? extracted : 0;
    }

}
