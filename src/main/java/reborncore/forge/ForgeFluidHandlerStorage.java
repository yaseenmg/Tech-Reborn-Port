package reborncore.forge;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reborncore.forge.api.transfer.v1.fluid.FluidVariant;
import reborncore.common.fluid.RebornFluidConstants;
import reborncore.forge.api.transfer.v1.storage.Storage;
import reborncore.forge.api.transfer.v1.storage.StorageView;
import reborncore.forge.api.transfer.v1.transaction.TransactionContext;
import reborncore.forge.api.transfer.v1.transaction.base.SnapshotParticipant;

/**
 * Transaction-staged view of a Forge IFluidHandler capability.
 *
 * <p>Forge handlers do not provide Transfer-style transactions. Operations are
 * simulated and staged here, then applied in order on final transaction
 * commit. Views are grouped by FluidVariant because Forge's generic drain
 * method is handler-wide rather than tank-specific.</p>
 */
public final class ForgeFluidHandlerStorage extends SnapshotParticipant<List<ForgeFluidHandlerStorage.Operation>> implements Storage<FluidVariant> {
    private static final Logger LOGGER = LoggerFactory.getLogger("reborncore/forge-fluid-storage");

    private final IFluidHandler handler;
    private final Runnable afterCommit;
    private final List<Operation> pending = new ArrayList<>();

    public ForgeFluidHandlerStorage(IFluidHandler handler) {
        this(handler, null);
    }

    public ForgeFluidHandlerStorage(IFluidHandler handler, @org.jetbrains.annotations.Nullable Runnable afterCommit) {
        this.handler = handler;
        this.afterCommit = afterCommit;
    }

    private static FluidStack toForge(FluidVariant variant, long amount) {
        if (variant == null || variant.isBlank() || amount <= 0) return FluidStack.EMPTY;
        int millibuckets = ForgeFluidUnitConversion.toForgeAmount(amount);
        if (millibuckets <= 0) return FluidStack.EMPTY;
        FluidStack stack = new FluidStack(variant.getFluid(), millibuckets);
        if (variant.getNbt() != null) stack.setTag(variant.getNbt());
        return stack;
    }

    private static FluidVariant fromForge(FluidStack stack) {
        return stack == null || stack.isEmpty()
                ? FluidVariant.blank()
                : FluidVariant.of(stack.getFluid(), stack.getTag());
    }

    private static long saturatedAdd(long left, long right) {
        if (left < 0 || right < 0) throw new IllegalArgumentException("Fluid amounts must not be negative");
        if (right > Long.MAX_VALUE - left) return Long.MAX_VALUE;
        return left + right;
    }

    private long baseAmount(FluidVariant variant) {
        long amount = 0;
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            FluidStack stack = handler.getFluidInTank(tank);
            if (!stack.isEmpty() && fromForge(stack).equals(variant)) {
                amount = saturatedAdd(amount, ForgeFluidUnitConversion.fromForge(stack));
            }
        }
        return amount;
    }

    /** Current amount after replaying the staged operations for this variant. */
    private Projection project(FluidVariant variant) {
        long pendingInsert = 0;
        long pendingExtractFromBase = 0;
        for (Operation operation : pending) {
            if (!operation.variant.equals(variant)) continue;
            if (operation.extract) {
                long fromPending = Math.min(operation.amount, pendingInsert);
                pendingInsert -= fromPending;
                pendingExtractFromBase = saturatedAdd(pendingExtractFromBase, operation.amount - fromPending);
            } else {
                pendingInsert = saturatedAdd(pendingInsert, operation.amount);
            }
        }
        long availableBase = Math.max(0, baseAmount(variant) - pendingExtractFromBase);
        return new Projection(availableBase, pendingInsert);
    }

    private long capacityFor(FluidVariant variant) {
        long capacity = 0;
        FluidStack probe = toForge(variant, RebornFluidConstants.DROPLETS_PER_MILLIBUCKET);
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            FluidStack current = handler.getFluidInTank(tank);
            if ((current.isEmpty() || fromForge(current).equals(variant)) && handler.isFluidValid(tank, probe)) {
                capacity = saturatedAdd(capacity, ForgeFluidUnitConversion.fromForgeMillibuckets(
                        Math.max(0, handler.getTankCapacity(tank))));
            }
        }
        return capacity;
    }

    /**
     * Reserve empty tanks shared by this variant and other variants already
     * staged for insertion in the same transaction. Forge's simulated fill
     * cannot see pending fills, so without this reservation two different
     * fluids could both be reported as accepted into the same still-empty tank.
     *
     * <p>Only the part of a pending foreign-variant insertion which cannot fit
     * in its own currently occupied matching tanks reserves shared empty
     * capacity. The reservation is conservative because IFluidHandler does not
     * expose the tank selected by its fill simulation.</p>
     */
    private long capacityReservedByOtherVariants(FluidVariant target) {
        FluidStack targetProbe = toForge(target, RebornFluidConstants.DROPLETS_PER_MILLIBUCKET);
        long targetEmptyCapacity = 0;
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            if (handler.getFluidInTank(tank).isEmpty()
                    && handler.isFluidValid(tank, targetProbe)) {
                targetEmptyCapacity = saturatedAdd(targetEmptyCapacity,
                        ForgeFluidUnitConversion.fromForgeMillibuckets(Math.max(0, handler.getTankCapacity(tank))));
            }
        }
        if (targetEmptyCapacity == 0) return 0;

        Set<FluidVariant> stagedVariants = new LinkedHashSet<>();
        for (Operation operation : pending) {
            if (!operation.extract && !operation.variant.equals(target)) {
                stagedVariants.add(operation.variant);
            }
        }

        long reserved = 0;
        for (FluidVariant staged : stagedVariants) {
            Projection stagedProjection = project(staged);
            long demand = stagedProjection.pendingInsert;
            if (demand <= 0) continue;

            long matchingOccupiedRoom = 0;
            long sharedEmptyRoom = 0;
            FluidStack stagedProbe = toForge(staged, RebornFluidConstants.DROPLETS_PER_MILLIBUCKET);
            for (int tank = 0; tank < handler.getTanks(); tank++) {
                FluidStack current = handler.getFluidInTank(tank);
                long tankCapacity = Math.max(0, handler.getTankCapacity(tank));
                if (!current.isEmpty() && fromForge(current).equals(staged)
                        && handler.isFluidValid(tank, stagedProbe)) {
                    matchingOccupiedRoom = saturatedAdd(matchingOccupiedRoom,
                            ForgeFluidUnitConversion.fromForgeMillibuckets(Math.max(0, tankCapacity - current.getAmount())));
                } else if (current.isEmpty() && handler.isFluidValid(tank, stagedProbe)
                        && handler.isFluidValid(tank, targetProbe)) {
                    sharedEmptyRoom = saturatedAdd(sharedEmptyRoom,
                            ForgeFluidUnitConversion.fromForgeMillibuckets(tankCapacity));
                }
            }

            long overflow = Math.max(0, demand - matchingOccupiedRoom);
            reserved = Math.min(targetEmptyCapacity,
                    saturatedAdd(reserved, Math.min(overflow, sharedEmptyRoom)));
            if (reserved >= targetEmptyCapacity) return targetEmptyCapacity;
        }
        return reserved;
    }

    @Override
    public long insert(FluidVariant resource, long maxAmount, TransactionContext transaction) {
        if (resource == null || resource.isBlank() || maxAmount <= 0) return 0;

        Projection projected = project(resource);
        long room = capacityFor(resource) - projected.total();
        if (room <= 0) return 0;
        room = Math.max(0, room - capacityReservedByOtherVariants(resource));
        long requestedDroplets = ForgeFluidUnitConversion.roundDownToForgeUnit(Math.min(maxAmount, room));
        int request = ForgeFluidUnitConversion.toForgeAmount(requestedDroplets);
        if (request <= 0) return 0;

        int accepted = Math.max(0, Math.min(request,
                handler.fill(toForge(resource, requestedDroplets), IFluidHandler.FluidAction.SIMULATE)));
        long acceptedDroplets = ForgeFluidUnitConversion.fromForgeMillibuckets(accepted);
        if (acceptedDroplets <= 0) return 0;

        updateSnapshots(transaction);
        pending.add(new Operation(resource, acceptedDroplets, false));
        return acceptedDroplets;
    }

    @Override
    public long extract(FluidVariant resource, long maxAmount, TransactionContext transaction) {
        if (resource == null || resource.isBlank() || maxAmount <= 0) return 0;

        Projection projected = project(resource);
        long request = ForgeFluidUnitConversion.roundDownToForgeUnit(Math.min(maxAmount, projected.total()));
        if (request <= 0) return 0;

        // Pending insertions will exist by the time this operation is replayed.
        // Only the part drawn from the real handler must pass Forge simulation.
        long fromPending = ForgeFluidUnitConversion.roundDownToForgeUnit(Math.min(request, projected.pendingInsert));
        long externalRequestDroplets = Math.max(0, request - fromPending);
        int externalRequest = ForgeFluidUnitConversion.toForgeAmount(externalRequestDroplets);
        int externalAvailable = ForgeFluidUnitConversion.toForgeAmount(projected.availableBase);
        long externalSimulatedDroplets = 0;
        if (externalRequest > 0 && externalAvailable > 0) {
            FluidStack simulated = handler.drain(toForge(resource,
                    ForgeFluidUnitConversion.fromForgeMillibuckets(Math.min(externalRequest, externalAvailable))),
                    IFluidHandler.FluidAction.SIMULATE);
            if (!simulated.isEmpty() && fromForge(simulated).equals(resource)) {
                externalSimulatedDroplets = ForgeFluidUnitConversion.fromForge(simulated);
                externalSimulatedDroplets = Math.min(externalRequestDroplets, externalSimulatedDroplets);
            }
        }

        long extracted = saturatedAdd(fromPending, externalSimulatedDroplets);
        if (extracted <= 0) return 0;
        updateSnapshots(transaction);
        pending.add(new Operation(resource, extracted, true));
        return extracted;
    }

    @Override
    public Iterator<StorageView<FluidVariant>> iterator() {
        Set<FluidVariant> variants = new LinkedHashSet<>();
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            FluidVariant variant = fromForge(handler.getFluidInTank(tank));
            if (!variant.isBlank()) variants.add(variant);
        }
        for (Operation operation : pending) {
            if (!operation.extract) variants.add(operation.variant);
        }

        List<StorageView<FluidVariant>> views = new ArrayList<>();
        for (FluidVariant variant : variants) {
            views.add(new StorageView<>() {
                @Override public boolean isResourceBlank() { return project(variant).total() <= 0; }
                @Override public FluidVariant getResource() {
                    return isResourceBlank() ? FluidVariant.blank() : variant;
                }
                @Override public long getAmount() { return project(variant).total(); }
                @Override public long getCapacity() { return capacityFor(variant); }
                @Override public long extract(FluidVariant requested, long max, TransactionContext transaction) {
                    if (!variant.equals(requested)) return 0;
                    return ForgeFluidHandlerStorage.this.extract(variant, max, transaction);
                }
            });
        }

        if (views.isEmpty()) {
            long emptyCapacity = 0;
            for (int tank = 0; tank < handler.getTanks(); tank++) {
                if (handler.getFluidInTank(tank).isEmpty()) {
                    emptyCapacity = saturatedAdd(emptyCapacity, ForgeFluidUnitConversion.fromForgeMillibuckets(
                            Math.max(0, handler.getTankCapacity(tank))));
                }
            }
            final long capacity = emptyCapacity;
            views.add(new StorageView<>() {
                @Override public boolean isResourceBlank() { return true; }
                @Override public FluidVariant getResource() { return FluidVariant.blank(); }
                @Override public long getAmount() { return 0; }
                @Override public long getCapacity() { return capacity; }
                @Override public long extract(FluidVariant variant, long max, TransactionContext transaction) { return 0; }
            });
        }
        return views.iterator();
    }

    @Override protected List<Operation> createSnapshot() { return new ArrayList<>(pending); }

    @Override protected void readSnapshot(List<Operation> snapshot) {
        pending.clear();
        pending.addAll(snapshot);
    }

    @Override
    protected void onFinalCommit() {
        for (Operation operation : pending) {
            FluidStack stack = toForge(operation.variant, operation.amount);
            if (operation.extract) {
                FluidStack actual = handler.drain(stack, IFluidHandler.FluidAction.EXECUTE);
                long actualDroplets = ForgeFluidUnitConversion.fromForge(actual);
                if (actual.isEmpty() || !fromForge(actual).equals(operation.variant)
                        || actualDroplets != operation.amount) {
                    LOGGER.warn("Forge fluid extraction changed between simulation and commit: expected {} droplets ({} mB) of {}, got {} droplets ({} mB) of {}",
                            operation.amount, ForgeFluidUnitConversion.toForgeMillibuckets(operation.amount),
                            operation.variant, actualDroplets, actual.getAmount(), fromForge(actual));
                }
            } else {
                int actual = handler.fill(stack, IFluidHandler.FluidAction.EXECUTE);
                long actualDroplets = ForgeFluidUnitConversion.fromForgeMillibuckets(actual);
                if (actualDroplets != operation.amount) {
                    LOGGER.warn("Forge fluid insertion changed between simulation and commit: expected {} droplets ({} mB) of {}, got {} droplets ({} mB)",
                            operation.amount, ForgeFluidUnitConversion.toForgeMillibuckets(operation.amount),
                            operation.variant, actualDroplets, actual);
                }
            }
        }
        pending.clear();
        if (afterCommit != null) {
            afterCommit.run();
        }
    }

    private static final class Projection {
        final long availableBase;
        final long pendingInsert;

        Projection(long availableBase, long pendingInsert) {
            this.availableBase = availableBase;
            this.pendingInsert = pendingInsert;
        }

        long total() { return saturatedAdd(availableBase, pendingInsert); }
    }

    public static final class Operation {
        final FluidVariant variant;
        final long amount;
        final boolean extract;

        Operation(FluidVariant variant, long amount, boolean extract) {
            this.variant = variant;
            this.amount = amount;
            this.extract = extract;
        }
    }
}
