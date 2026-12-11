package reborncore.forge.api.transfer.v1.item;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import reborncore.forge.api.transfer.v1.storage.Storage;
import reborncore.forge.api.transfer.v1.storage.StorageLookup;

public final class ItemStorage {
    private ItemStorage() {}
    public static final BlockLookup SIDED = new BlockLookup();
    public static final class BlockLookup extends StorageLookup<ItemVariant> {
        @Nullable public Storage<ItemVariant> find(World world, BlockPos pos, @Nullable Direction side) {
            BlockEntity be = world.getBlockEntity(pos);
            Storage<ItemVariant> custom = lookup(world, pos, world.getBlockState(pos), be, side);
            if (custom != null) return custom;
            if (be != null) {
                var handler = be.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER, side).resolve().orElse(null);
                if (handler != null) return new reborncore.forge.ForgeItemHandlerStorage(handler);
                // Some vanilla and older Forge block entities expose Inventory
                // without attaching an IItemHandler capability. Preserve the
                // original sided storage behavior for those containers.
                if (be instanceof Inventory inventory) return InventoryStorage.of(inventory, side);
            }
            return null;
        }
    }
}
