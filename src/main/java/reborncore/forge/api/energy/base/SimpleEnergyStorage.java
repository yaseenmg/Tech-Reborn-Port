package reborncore.forge.api.energy.base;

import reborncore.forge.api.energy.EnergyStorage;
import reborncore.forge.api.transfer.v1.transaction.TransactionContext;
import reborncore.forge.api.transfer.v1.transaction.base.SnapshotParticipant;

/** Configurable energy buffer with transactional updates. */
public class SimpleEnergyStorage extends SnapshotParticipant<Long> implements EnergyStorage {
    public long amount;
    protected final long capacity;
    protected final long maxInsert;
    protected final long maxExtract;
    public SimpleEnergyStorage(long capacity,long maxInsert,long maxExtract){this.capacity=Math.max(0,capacity);this.maxInsert=Math.max(0,maxInsert);this.maxExtract=Math.max(0,maxExtract);}
    @Override public long insert(long maxAmount,TransactionContext tx){long accepted=Math.min(Math.max(0,maxAmount),Math.min(maxInsert,capacity-amount));if(accepted<=0)return 0;updateSnapshots(tx);amount+=accepted;return accepted;}
    @Override public long extract(long maxAmount,TransactionContext tx){long extracted=Math.min(Math.max(0,maxAmount),Math.min(maxExtract,amount));if(extracted<=0)return 0;updateSnapshots(tx);amount-=extracted;return extracted;}
    @Override public long getAmount(){return amount;}
    @Override public long getCapacity(){return capacity;}
    @Override public boolean supportsInsertion(){return maxInsert>0 && amount<capacity;}
    @Override public boolean supportsExtraction(){return maxExtract>0 && amount>0;}
    @Override protected Long createSnapshot(){return amount;}
    @Override protected void readSnapshot(Long snapshot){amount=snapshot;}
}
