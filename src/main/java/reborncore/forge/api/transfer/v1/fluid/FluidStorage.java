package reborncore.forge.api.transfer.v1.fluid;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import reborncore.forge.api.transfer.v1.context.ContainerItemContext;
import reborncore.forge.api.transfer.v1.storage.Storage;
import reborncore.forge.api.transfer.v1.storage.StorageLookup;
import reborncore.forge.api.transfer.v1.item.base.SingleStackStorage;

public final class FluidStorage {
    private FluidStorage() {}
    public static final ItemLookup ITEM = new ItemLookup();
    public static final BlockLookup SIDED = new BlockLookup();

    public static final class ItemLookup implements ContainerItemContext.ItemStorageLookup<FluidVariant> {
        @FunctionalInterface public interface Factory { Storage<FluidVariant> create(ItemStack stack, ContainerItemContext context); }
        private final java.util.Map<Item, Factory> factories = new java.util.IdentityHashMap<>();
        private final List<Factory> fallbacks = new ArrayList<>();
        public void registerForItems(BiFunction<ItemStack, ContainerItemContext, Storage<FluidVariant>> factory, Item... items) {
            for (Item item : items) factories.put(item, factory::apply);
        }
        public void registerFallback(Factory factory) { fallbacks.add(factory); }
        @Override @Nullable public Storage<FluidVariant> find(ContainerItemContext context) {
            ItemStack stack = context.getMainSlot() instanceof SingleStackStorage mutableSlot
                    ? mutableSlot.getStackReference() : context.getMainSlot().getResource().toStack();
            if (stack.isEmpty()) return null;
            Factory factory = factories.get(stack.getItem());
            if (factory != null) {
                Storage<FluidVariant> result = factory.create(stack, context);
                if (result != null) return result;
            }
            for (Factory fallback : fallbacks) {
                Storage<FluidVariant> result = fallback.create(stack, context);
                if (result != null) return result;
            }
            return null;
        }
    }

    public static final class BlockLookup extends StorageLookup<FluidVariant> {
        @Nullable public Storage<FluidVariant> find(World world, BlockPos pos, @Nullable Direction side) {
            BlockEntity be = world.getBlockEntity(pos);
            Storage<FluidVariant> custom = lookup(world, pos, world.getBlockState(pos), be, side);
            if (custom != null) return custom;
            if (be != null) {
                var handler = be.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER, side).resolve().orElse(null);
                if (handler != null) return new reborncore.forge.ForgeFluidHandlerStorage(handler);
            }
            return null;
        }
    }
}
