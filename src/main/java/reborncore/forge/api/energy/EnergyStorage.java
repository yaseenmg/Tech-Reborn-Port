package reborncore.forge.api.energy;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import reborncore.forge.api.transfer.v1.context.ContainerItemContext;
import reborncore.forge.api.transfer.v1.item.ItemVariant;
import reborncore.forge.api.transfer.v1.item.base.SingleStackStorage;
import reborncore.forge.api.transfer.v1.transaction.TransactionContext;
import reborncore.forge.api.transfer.v1.transaction.base.SnapshotParticipant;
import reborncore.forge.api.transfer.v1.transaction.Transaction;

/** RebornCore-native long-valued energy API. Forge FE is adapted only at boundaries. */
public interface EnergyStorage {
    long insert(long maxAmount, TransactionContext transaction);
    long extract(long maxAmount, TransactionContext transaction);
    long getAmount();
    long getCapacity();
    default boolean supportsInsertion(){return true;}
    default boolean supportsExtraction(){return true;}
    default boolean canReceive(){return supportsInsertion();}
    default boolean canExtract(){return supportsExtraction();}

    EnergyStorage EMPTY = new EnergyStorage(){
        @Override public long insert(long max,TransactionContext tx){return 0;}
        @Override public long extract(long max,TransactionContext tx){return 0;}
        @Override public long getAmount(){return 0;}
        @Override public long getCapacity(){return 0;}
        @Override public boolean supportsInsertion(){return false;}
        @Override public boolean supportsExtraction(){return false;}
    };

    SidedLookup SIDED = new SidedLookup();
    ItemLookup ITEM = new ItemLookup();

    final class SidedLookup {
        @FunctionalInterface public interface Fallback { @Nullable EnergyStorage find(World world,BlockPos pos,BlockState state,@Nullable BlockEntity be,@Nullable Direction side); }
        @FunctionalInterface public interface Provider<B extends BlockEntity> { @Nullable EnergyStorage find(B blockEntity,@Nullable Direction side); }
        private final Map<BlockEntityType<?>,Provider<?>> providers=new IdentityHashMap<>();
        private final List<Fallback> fallbacks=new ArrayList<>();
        @SafeVarargs public final <B extends BlockEntity> void registerForBlockEntity(Provider<B> provider,BlockEntityType<? extends B>... types){for(var type:types)providers.put(type,provider);}
        public void registerFallback(Fallback fallback){fallbacks.add(fallback);}
        @SuppressWarnings("unchecked") @Nullable public EnergyStorage find(World world,BlockPos pos,@Nullable Direction side){
            BlockEntity be=world.getBlockEntity(pos); BlockState state=world.getBlockState(pos);
            if(be!=null){Provider<BlockEntity> provider=(Provider<BlockEntity>)providers.get(be.getType());if(provider!=null){EnergyStorage result=provider.find(be,side);if(result!=null)return result;}}
            for(Fallback fallback:fallbacks){EnergyStorage result=fallback.find(world,pos,state,be,side);if(result!=null)return result;}
            return null;
        }
    }

    final class ItemLookup {
        @FunctionalInterface public interface Fallback { @Nullable EnergyStorage find(ItemStack stack,ContainerItemContext context); }
        private final List<Fallback> fallbacks=new ArrayList<>();
        public void registerFallback(Fallback fallback){fallbacks.add(fallback);}
        @Nullable public EnergyStorage find(ContainerItemContext context){
            ItemVariant variant=context.getMainSlot().getResource();
            if(variant.isBlank())return null;
            ItemStack stack=context.getMainSlot() instanceof SingleStackStorage mutableSlot
                    ? mutableSlot.getStackReference() : variant.toStack();
            if(stack.getItem() instanceof reborncore.forge.api.energy.base.SimpleBatteryItem battery){return new reborncore.forge.api.energy.base.SimpleBatteryItemStorage(context,battery);}
            for(Fallback fallback:fallbacks){EnergyStorage result=fallback.find(stack,context);if(result!=null)return result;}
            return null;
        }
    }
}
