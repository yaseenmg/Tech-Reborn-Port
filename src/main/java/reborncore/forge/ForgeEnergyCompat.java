package reborncore.forge;

import reborncore.forge.api.transfer.v1.transaction.Transaction;
import reborncore.forge.api.transfer.v1.transaction.TransactionContext;
import reborncore.forge.api.transfer.v1.transaction.base.SnapshotParticipant;
import reborncore.forge.api.transfer.v1.context.ContainerItemContext;
import reborncore.forge.api.transfer.v1.item.base.SingleStackStorage;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import reborncore.common.util.IdentifierUtil;
import net.minecraft.util.math.Direction;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reborncore.forge.api.energy.EnergyStorage;

import java.util.HashMap;
import java.util.Map;

/**
 * Bidirectional boundary adapter between RebornCore energy storage and Forge FE.
 * Internal Tech Reborn cables and machines continue to use EnergyStorage and
 * its Transaction model. Forge IEnergyStorage is exposed only at the boundary.
 */
public final class ForgeEnergyCompat {
    private static final Logger LOGGER = LoggerFactory.getLogger("reborncore/forge-energy-compat");
    private static final Identifier CAPABILITY_ID = IdentifierUtil.of("reborncore", "forge_energy_bridge");
    private static final ThreadLocal<Boolean> RESOLVING_FOREIGN_FE = ThreadLocal.withInitial(() -> false);
    private static boolean installed;

    private ForgeEnergyCompat() {
    }

    public static synchronized void install() {
        if (installed) {
            return;
        }
        installed = true;

        // RebornCore cable lookup can now see third-party Forge energy providers.
        EnergyStorage.SIDED.registerFallback((world, pos, state, blockEntity, side) -> {
            if (blockEntity == null || RESOLVING_FOREIGN_FE.get()) {
                return null;
            }
            IEnergyStorage forgeStorage = null;
            boolean wasResolving = RESOLVING_FOREIGN_FE.get();
            RESOLVING_FOREIGN_FE.set(true);
            try {
                forgeStorage = blockEntity.getCapability(ForgeCapabilities.ENERGY, side).resolve().orElse(null);
            } finally {
                RESOLVING_FOREIGN_FE.set(wasResolving);
            }
            return adaptForgeStorage(forgeStorage);
        });

        // ItemApiLookup fallback lets RebornCore/Tech Reborn batteries discover
        // third-party Forge FE item capabilities through the regular Energy API.
        EnergyStorage.ITEM.registerFallback((stack, context) -> {
            if (stack == null || RESOLVING_FOREIGN_FE.get()) return null;
            IEnergyStorage forgeStorage = null;
            boolean wasResolving = RESOLVING_FOREIGN_FE.get();
            RESOLVING_FOREIGN_FE.set(true);
            try {
                forgeStorage = stack.getCapability(ForgeCapabilities.ENERGY).resolve().orElse(null);
            } finally {
                RESOLVING_FOREIGN_FE.set(wasResolving);
            }
            return adaptForgeStorage(forgeStorage);
        });

        // Forge consumers can see RebornCore energy storages on both blocks and items.
        MinecraftForge.EVENT_BUS.addGenericListener(BlockEntity.class, ForgeEnergyCompat::attachBlockEntityCapabilities);
        MinecraftForge.EVENT_BUS.addGenericListener(ItemStack.class, ForgeEnergyCompat::attachItemStackCapabilities);
    }

    private static @Nullable EnergyStorage adaptForgeStorage(@Nullable IEnergyStorage forgeStorage) {
        if (forgeStorage == null) return null;
        return new ForgeToRebornCoreEnergyAdapter(forgeStorage);
    }

    private static void attachBlockEntityCapabilities(AttachCapabilitiesEvent<BlockEntity> event) {
        BlockEntity blockEntity = event.getObject();
        Map<Direction, LazyOptional<IEnergyStorage>> sided = new HashMap<>();
        event.addCapability(CAPABILITY_ID, new ICapabilityProvider() {
            @Override
            public synchronized <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
                if (capability != ForgeCapabilities.ENERGY) {
                    return LazyOptional.empty();
                }
                LazyOptional<IEnergyStorage> optional = sided.get(side);
                if (optional == null) {
                    EnergyStorage storage = findRebornEnergy(blockEntity, side);
                    if (storage == null) {
                        // A BlockEntity can be queried for capabilities while it
                        // is being deserialized, before it has a World. Do not
                        // memoize that temporary miss: doing so would hide the
                        // FE capability for the rest of the BlockEntity's life.
                        if (blockEntity.getWorld() == null) {
                            return LazyOptional.empty();
                        }
                        sided.put(side, LazyOptional.empty());
                        return LazyOptional.empty();
                    }
                    optional = LazyOptional.of(() -> new RebornCoreToForgeEnergyAdapter(storage));
                    sided.put(side, optional);
                }
                return optional.cast();
            }
        });
        event.addListener(() -> sided.values().forEach(LazyOptional::invalidate));
    }

    private static void attachItemStackCapabilities(AttachCapabilitiesEvent<ItemStack> event) {
        ItemStack stack = event.getObject();
        // Only expose Forge Energy on stacks that actually store TR energy.
        // Attaching to every ItemStack caused third-party chargers (e.g. Chargers)
        // to accept non-energy items or void stacks during failed charge attempts.
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (!(stack.getItem() instanceof reborncore.forge.api.energy.base.SimpleBatteryItem)
                && !(stack.getItem() instanceof reborncore.common.powerSystem.RcEnergyItem)) {
            return;
        }
        StackBackedItemStorage slot = new StackBackedItemStorage(stack);
        ContainerItemContext context = ContainerItemContext.ofSingleSlot(slot);
        ItemStackEnergyCapabilityProvider provider = new ItemStackEnergyCapabilityProvider(context);
        event.addCapability(CAPABILITY_ID, provider);
        event.addListener(provider::invalidate);
    }

    private static final class ItemStackEnergyCapabilityProvider implements ICapabilityProvider {
        private final ContainerItemContext context;
        private LazyOptional<IEnergyStorage> energy;

        private ItemStackEnergyCapabilityProvider(ContainerItemContext context) {
            this.context = context;
        }

        @Override
        public synchronized <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
            if (capability != ForgeCapabilities.ENERGY) return LazyOptional.empty();
            if (energy == null) {
                boolean wasResolving = RESOLVING_FOREIGN_FE.get();
                RESOLVING_FOREIGN_FE.set(true);
                EnergyStorage storage;
                try {
                    storage = EnergyStorage.ITEM.find(context);
                } finally {
                    RESOLVING_FOREIGN_FE.set(wasResolving);
                }
                energy = storage == null ? LazyOptional.empty() : LazyOptional.of(() -> new RebornCoreToForgeEnergyAdapter(storage));
            }
            return energy.cast();
        }

        private synchronized void invalidate() {
            if (energy != null) energy.invalidate();
        }
    }

    private static @Nullable EnergyStorage findRebornEnergy(BlockEntity blockEntity, @Nullable Direction side) {
        if (RESOLVING_FOREIGN_FE.get() || blockEntity.getWorld() == null) {
            return null;
        }
        boolean wasResolving = RESOLVING_FOREIGN_FE.get();
        RESOLVING_FOREIGN_FE.set(true);
        try {
            // Direct block-entity API registrations are checked before the
            // fallback above, so this avoids a Forge-capability recursion loop.
            return EnergyStorage.SIDED.find(blockEntity.getWorld(), blockEntity.getPos(), side);
        } finally {
            RESOLVING_FOREIGN_FE.set(wasResolving);
        }
    }

    private static int clampToInt(long amount) {
        if (amount <= 0) return 0;
        return amount >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) amount;
    }

    private static long clampToLong(int amount) {
        return Math.max(0, amount);
    }

    /** RebornCore energy -> Forge IEnergyStorage. */
    private static final class RebornCoreToForgeEnergyAdapter implements IEnergyStorage {
        private final EnergyStorage storage;

        private RebornCoreToForgeEnergyAdapter(EnergyStorage storage) {
            this.storage = storage;
        }

        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            if (maxReceive <= 0 || !storage.supportsInsertion()) return 0;
            try (Transaction transaction = Transaction.openOuter()) {
                long inserted = storage.insert(clampToLong(maxReceive), transaction);
                if (!simulate) transaction.commit();
                return clampToInt(inserted);
            }
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            if (maxExtract <= 0 || !storage.supportsExtraction()) return 0;
            try (Transaction transaction = Transaction.openOuter()) {
                long extracted = storage.extract(clampToLong(maxExtract), transaction);
                if (!simulate) transaction.commit();
                return clampToInt(extracted);
            }
        }

        @Override public int getEnergyStored() { return clampToInt(storage.getAmount()); }
        @Override public int getMaxEnergyStored() { return clampToInt(storage.getCapacity()); }
        @Override public boolean canExtract() { return storage.supportsExtraction(); }
        @Override public boolean canReceive() { return storage.supportsInsertion(); }
    }

    /** Forge IEnergyStorage -> RebornCore energy with ordered staged operations. */
    private static final class ForgeToRebornCoreEnergyAdapter
            extends SnapshotParticipant<java.util.List<EnergyOperation>> implements EnergyStorage {
        private final IEnergyStorage storage;
        private final java.util.List<EnergyOperation> pending = new java.util.ArrayList<>();

        private ForgeToRebornCoreEnergyAdapter(IEnergyStorage storage) {
            this.storage = storage;
        }

        private static long saturatedAdd(long left, long right) {
            if (left < 0 || right < 0) throw new IllegalArgumentException("Energy amounts must not be negative");
            return right > Long.MAX_VALUE - left ? Long.MAX_VALUE : left + right;
        }

        /** State visible inside the current transaction, including staged operations. */
        private EnergyProjection project() {
            long pendingInsert = 0;
            long pendingExtractFromBase = 0;
            for (EnergyOperation operation : pending) {
                if (operation.extract) {
                    long fromPending = Math.min(operation.amount, pendingInsert);
                    pendingInsert -= fromPending;
                    pendingExtractFromBase = saturatedAdd(pendingExtractFromBase, operation.amount - fromPending);
                } else {
                    pendingInsert = saturatedAdd(pendingInsert, operation.amount);
                }
            }
            long base = Math.max(0, storage.getEnergyStored());
            long availableBase = Math.max(0, base - pendingExtractFromBase);
            return new EnergyProjection(availableBase, pendingInsert);
        }

        @Override
        public boolean supportsInsertion() {
            return storage.canReceive() && getAmount() < getCapacity();
        }

        @Override
        public long insert(long maxAmount, TransactionContext transaction) {
            if (maxAmount <= 0 || !storage.canReceive()) return 0;

            EnergyProjection projection = project();
            long capacity = Math.max(0, storage.getMaxEnergyStored());
            long room = Math.max(0, capacity - projection.total());
            int request = clampToInt(Math.min(maxAmount, room));
            if (request <= 0) return 0;

            // Forge simulation cannot see an earlier staged extraction. Keep
            // this conservative: accept only what the real capability confirms
            // now, while the projected capacity check prevents overfilling after
            // earlier staged insertions.
            int accepted = Math.min(request, Math.max(0, storage.receiveEnergy(request, true)));
            if (accepted <= 0) return 0;

            updateSnapshots(transaction);
            pending.add(new EnergyOperation(accepted, false));
            return accepted;
        }

        @Override
        public boolean supportsExtraction() {
            return storage.canExtract() && getAmount() > 0;
        }

        @Override
        public long extract(long maxAmount, TransactionContext transaction) {
            if (maxAmount <= 0 || !storage.canExtract()) return 0;

            EnergyProjection projection = project();
            int request = clampToInt(Math.min(maxAmount, projection.total()));
            if (request <= 0) return 0;

            // A staged insertion will execute before this extraction and is
            // therefore available even though the external simulation cannot
            // see it yet. The remainder must be accepted by the real handler.
            long fromPending = Math.min((long) request, projection.pendingInsert);
            int externalRequest = clampToInt(request - fromPending);
            int externalAvailable = clampToInt(projection.availableBase);
            int externalExtracted = 0;
            if (externalRequest > 0 && externalAvailable > 0) {
                int simulated = storage.extractEnergy(Math.min(externalRequest, externalAvailable), true);
                externalExtracted = Math.max(0, Math.min(externalRequest, simulated));
            }

            long extracted = fromPending + externalExtracted;
            if (extracted <= 0) return 0;
            updateSnapshots(transaction);
            pending.add(new EnergyOperation(extracted, true));
            return extracted;
        }

        @Override
        public long getAmount() {
            return project().total();
        }

        @Override
        public long getCapacity() {
            return Math.max(0, storage.getMaxEnergyStored());
        }

        @Override
        protected java.util.List<EnergyOperation> createSnapshot() {
            return new java.util.ArrayList<>(pending);
        }

        @Override
        protected void readSnapshot(java.util.List<EnergyOperation> snapshot) {
            pending.clear();
            pending.addAll(snapshot);
        }

        @Override
        protected void onFinalCommit() {
            // Forge IEnergyStorage has no transaction primitive. Replay the
            // exact staged order instead of collapsing to a net delta: a
            // discharge followed by a charge can differ from one net charge
            // when the external storage is full or rate-limited.
            for (EnergyOperation operation : pending) {
                int expected = clampToInt(operation.amount);
                int actual = operation.extract
                        ? storage.extractEnergy(expected, false)
                        : storage.receiveEnergy(expected, false);
                if (actual != expected) {
                    LOGGER.warn("Forge energy {} changed between simulation and commit: expected {}, got {}",
                            operation.extract ? "extraction" : "insertion", expected, actual);
                }
            }
            pending.clear();
        }
    }

    private static final class EnergyProjection {
        private final long availableBase;
        private final long pendingInsert;

        private EnergyProjection(long availableBase, long pendingInsert) {
            this.availableBase = availableBase;
            this.pendingInsert = pendingInsert;
        }

        private long total() {
            return saturatedAdd(availableBase, pendingInsert);
        }

        private static long saturatedAdd(long left, long right) {
            if (left < 0 || right < 0) throw new IllegalArgumentException("Energy amounts must not be negative");
            return right > Long.MAX_VALUE - left ? Long.MAX_VALUE : left + right;
        }
    }

    private static final class EnergyOperation {
        private final long amount;
        private final boolean extract;

        private EnergyOperation(long amount, boolean extract) {
            this.amount = amount;
            this.extract = extract;
        }
    }

    /**
     * A one-slot transaction-aware view over the original mutable ItemStack.
     * RebornCore item storage APIs require a mutable ContainerItemContext;
     * a constant context would read correctly but would not write battery NBT.
     */
    private static final class StackBackedItemStorage extends SingleStackStorage {
        private final ItemStack stack;

        private StackBackedItemStorage(ItemStack stack) {
            this.stack = stack;
        }

        @Override
        protected ItemStack getStack() {
            return stack;
        }

        @Override
        protected void setStack(ItemStack updated) {
            if (!updated.isEmpty() && updated.getItem() != stack.getItem()) {
                LOGGER.warn("Refusing to replace the item identity while applying an energy capability transaction");
                return;
            }
            stack.setCount(updated.getCount());
            stack.setNbt(updated.getNbt());
        }
    }

}
