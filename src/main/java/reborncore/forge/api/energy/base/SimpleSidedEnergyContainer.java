package reborncore.forge.api.energy.base;

import java.util.EnumMap;
import java.util.Map;
import org.jetbrains.annotations.Nullable;
import net.minecraft.util.math.Direction;
import reborncore.forge.api.energy.EnergyStorage;
import reborncore.forge.api.transfer.v1.transaction.TransactionContext;
import reborncore.forge.api.transfer.v1.transaction.base.SnapshotParticipant;

/** Shared energy buffer with per-side input/output limits. */
public abstract class SimpleSidedEnergyContainer extends SnapshotParticipant<Long> {
    public long amount;
    private final Map<Direction,EnergyStorage> sided=new EnumMap<>(Direction.class);
    private EnergyStorage unsided;
    public abstract long getCapacity();
    public abstract long getMaxInsert(@Nullable Direction side);
    public abstract long getMaxExtract(@Nullable Direction side);
    protected void onFinalCommit(){}
    public EnergyStorage getSideStorage(@Nullable Direction side){
        if(side==null){if(unsided==null)unsided=new SideStorage(null);return unsided;}
        return sided.computeIfAbsent(side,SideStorage::new);
    }
    @Override protected Long createSnapshot(){return amount;}
    @Override protected void readSnapshot(Long snapshot){amount=snapshot;}
    private final class SideStorage implements EnergyStorage{
        private final Direction side; SideStorage(Direction side){this.side=side;}
        @Override public long insert(long max,TransactionContext tx){long accepted=Math.min(Math.max(0,max),Math.min(getMaxInsert(side),getCapacity()-amount));if(accepted<=0)return 0;updateSnapshots(tx);amount+=accepted;return accepted;}
        @Override public long extract(long max,TransactionContext tx){long extracted=Math.min(Math.max(0,max),Math.min(getMaxExtract(side),amount));if(extracted<=0)return 0;updateSnapshots(tx);amount-=extracted;return extracted;}
        @Override public long getAmount(){return amount;}
        @Override public long getCapacity(){return SimpleSidedEnergyContainer.this.getCapacity();}
        @Override public boolean supportsInsertion(){return getMaxInsert(side)>0 && amount<getCapacity();}
        @Override public boolean supportsExtraction(){return getMaxExtract(side)>0 && amount>0;}
    }
}
