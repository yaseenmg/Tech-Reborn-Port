package reborncore.forge.api.energy.base;

import java.util.function.Supplier;
import org.jetbrains.annotations.Nullable;
import reborncore.forge.api.energy.EnergyStorage;
import reborncore.forge.api.transfer.v1.transaction.TransactionContext;

public class DelegatingEnergyStorage implements EnergyStorage {
    protected final Supplier<EnergyStorage> backingStorage;
    private final EnergyStorage fallback;
    public DelegatingEnergyStorage(EnergyStorage backingStorage,@Nullable EnergyStorage fallback){this(()->backingStorage,fallback);}
    public DelegatingEnergyStorage(Supplier<EnergyStorage> backingStorage,@Nullable EnergyStorage fallback){this.backingStorage=backingStorage;this.fallback=fallback==null?EnergyStorage.EMPTY:fallback;}
    protected EnergyStorage get(){EnergyStorage value=backingStorage.get();return value==null?fallback:value;}
    @Override public long insert(long max,TransactionContext tx){return get().insert(max,tx);}
    @Override public long extract(long max,TransactionContext tx){return get().extract(max,tx);}
    @Override public long getAmount(){return get().getAmount();}
    @Override public long getCapacity(){return get().getCapacity();}
    @Override public boolean supportsInsertion(){return get().supportsInsertion();}
    @Override public boolean supportsExtraction(){return get().supportsExtraction();}
}
