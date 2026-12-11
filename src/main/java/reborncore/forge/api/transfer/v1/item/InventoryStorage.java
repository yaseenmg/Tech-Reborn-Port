package reborncore.forge.api.transfer.v1.item;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Direction;
import org.jetbrains.annotations.Nullable;
import reborncore.forge.api.transfer.v1.item.base.SingleStackStorage;
import reborncore.forge.api.transfer.v1.storage.SlottedStorage;
import reborncore.forge.api.transfer.v1.storage.StorageView;
import reborncore.forge.api.transfer.v1.storage.base.SingleSlotStorage;
import reborncore.forge.api.transfer.v1.transaction.TransactionContext;

/** Transactional slotted view over a vanilla Inventory. */
public final class InventoryStorage implements SlottedStorage<ItemVariant> {
    private final Inventory inventory;
    private final Direction side;
    private final List<SingleSlotStorage<ItemVariant>> slots;

    private InventoryStorage(Inventory inventory, @Nullable Direction side) {
        this.inventory = inventory;
        this.side = side;
        List<SingleSlotStorage<ItemVariant>> list = new ArrayList<>(inventory.size());
        for (int i = 0; i < inventory.size(); i++) {
            final int slot = i;
            list.add(new SingleStackStorage() {
                @Override protected ItemStack getStack() { return InventoryStorage.this.inventory.getStack(slot); }
                @Override protected void setStack(ItemStack stack) {
                    InventoryStorage.this.inventory.setStack(slot, stack);
                    InventoryStorage.this.inventory.markDirty();
                }
                @Override protected boolean canInsert(ItemVariant variant) {
                    if (!isSlotAccessible(slot)) return false;
                    ItemStack stack = variant.toStack();
                    if (!InventoryStorage.this.inventory.isValid(slot, stack)) return false;
                    return !(InventoryStorage.this.inventory instanceof SidedInventory sided)
                            || InventoryStorage.this.side == null
                            || sided.canInsert(slot, stack, InventoryStorage.this.side);
                }
                @Override protected boolean canExtract(ItemVariant variant) {
                    if (!isSlotAccessible(slot)) return false;
                    if (!(InventoryStorage.this.inventory instanceof SidedInventory sided)
                            || InventoryStorage.this.side == null) return true;
                    return sided.canExtract(slot, InventoryStorage.this.inventory.getStack(slot), InventoryStorage.this.side);
                }
                @Override protected int getCapacity(ItemVariant variant) {
                    if (!isSlotAccessible(slot)) return 0;
                    return Math.min(super.getCapacity(variant), InventoryStorage.this.inventory.getMaxCountPerStack());
                }
            });
        }
        this.slots = Collections.unmodifiableList(list);
    }

    private boolean isSlotAccessible(int slot) {
        if (side == null || !(inventory instanceof SidedInventory sided)) return true;
        for (int accessible : sided.getAvailableSlots(side)) {
            if (accessible == slot) return true;
        }
        return false;
    }

    public static InventoryStorage of(Inventory inventory, @Nullable Direction side) { return new InventoryStorage(inventory, side); }
    @Override public List<SingleSlotStorage<ItemVariant>> getSlots() { return slots; }
    @Override public boolean supportsInsertion() { return true; }
    @Override public boolean supportsExtraction() { return true; }

    @Override public long insert(ItemVariant resource, long maxAmount, TransactionContext transaction) {
        long remaining = maxAmount;
        for (SingleSlotStorage<ItemVariant> slot : slots) {
            if (remaining <= 0) break;
            remaining -= slot.insert(resource, remaining, transaction);
        }
        return maxAmount - remaining;
    }

    @Override public long extract(ItemVariant resource, long maxAmount, TransactionContext transaction) {
        long remaining = maxAmount;
        for (SingleSlotStorage<ItemVariant> slot : slots) {
            if (remaining <= 0) break;
            remaining -= slot.extract(resource, remaining, transaction);
        }
        return maxAmount - remaining;
    }

    @Override public java.util.Iterator<StorageView<ItemVariant>> iterator() {
        return slots.stream().map(s -> (StorageView<ItemVariant>) s).iterator();
    }
}
