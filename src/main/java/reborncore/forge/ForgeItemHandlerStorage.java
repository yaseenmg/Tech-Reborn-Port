package reborncore.forge;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reborncore.forge.api.transfer.v1.item.ItemVariant;
import reborncore.forge.api.transfer.v1.storage.Storage;
import reborncore.forge.api.transfer.v1.storage.StorageView;
import reborncore.forge.api.transfer.v1.transaction.TransactionContext;
import reborncore.forge.api.transfer.v1.transaction.base.SnapshotParticipant;

/**
 * Transaction-staged view of a third-party Forge IItemHandler capability.
 *
 * <p>Operations are checked with the handler's simulation methods and staged
 * until the outer RebornCore transaction commits. Pending operations are
 * reflected in storage views so repeated calls in one transaction do not see
 * stale slot contents.</p>
 */
public final class ForgeItemHandlerStorage extends SnapshotParticipant<List<ForgeItemHandlerStorage.Operation>> implements Storage<ItemVariant> {
    private static final Logger LOGGER = LoggerFactory.getLogger("reborncore/forge-item-storage");

    private final IItemHandler handler;
    private final List<Operation> pending = new ArrayList<>();

    private static long saturatedAdd(long left, long right) {
        if (left < 0 || right < 0) throw new IllegalArgumentException("Item amounts must not be negative");
        return right > Long.MAX_VALUE - left ? Long.MAX_VALUE : left + right;
    }

    public ForgeItemHandlerStorage(IItemHandler handler) {
        this.handler = handler;
    }

    @Override
    public long insert(ItemVariant resource, long maxAmount, TransactionContext transaction) {
        if (resource == null || resource.isBlank() || maxAmount <= 0) return 0;

        List<ItemStack> projected = projected();
        long remaining = maxAmount;
        List<Operation> planned = new ArrayList<>();
        for (int slot = 0; slot < handler.getSlots() && remaining > 0; slot++) {
            ItemStack current = projected.get(slot);
            if (!current.isEmpty() && !ItemVariant.of(current).equals(resource)) continue;
            if (!handler.isItemValid(slot, resource.toStack())) continue;

            int limit = Math.min(handler.getSlotLimit(slot), resource.getItem().getMaxCount());
            int room = Math.max(0, limit - (current.isEmpty() ? 0 : current.getCount()));
            int candidate = (int) Math.min(Math.min(remaining, Integer.MAX_VALUE), room);
            if (candidate <= 0) continue;

            // Let custom handlers apply their own insertion restrictions too.
            int accepted;
            ItemStack actual = handler.getStackInSlot(slot);
            if (current.isEmpty() && !actual.isEmpty()) {
                // An earlier staged extraction makes this slot look empty only
                // inside our transaction. The third-party handler still sees
                // the old stack, so its simulation cannot validate insertion
                // into the future empty slot. Do not assume isItemValid() is
                // the handler's complete policy: accepting here could report a
                // successful transfer that the handler rejects at commit.
                // The caller can retry after the extraction transaction commits.
                continue;
            }

            ItemStack remainder = handler.insertItem(slot, resource.toStack(candidate), true);
            accepted = Math.max(0, candidate - (remainder.isEmpty() ? 0 : remainder.getCount()));
            if (accepted <= 0) continue;

            planned.add(new Operation(slot, resource, accepted, false));
            if (current.isEmpty()) projected.set(slot, resource.toStack(accepted));
            else current.increment(accepted);
            remaining -= accepted;
        }

        long inserted = maxAmount - remaining;
        if (inserted > 0) {
            updateSnapshots(transaction);
            pending.addAll(planned);
        }
        return inserted;
    }

    @Override
    public long extract(ItemVariant resource, long maxAmount, TransactionContext transaction) {
        if (resource == null || resource.isBlank() || maxAmount <= 0) return 0;

        long remaining = maxAmount;
        long extracted = 0;
        List<ItemStack> projected = projected();
        for (int slot = 0; slot < projected.size() && remaining > 0; slot++) {
            ItemStack current = projected.get(slot);
            if (current.isEmpty() || !ItemVariant.of(current).equals(resource)) continue;
            long amount = extractFromSlot(slot, resource, remaining, transaction);
            extracted += amount;
            remaining -= amount;
            projected = projected();
        }
        return extracted;
    }

    private long extractFromSlot(int slot, ItemVariant resource, long maxAmount, TransactionContext transaction) {
        if (maxAmount <= 0) return 0;

        ItemStack base = handler.getStackInSlot(slot);
        ItemVariant baseVariant = ItemVariant.of(base);
        ItemVariant projectedVariant = baseVariant;
        long baseAvailable = base.isEmpty() ? 0 : base.getCount();
        long pendingInsert = 0;

        // Replay this slot's staged operations, keeping track of which items
        // exist only virtually and which are still present in the real handler.
        // This is necessary for extract-old/insert-new/extract-new sequences.
        for (Operation operation : pending) {
            if (operation.slot != slot) continue;
            if (operation.extract) {
                if (!projectedVariant.equals(operation.variant)) continue;
                long fromPending = Math.min(operation.amount, pendingInsert);
                pendingInsert -= fromPending;
                long fromBase = operation.amount - fromPending;
                if (baseVariant.equals(operation.variant)) {
                    baseAvailable = Math.max(0, baseAvailable - fromBase);
                }
                if (pendingInsert == 0 && baseAvailable == 0) {
                    projectedVariant = ItemVariant.blank();
                }
            } else {
                if (projectedVariant.isBlank()) {
                    projectedVariant = operation.variant;
                    pendingInsert = operation.amount;
                } else if (projectedVariant.equals(operation.variant)) {
                    pendingInsert = saturatedAdd(pendingInsert, operation.amount);
                }
            }
        }

        if (!projectedVariant.equals(resource)) return 0;
        long projectedAvailable = saturatedAdd(baseAvailable, pendingInsert);
        long request = Math.min(maxAmount, projectedAvailable);
        if (request <= 0) return 0;

        long fromPending = Math.min(request, pendingInsert);
        int externalRequest = (int) Math.min(Integer.MAX_VALUE, request - fromPending);
        int externalAvailable = (int) Math.min(Integer.MAX_VALUE, baseAvailable);
        int externalExtracted = 0;
        if (externalRequest > 0 && externalAvailable > 0) {
            ItemStack simulated = handler.extractItem(slot, Math.min(externalRequest, externalAvailable), true);
            if (!simulated.isEmpty() && ItemVariant.of(simulated).equals(resource)) {
                externalExtracted = Math.min(externalRequest, Math.min(externalAvailable, simulated.getCount()));
            }
        }

        long accepted = saturatedAdd(fromPending, externalExtracted);
        if (accepted <= 0) return 0;
        updateSnapshots(transaction);
        pending.add(new Operation(slot, resource, accepted, true));
        return accepted;
    }

    private List<ItemStack> projected() {
        List<ItemStack> result = new ArrayList<>(handler.getSlots());
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            result.add(handler.getStackInSlot(slot).copy());
        }

        for (Operation operation : pending) {
            ItemStack current = result.get(operation.slot);
            if (operation.extract) {
                if (!current.isEmpty() && ItemVariant.of(current).equals(operation.variant)) {
                    current.decrement((int) Math.min(operation.amount, current.getCount()));
                    if (current.isEmpty()) result.set(operation.slot, ItemStack.EMPTY);
                }
            } else if (current.isEmpty()) {
                result.set(operation.slot, operation.variant.toStack((int) Math.min(Integer.MAX_VALUE, operation.amount)));
            } else if (ItemVariant.of(current).equals(operation.variant)) {
                current.increment((int) Math.min(Integer.MAX_VALUE, operation.amount));
            }
        }
        return result;
    }

    @Override
    public Iterator<StorageView<ItemVariant>> iterator() {
        List<StorageView<ItemVariant>> views = new ArrayList<>();
        int slotCount = handler.getSlots();
        for (int slot = 0; slot < slotCount; slot++) {
            final int slotIndex = slot;
            views.add(new StorageView<>() {
                @Override public boolean isResourceBlank() { return projectedStack().isEmpty(); }
                @Override public ItemVariant getResource() { return ItemVariant.of(projectedStack()); }
                @Override public long getAmount() { return projectedStack().getCount(); }
                @Override public long getCapacity() {
                    ItemStack stack = projectedStack();
                    int itemLimit = stack.isEmpty() ? 64 : stack.getMaxCount();
                    return Math.min(handler.getSlotLimit(slotIndex), itemLimit);
                }
                @Override public long extract(ItemVariant resource, long maxAmount, TransactionContext transaction) {
                    if (resource == null || resource.isBlank()) return 0;
                    ItemStack stack = projectedStack();
                    if (stack.isEmpty() || !ItemVariant.of(stack).equals(resource)) return 0;
                    return extractFromSlot(slotIndex, resource, maxAmount, transaction);
                }
                private ItemStack projectedStack() { return ForgeItemHandlerStorage.this.projected().get(slotIndex); }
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
            int amount = (int) Math.min(Integer.MAX_VALUE, operation.amount);
            if (operation.extract) {
                ItemStack actual = handler.extractItem(operation.slot, amount, false);
                int extracted = actual.isEmpty() ? 0 : actual.getCount();
                if (extracted != amount || (!actual.isEmpty() && !ItemVariant.of(actual).equals(operation.variant))) {
                    LOGGER.warn("Forge item extraction changed between simulation and commit: expected {} of {} from slot {}, got {} of {}",
                            amount, operation.variant, operation.slot, extracted, ItemVariant.of(actual));
                }
            } else {
                ItemStack remainder = handler.insertItem(operation.slot, operation.variant.toStack(amount), false);
                int inserted = amount - (remainder.isEmpty() ? 0 : remainder.getCount());
                if (inserted != amount) {
                    LOGGER.warn("Forge item insertion changed between simulation and commit: expected {} of {} into slot {}, inserted {}",
                            amount, operation.variant, operation.slot, inserted);
                }
            }
        }
        pending.clear();
    }

    public static final class Operation {
        final int slot;
        final ItemVariant variant;
        final long amount;
        final boolean extract;

        Operation(int slot, ItemVariant variant, long amount, boolean extract) {
            this.slot = slot;
            this.variant = variant;
            this.amount = amount;
            this.extract = extract;
        }
    }
}
