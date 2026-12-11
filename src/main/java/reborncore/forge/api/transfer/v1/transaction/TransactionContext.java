package reborncore.forge.api.transfer.v1.transaction;

import reborncore.forge.api.transfer.v1.transaction.base.SnapshotParticipant;

/** Transaction scope used by RebornCore's native Forge storage bridge. */
public interface TransactionContext {
    boolean isOpen();
    void addSnapshot(SnapshotParticipant<?> participant);
}
