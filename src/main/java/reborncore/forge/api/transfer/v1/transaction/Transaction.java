package reborncore.forge.api.transfer.v1.transaction;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import reborncore.forge.api.transfer.v1.transaction.base.SnapshotParticipant;

/**
 * Small nested transaction implementation for RebornCore-owned storage.
 * Forge capabilities are not transactional, so their adapters stage operations
 * and apply them from SnapshotParticipant.onFinalCommit().
 */
public final class Transaction implements TransactionContext, AutoCloseable {
    private static final ThreadLocal<Transaction> CURRENT = new ThreadLocal<>();

    private final Transaction parent;
    private final Map<SnapshotParticipant<?>, Object> snapshots = new IdentityHashMap<>();
    private final List<SnapshotParticipant<?>> order = new ArrayList<>();
    private boolean committed;
    private boolean closed;

    private Transaction(Transaction parent) {
        this.parent = parent;
        CURRENT.set(this);
    }

    public static Transaction openOuter() {
        Transaction current = CURRENT.get();
        return new Transaction(current);
    }

    public static Transaction openNested(TransactionContext context) {
        if (context == null) return openOuter();
        if (!(context instanceof Transaction transaction)) {
            throw new IllegalArgumentException("Unsupported transaction context: " + context.getClass().getName());
        }
        transaction.ensureOpen();
        return new Transaction(transaction);
    }

    public static Transaction getCurrentUnsafe() {
        return CURRENT.get();
    }

    @Override
    public boolean isOpen() {
        return !closed;
    }

    @Override
    public void addSnapshot(SnapshotParticipant<?> participant) {
        ensureOpen();
        if (!snapshots.containsKey(participant)) {
            snapshots.put(participant, participant.createSnapshotUnchecked());
            order.add(participant);
        }
    }

    public void commit() {
        ensureOpen();
        committed = true;
    }

    private void ensureOpen() {
        if (closed) throw new IllegalStateException("Transaction is already closed");
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        try {
            if (committed) {
                if (parent != null) {
                    // Preserve the oldest snapshot in the parent. A child commit
                    // must be reversible if the parent later aborts.
                    for (SnapshotParticipant<?> participant : order) {
                        if (!parent.snapshots.containsKey(participant)) {
                            parent.snapshots.put(participant, snapshots.get(participant));
                            parent.order.add(participant);
                        }
                    }
                } else {
                    // A participant may bridge into a non-transactional Forge
                    // capability. If that capability calls back into RebornCore,
                    // it must start a fresh outer transaction rather than
                    // accidentally nesting under this already-closed transaction.
                    if (CURRENT.get() == this) CURRENT.remove();
                    for (SnapshotParticipant<?> participant : order) {
                        participant.finalCommitUnchecked();
                    }
                }
            } else {
                for (int i = order.size() - 1; i >= 0; i--) {
                    SnapshotParticipant<?> participant = order.get(i);
                    participant.readSnapshotUnchecked(snapshots.get(participant));
                }
            }
        } finally {
            if (CURRENT.get() == this) CURRENT.set(parent);
            if (CURRENT.get() == null) CURRENT.remove();
        }
    }
}
