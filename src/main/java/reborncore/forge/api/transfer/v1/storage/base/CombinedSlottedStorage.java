package reborncore.forge.api.transfer.v1.storage.base;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import reborncore.forge.api.transfer.v1.storage.SlottedStorage;
import reborncore.forge.api.transfer.v1.storage.Storage;
import reborncore.forge.api.transfer.v1.storage.StorageView;
import reborncore.forge.api.transfer.v1.transaction.TransactionContext;

/** Combines several storages into one flat slotted view. */
public final class CombinedSlottedStorage<T> implements SlottedStorage<T> {
    private final List<Storage<T>> children;
    private final List<SingleSlotStorage<T>> slots;

    @SuppressWarnings("unchecked")
    public CombinedSlottedStorage(List<? extends Storage<T>> children) {
        this.children = List.copyOf(children);
        List<SingleSlotStorage<T>> all = new ArrayList<>();
        for (Storage<T> child : this.children) {
            if (child instanceof SingleSlotStorage<?>) {
                all.add((SingleSlotStorage<T>) child);
            } else if (child instanceof SlottedStorage<?>) {
                all.addAll((List<SingleSlotStorage<T>>) (List<?>) ((SlottedStorage<?>) child).getSlots());
            } else {
                for (StorageView<T> view : child) {
                    if (view instanceof SingleSlotStorage<?>) all.add((SingleSlotStorage<T>) view);
                }
            }
        }
        this.slots = Collections.unmodifiableList(all);
    }

    @Override public List<SingleSlotStorage<T>> getSlots() { return slots; }

    @Override public long insert(T resource, long maxAmount, TransactionContext tx) {
        long remaining = maxAmount;
        for (Storage<T> child : children) {
            if (remaining <= 0) break;
            remaining -= child.insert(resource, remaining, tx);
        }
        return maxAmount - remaining;
    }

    @Override public long extract(T resource, long maxAmount, TransactionContext tx) {
        long remaining = maxAmount;
        for (Storage<T> child : children) {
            if (remaining <= 0) break;
            remaining -= child.extract(resource, remaining, tx);
        }
        return maxAmount - remaining;
    }

    @Override public Iterator<StorageView<T>> iterator() {
        return slots.stream().map(slot -> (StorageView<T>) slot).iterator();
    }
}
