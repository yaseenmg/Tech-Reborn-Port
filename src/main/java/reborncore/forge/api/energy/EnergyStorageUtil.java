package reborncore.forge.api.energy;

import net.minecraft.item.ItemStack;
import reborncore.forge.api.transfer.v1.context.ContainerItemContext;
import reborncore.forge.api.transfer.v1.transaction.Transaction;
import reborncore.forge.api.transfer.v1.transaction.TransactionContext;

public final class EnergyStorageUtil {
    private EnergyStorageUtil(){}

    /**
     * Tests whether an item exposes a RebornCore battery or a bridged Forge
     * energy capability. A constant item context keeps this predicate read-only.
     */
    public static boolean isEnergyStorage(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && EnergyStorage.ITEM.find(ContainerItemContext.withConstant(stack)) != null;
    }

    public static long move(EnergyStorage from,EnergyStorage to,long maxAmount,TransactionContext outer){
        if(from==null || to==null || maxAmount<=0)return 0;
        long simulated;
        try(Transaction test=Transaction.openNested(outer)){
            long extracted=from.extract(maxAmount,test);
            simulated=to.insert(extracted,test);
        }
        if(simulated<=0)return 0;
        try(Transaction tx=Transaction.openNested(outer)){
            long inserted=to.insert(simulated,tx);
            long extracted=from.extract(inserted,tx);
            if(inserted>0 && extracted==inserted){tx.commit();return inserted;}
        }
        return 0;
    }
}
