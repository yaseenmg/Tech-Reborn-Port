package reborncore.forge.api.transfer.v1.storage.base;

import java.util.Collections;
import java.util.Iterator;
import reborncore.forge.api.transfer.v1.storage.Storage;
import reborncore.forge.api.transfer.v1.storage.StorageView;

public interface SingleSlotStorage<T> extends Storage<T>, StorageView<T> {
    @Override
    default Iterator<StorageView<T>> iterator() {
        return Collections.<StorageView<T>>singleton(this).iterator();
    }
}
