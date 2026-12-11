package reborncore.forge.api.transfer.v1.storage;

import java.util.List;
import reborncore.forge.api.transfer.v1.storage.base.SingleSlotStorage;

public interface SlottedStorage<T> extends Storage<T> {
    List<SingleSlotStorage<T>> getSlots();
    default SingleSlotStorage<T> getSlot(int slot) { return getSlots().get(slot); }
}
