package reborncore.forge.api.transfer.v1.storage;

import java.util.Collections;
import java.util.Iterator;
import reborncore.forge.api.transfer.v1.transaction.TransactionContext;

/** Generic resource storage used internally; Forge capabilities are exposed at block/item boundaries. */
public interface Storage<T> extends Iterable<StorageView<T>> {
    long insert(T resource, long maxAmount, TransactionContext transaction);
    long extract(T resource, long maxAmount, TransactionContext transaction);
    default boolean supportsInsertion() { return true; }
    default boolean supportsExtraction() { return true; }
    default boolean isEmpty() {
        for (StorageView<T> view : this) if (!view.isResourceBlank() && view.getAmount() > 0) return false;
        return true;
    }
    @Override
    default Iterator<StorageView<T>> iterator() { return Collections.emptyIterator(); }
    static <T> Storage<T> empty() { return EmptyStorage.instance(); }

    final class EmptyStorage<T> implements Storage<T> {
        private static final EmptyStorage<?> INSTANCE = new EmptyStorage<>();
        @SuppressWarnings("unchecked") static <T> EmptyStorage<T> instance() { return (EmptyStorage<T>) INSTANCE; }
        private EmptyStorage() {}
        @Override public long insert(T resource, long maxAmount, TransactionContext transaction) { return 0; }
        @Override public long extract(T resource, long maxAmount, TransactionContext transaction) { return 0; }
        @Override public boolean supportsInsertion() { return false; }
        @Override public boolean supportsExtraction() { return false; }
    }
}
