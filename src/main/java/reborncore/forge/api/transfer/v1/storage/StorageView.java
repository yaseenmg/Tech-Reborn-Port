package reborncore.forge.api.transfer.v1.storage;

import reborncore.forge.api.transfer.v1.transaction.TransactionContext;

/** Readable resource view inside a storage. */
public interface StorageView<T> {
    boolean isResourceBlank();
    T getResource();
    long getAmount();
    long getCapacity();
    long extract(T resource, long maxAmount, TransactionContext transaction);
}
