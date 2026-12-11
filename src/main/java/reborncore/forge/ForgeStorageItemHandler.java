package reborncore.forge;

import net.minecraft.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import reborncore.forge.api.transfer.v1.item.ItemVariant;
import reborncore.forge.api.transfer.v1.storage.SlottedStorage;
import reborncore.forge.api.transfer.v1.storage.base.SingleSlotStorage;
import reborncore.forge.api.transfer.v1.transaction.Transaction;

/** Exposes RebornCore's slotted item storage through Forge's IItemHandler API. */
public final class ForgeStorageItemHandler implements IItemHandler {
    private final SlottedStorage<ItemVariant> storage;

    public ForgeStorageItemHandler(SlottedStorage<ItemVariant> storage) {
        this.storage = storage;
    }

    private SingleSlotStorage<ItemVariant> slot(int index) {
        return storage.getSlot(index);
    }

    private static int clampToInt(long value) {
        if (value <= 0) return 0;
        return value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) value;
    }

    @Override
    public int getSlots() {
        return storage.getSlots().size();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        SingleSlotStorage<ItemVariant> view = slot(slot);
        ItemVariant resource = view.getResource();
        return resource == null || resource.isBlank() ? ItemStack.EMPTY : resource.toStack(clampToInt(view.getAmount()));
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack == null || stack.isEmpty()) return ItemStack.EMPTY;

        long inserted;
        try (Transaction transaction = Transaction.openOuter()) {
            inserted = slot(slot).insert(ItemVariant.of(stack), stack.getCount(), transaction);
            if (!simulate && inserted > 0) transaction.commit();
        }

        int accepted = Math.min(stack.getCount(), clampToInt(inserted));
        if (accepted <= 0) return stack;
        if (accepted >= stack.getCount()) return ItemStack.EMPTY;
        ItemStack remainder = stack.copy();
        remainder.decrement(accepted);
        return remainder;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (amount <= 0) return ItemStack.EMPTY;

        SingleSlotStorage<ItemVariant> view = slot(slot);
        ItemVariant resource = view.getResource();
        if (resource == null || resource.isBlank()) return ItemStack.EMPTY;

        long extracted;
        try (Transaction transaction = Transaction.openOuter()) {
            extracted = view.extract(resource, amount, transaction);
            if (!simulate && extracted > 0) transaction.commit();
        }

        int stackLimit = resource.getItem().getMaxCount();
        return resource.toStack(clampToInt(Math.min(Math.min(amount, extracted), stackLimit)));
    }

    @Override
    public int getSlotLimit(int slot) {
        return clampToInt(slot(slot).getCapacity());
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;

        // Use the storage's own rules (including sided/configured restrictions)
        // without committing any change. This avoids claiming that a filtered
        // slot accepts an item just because it has free capacity.
        try (Transaction transaction = Transaction.openOuter()) {
            return slot(slot).insert(ItemVariant.of(stack), stack.getCount(), transaction) > 0;
        }
    }
}
