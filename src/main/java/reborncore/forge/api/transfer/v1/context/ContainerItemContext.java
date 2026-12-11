package reborncore.forge.api.transfer.v1.context;

import java.util.Collections;
import java.util.List;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import reborncore.forge.api.transfer.v1.item.ItemVariant;
import reborncore.forge.api.transfer.v1.item.PlayerInventoryStorage;
import reborncore.forge.api.transfer.v1.storage.Storage;
import reborncore.forge.api.transfer.v1.storage.base.SingleSlotStorage;
import reborncore.forge.api.transfer.v1.transaction.TransactionContext;
import reborncore.forge.api.transfer.v1.item.base.SingleStackStorage;

/** Context describing the container item slot and any overflow destinations. */
public interface ContainerItemContext {
    SingleSlotStorage<ItemVariant> getMainSlot();
    long insertOverflow(ItemVariant itemVariant, long maxAmount, TransactionContext transaction);
    default long insert(ItemVariant itemVariant, long maxAmount, TransactionContext transaction) {
        long inserted = getMainSlot().insert(itemVariant, maxAmount, transaction);
        if (inserted < maxAmount) inserted += insertOverflow(itemVariant, maxAmount - inserted, transaction);
        return inserted;
    }
    default List<SingleSlotStorage<ItemVariant>> getAdditionalSlots() { return Collections.emptyList(); }
    default <T> Storage<T> find(ItemStorageLookup<T> lookup) { return lookup.find(this); }

    @FunctionalInterface interface ItemStorageLookup<T> { Storage<T> find(ContainerItemContext context); }

    static ContainerItemContext ofSingleSlot(SingleSlotStorage<ItemVariant> slot) {
        return new ContainerItemContext() {
            @Override public SingleSlotStorage<ItemVariant> getMainSlot() { return slot; }
            @Override public long insertOverflow(ItemVariant item, long max, TransactionContext tx) { return 0; }
        };
    }

    static ContainerItemContext ofPlayerSlot(PlayerEntity player, SingleSlotStorage<ItemVariant> slot) {
        return new ContainerItemContext() {
            @Override public SingleSlotStorage<ItemVariant> getMainSlot() { return slot; }
            @Override public long insertOverflow(ItemVariant item, long max, TransactionContext tx) {
                return PlayerInventoryStorage.of(player).insert(item, max, tx);
            }
            @Override public List<SingleSlotStorage<ItemVariant>> getAdditionalSlots() { return PlayerInventoryStorage.of(player).getSlots(); }
        };
    }

    static ContainerItemContext withConstant(ItemStack stack) {
        ItemStack immutable = stack == null ? ItemStack.EMPTY : stack.copy();
        SingleStackStorage slot = new SingleStackStorage() {
            @Override protected ItemStack getStack() { return immutable; }
            @Override protected void setStack(ItemStack updated) { /* constant view: no mutations */ }
            @Override public long insert(ItemVariant resource, long max, TransactionContext tx) { return 0; }
            @Override public long extract(ItemVariant resource, long max, TransactionContext tx) { return 0; }
        };
        return ofSingleSlot(slot);
    }
}
