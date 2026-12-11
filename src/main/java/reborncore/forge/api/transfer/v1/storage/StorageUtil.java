package reborncore.forge.api.transfer.v1.storage;

import java.util.function.Predicate;
import reborncore.forge.api.transfer.v1.transaction.Transaction;
import reborncore.forge.api.transfer.v1.transaction.TransactionContext;

public final class StorageUtil {
    private StorageUtil() {}

    public static <T> long move(Storage<T> from, Storage<T> to, Predicate<T> filter, long maxAmount, TransactionContext outer) {
        if (from == null || to == null || maxAmount <= 0) return 0;
        StoragePreconditions.notNegative(maxAmount);
        long moved = 0;
        for (StorageView<T> view : from) {
            if (moved >= maxAmount || view.isResourceBlank() || view.getAmount() <= 0) continue;
            T resource = view.getResource();
            if (!filter.test(resource)) continue;

            long simulated;
            try (Transaction test = Transaction.openNested(outer)) {
                simulated = view.extract(resource, Math.min(maxAmount - moved, view.getAmount()), test);
            }
            if (simulated <= 0) continue;

            try (Transaction transaction = Transaction.openNested(outer)) {
                long inserted = to.insert(resource, simulated, transaction);
                if (inserted <= 0) continue;
                long extracted = view.extract(resource, inserted, transaction);
                if (extracted == inserted) {
                    transaction.commit();
                    moved += inserted;
                }
            }
        }
        return moved;
    }

    public static <T> long move(Storage<T> from, Storage<T> to, long maxAmount, TransactionContext outer) {
        return move(from, to, ignored -> true, maxAmount, outer);
    }
}
