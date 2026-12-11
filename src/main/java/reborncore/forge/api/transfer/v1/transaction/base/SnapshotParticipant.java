package reborncore.forge.api.transfer.v1.transaction.base;

import reborncore.forge.api.transfer.v1.transaction.TransactionContext;

/** Base class for state which can be rolled back by a RebornCore transaction. */
public abstract class SnapshotParticipant<T> {
    public final void updateSnapshots(TransactionContext transaction) {
        if (transaction == null) throw new IllegalArgumentException("A transaction is required");
        transaction.addSnapshot(this);
    }

    protected abstract T createSnapshot();
    protected abstract void readSnapshot(T snapshot);

    protected void onFinalCommit() {
    }

    @SuppressWarnings("unchecked")
    public final Object createSnapshotUnchecked() {
        return createSnapshot();
    }

    @SuppressWarnings("unchecked")
    public final void readSnapshotUnchecked(Object snapshot) {
        readSnapshot((T) snapshot);
    }

    public final void finalCommitUnchecked() {
        onFinalCommit();
    }
}
