package reborncore.forge;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import reborncore.forge.api.transfer.v1.fluid.FluidVariant;
import reborncore.forge.api.transfer.v1.storage.Storage;
import reborncore.forge.api.transfer.v1.storage.StorageView;
import reborncore.common.fluid.RebornFluidConstants;
import reborncore.forge.api.transfer.v1.transaction.Transaction;

/** Exposes RebornCore's item fluid storage through Forge IFluidHandlerItem. */
public final class StorageFluidHandlerItem implements IFluidHandlerItem {
    private final Storage<FluidVariant> storage;
    private final ItemStack container;

    public StorageFluidHandlerItem(Storage<FluidVariant> storage, ItemStack container) {
        this.storage = storage;
        this.container = container;
    }

    private static FluidStack toForge(FluidVariant variant, long droplets) {
        if (variant == null || variant.isBlank() || droplets <= 0) return FluidStack.EMPTY;
        int millibuckets = ForgeFluidUnitConversion.toForgeAmount(droplets);
        if (millibuckets <= 0) return FluidStack.EMPTY;
        FluidStack stack = new FluidStack(variant.getFluid(), millibuckets);
        if (variant.getNbt() != null) stack.setTag(variant.getNbt());
        return stack;
    }

    private static FluidVariant fromForge(FluidStack stack) {
        return stack == null || stack.isEmpty()
                ? FluidVariant.blank()
                : FluidVariant.of(stack.getFluid(), stack.getTag());
    }

    private List<StorageView<FluidVariant>> views() {
        List<StorageView<FluidVariant>> result = new ArrayList<>();
        storage.forEach(result::add);
        return result;
    }

    @Override
    public ItemStack getContainer() {
        return container;
    }

    @Override
    public int getTanks() {
        return Math.max(1, views().size());
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        List<StorageView<FluidVariant>> currentViews = views();
        if (tank < 0 || tank >= currentViews.size()) return FluidStack.EMPTY;
        StorageView<FluidVariant> view = currentViews.get(tank);
        return toForge(view.getResource(), view.getAmount());
    }

    @Override
    public int getTankCapacity(int tank) {
        List<StorageView<FluidVariant>> currentViews = views();
        return tank < 0 || tank >= currentViews.size()
                ? 0
                : ForgeFluidUnitConversion.toForgeAmount(currentViews.get(tank).getCapacity());
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        List<StorageView<FluidVariant>> currentViews = views();
        if (tank < 0 || tank >= Math.max(1, currentViews.size())) return false;

        FluidVariant requested = fromForge(stack);
        if (currentViews.size() > tank) {
            StorageView<FluidVariant> view = currentViews.get(tank);
            if (!view.isResourceBlank() && view.getAmount() > 0) {
                return view.getResource().equals(requested);
            }
            if (view.getCapacity() < RebornFluidConstants.DROPLETS_PER_MILLIBUCKET) return false;
        } else if (!currentViews.isEmpty()) {
            return false;
        }

        // For an empty item-container view, ask the storage implementation
        // whether this fluid can be accepted. The test transaction is aborted.
        try (Transaction test = Transaction.openOuter()) {
            return storage.insert(requested, RebornFluidConstants.DROPLETS_PER_MILLIBUCKET, test)
                    >= RebornFluidConstants.DROPLETS_PER_MILLIBUCKET;
        }
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource == null || resource.isEmpty()) return 0;

        FluidVariant variant = fromForge(resource);
        long requestedDroplets = ForgeFluidUnitConversion.fromForgeMillibuckets(resource.getAmount());
        long simulatedAccepted;
        try (Transaction test = Transaction.openOuter()) {
            simulatedAccepted = storage.insert(variant, requestedDroplets, test);
        }

        long wholeMillibucketAmount = ForgeFluidUnitConversion.toForgeMillibuckets(simulatedAccepted);
        if (wholeMillibucketAmount <= 0) return 0;
        long committedDroplets = ForgeFluidUnitConversion.fromForgeMillibuckets(wholeMillibucketAmount);
        if (!action.execute()) return (int) Math.min(Integer.MAX_VALUE, wholeMillibucketAmount);

        // A Transfer-style storage may accept a fractional mB. Never commit
        // that hidden remainder through an interface which can report only mB.
        try (Transaction transaction = Transaction.openOuter()) {
            long inserted = storage.insert(variant, committedDroplets, transaction);
            if (inserted != committedDroplets) return 0;
            transaction.commit();
        }
        return (int) Math.min(Integer.MAX_VALUE, wholeMillibucketAmount);
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource == null || resource.isEmpty()) return FluidStack.EMPTY;

        FluidVariant variant = fromForge(resource);
        long requestedDroplets = ForgeFluidUnitConversion.fromForgeMillibuckets(resource.getAmount());
        long simulatedExtracted;
        try (Transaction test = Transaction.openOuter()) {
            simulatedExtracted = storage.extract(variant, requestedDroplets, test);
        }

        long wholeMillibucketAmount = ForgeFluidUnitConversion.toForgeMillibuckets(simulatedExtracted);
        if (wholeMillibucketAmount <= 0) return FluidStack.EMPTY;
        long committedDroplets = ForgeFluidUnitConversion.fromForgeMillibuckets(wholeMillibucketAmount);
        if (!action.execute()) return toForge(variant, committedDroplets);

        try (Transaction transaction = Transaction.openOuter()) {
            long extracted = storage.extract(variant, committedDroplets, transaction);
            if (extracted != committedDroplets) return FluidStack.EMPTY;
            transaction.commit();
        }
        return toForge(variant, committedDroplets);
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        if (maxDrain <= 0) return FluidStack.EMPTY;
        for (StorageView<FluidVariant> view : views()) {
            if (view.isResourceBlank() || view.getAmount() <= 0) continue;
            long requestedDroplets = ForgeFluidUnitConversion.fromForgeMillibuckets(maxDrain);
            FluidStack candidate = toForge(view.getResource(), Math.min(requestedDroplets, view.getAmount()));
            if (!candidate.isEmpty()) return drain(candidate, action);
        }
        return FluidStack.EMPTY;
    }
}
