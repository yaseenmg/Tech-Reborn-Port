package reborncore.forge.api.transfer.v1.item;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import reborncore.forge.api.transfer.v1.item.base.SingleStackStorage;
import reborncore.forge.api.transfer.v1.storage.SlottedStorage;
import reborncore.forge.api.transfer.v1.storage.StorageView;
import reborncore.forge.api.transfer.v1.storage.base.SingleSlotStorage;
import reborncore.forge.api.transfer.v1.transaction.TransactionContext;

public final class PlayerInventoryStorage implements SlottedStorage<ItemVariant> {
    private final PlayerEntity player;
    private final List<SingleSlotStorage<ItemVariant>> slots;
    private PlayerInventoryStorage(PlayerEntity player) {
        this.player = player;
        PlayerInventory inv = player.getInventory();
        List<SingleSlotStorage<ItemVariant>> list = new ArrayList<>(inv.size());
        for (int i = 0; i < inv.size(); i++) {
            final int slot = i;
            list.add(new SingleStackStorage() {
                @Override protected ItemStack getStack() { return inv.getStack(slot); }
                @Override protected void setStack(ItemStack stack) { inv.setStack(slot, stack); inv.markDirty(); }
            });
        }
        slots = Collections.unmodifiableList(list);
    }
    public static PlayerInventoryStorage of(PlayerEntity player) { return new PlayerInventoryStorage(player); }
    public PlayerEntity getPlayer() { return player; }
    @Override public List<SingleSlotStorage<ItemVariant>> getSlots() { return slots; }
    @Override public long insert(ItemVariant resource, long maxAmount, TransactionContext tx) {
        long remaining=maxAmount; for (var s:slots) { if (remaining<=0) break; remaining-=s.insert(resource,remaining,tx); } return maxAmount-remaining;
    }
    @Override public long extract(ItemVariant resource, long maxAmount, TransactionContext tx) {
        long remaining=maxAmount; for (var s:slots) { if (remaining<=0) break; remaining-=s.extract(resource,remaining,tx); } return maxAmount-remaining;
    }
    @Override public java.util.Iterator<StorageView<ItemVariant>> iterator() { return slots.stream().map(s -> (StorageView<ItemVariant>)s).iterator(); }
}
