package reborncore.forge;

import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import reborncore.common.util.IdentifierUtil;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import org.jetbrains.annotations.Nullable;
import reborncore.forge.api.transfer.v1.context.ContainerItemContext;
import reborncore.forge.api.transfer.v1.fluid.FluidStorage;
import reborncore.forge.api.transfer.v1.fluid.FluidVariant;
import reborncore.forge.api.transfer.v1.item.ItemVariant;
import reborncore.forge.api.transfer.v1.item.base.SingleStackStorage;
import reborncore.forge.api.transfer.v1.storage.Storage;
import reborncore.forge.api.transfer.v1.transaction.Transaction;

/** Forge-native fluid capability bridge for RebornCore item fluid storage. */
public final class ForgeFluidItemCompat {
    private static final Identifier CAPABILITY_ID = IdentifierUtil.of("reborncore", "forge_fluid_item_bridge");
    private static final ThreadLocal<Boolean> RESOLVING_FOREIGN_HANDLER = ThreadLocal.withInitial(() -> false);
    private static boolean installed;
    private ForgeFluidItemCompat() {}

    public static synchronized void install() {
        if(installed)return;
        installed=true;
        FluidStorage.ITEM.registerFallback((stack,context)->{
            if(stack==null||RESOLVING_FOREIGN_HANDLER.get())return null;
            boolean previous=RESOLVING_FOREIGN_HANDLER.get();RESOLVING_FOREIGN_HANDLER.set(true);
            try{
                IFluidHandlerItem handler=stack.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).resolve().orElse(null);
                return handler==null?null:new ForgeFluidHandlerStorage(handler,
                        () -> synchronizeReturnedContainer(context, stack, handler.getContainer()));
            }finally{RESOLVING_FOREIGN_HANDLER.set(previous);}
        });
        MinecraftForge.EVENT_BUS.addGenericListener(ItemStack.class,ForgeFluidItemCompat::attachItemStackCapabilities);
    }

    /**
     * Some Forge item-fluid handlers return a replacement container stack
     * (for example, an empty bucket becoming a filled bucket). Apply that
     * replacement to the actual RebornCore slot after the staged fluid work.
     */
    private static void synchronizeReturnedContainer(ContainerItemContext context, ItemStack original, ItemStack returned) {
        if (returned == null || returned == original || ItemStack.areEqual(original, returned)) return;

        if (context.getMainSlot() instanceof SingleStackStorage slot) {
            if (slot.getStackReference() != original) return;
            ItemStack replacement = ItemStack.EMPTY;
            if (!returned.isEmpty()) {
                replacement = returned.copy();
                // Fluid capability operations normally preserve the item count;
                // the returned container may be a fresh one-count stack.
                int originalCount = original.isEmpty() ? returned.getCount() : original.getCount();
                replacement.setCount(Math.max(1, originalCount));
            }
            try (Transaction transaction = Transaction.openOuter()) {
                slot.setStackReference(replacement, transaction);
                transaction.commit();
            }
            return;
        }

        ItemVariant current = context.getMainSlot().getResource();
        long count = context.getMainSlot().getAmount();
        if (current.isBlank() || count <= 0) return;
        ItemVariant replacement = ItemVariant.of(returned);
        try (Transaction transaction = Transaction.openOuter()) {
            if (context.getMainSlot().extract(current, count, transaction) != count) return;
            if (!replacement.isBlank() && context.insert(replacement, count, transaction) != count) return;
            transaction.commit();
        }
    }

    private static void attachItemStackCapabilities(AttachCapabilitiesEvent<ItemStack> event){
        ItemStack stack=event.getObject();
        SingleStackStorage slot=new SingleStackStorage(){
            @Override protected ItemStack getStack(){return stack;}
            @Override protected void setStack(ItemStack updated){
                if(!updated.isEmpty()&&updated.getItem()!=stack.getItem())return;
                stack.setCount(updated.getCount());stack.setNbt(updated.getNbt());
            }
        };
        ItemFluidCapabilityProvider provider=new ItemFluidCapabilityProvider(ContainerItemContext.ofSingleSlot(slot),stack);
        event.addCapability(CAPABILITY_ID,provider);event.addListener(provider::invalidate);
    }

    private static final class ItemFluidCapabilityProvider implements ICapabilityProvider{
        private final ContainerItemContext context;private final ItemStack stack;private LazyOptional<IFluidHandlerItem> fluidHandler;
        ItemFluidCapabilityProvider(ContainerItemContext context,ItemStack stack){this.context=context;this.stack=stack;}
        @Override public synchronized <T> LazyOptional<T> getCapability(Capability<T> capability,@Nullable net.minecraft.util.math.Direction side){
            if(capability!=ForgeCapabilities.FLUID_HANDLER_ITEM)return LazyOptional.empty();
            if(fluidHandler==null){
                Storage<FluidVariant> storage;boolean previous=RESOLVING_FOREIGN_HANDLER.get();RESOLVING_FOREIGN_HANDLER.set(true);
                try{storage=context.find(FluidStorage.ITEM);}finally{RESOLVING_FOREIGN_HANDLER.set(previous);}
                fluidHandler=storage==null?LazyOptional.empty():LazyOptional.of(()->new StorageFluidHandlerItem(storage,stack));
            }
            return fluidHandler.cast();
        }
        synchronized void invalidate(){if(fluidHandler!=null)fluidHandler.invalidate();}
    }
}
