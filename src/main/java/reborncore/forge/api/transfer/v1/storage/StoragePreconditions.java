package reborncore.forge.api.transfer.v1.storage;

import reborncore.forge.api.transfer.v1.fluid.FluidVariant;
import reborncore.forge.api.transfer.v1.item.ItemVariant;

public final class StoragePreconditions {
    private StoragePreconditions() {}
    public static void notNegative(long amount) {
        if (amount < 0) throw new IllegalArgumentException("Amount must not be negative: " + amount);
    }
    public static void notBlankNotNegative(Object resource, long amount) {
        notNegative(amount);
        boolean blank = resource == null || (resource instanceof ItemVariant item && item.isBlank())
            || (resource instanceof FluidVariant fluid && fluid.isBlank());
        if (blank) throw new IllegalArgumentException("Resource must not be blank");
    }
}
