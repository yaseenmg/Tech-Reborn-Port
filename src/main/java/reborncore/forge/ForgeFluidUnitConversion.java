package reborncore.forge;

import net.minecraftforge.fluids.FluidStack;
import reborncore.common.fluid.RebornFluidConstants;

/**
 * Converts between RebornCore's historical droplet unit and Forge's mB unit.
 * RebornCore stores 81 droplets per millibucket; Forge FluidStack amounts are
 * millibuckets. Conversion from internal units to Forge rounds down to a whole
 * millibucket because IFluidHandler cannot represent fractional mB amounts.
 */
public final class ForgeFluidUnitConversion {
    private static final long DROPLETS_PER_MILLIBUCKET = RebornFluidConstants.DROPLETS_PER_MILLIBUCKET;

    private ForgeFluidUnitConversion() {
    }

    public static long toForgeMillibuckets(long droplets) {
        if (droplets <= 0) return 0;
        return droplets / DROPLETS_PER_MILLIBUCKET;
    }

    public static int toForgeAmount(long droplets) {
        return (int) Math.min(Integer.MAX_VALUE, toForgeMillibuckets(droplets));
    }

    public static long fromForgeMillibuckets(long millibuckets) {
        if (millibuckets <= 0) return 0;
        if (millibuckets > Long.MAX_VALUE / DROPLETS_PER_MILLIBUCKET) return Long.MAX_VALUE;
        return millibuckets * DROPLETS_PER_MILLIBUCKET;
    }

    public static long fromForge(FluidStack stack) {
        return stack == null || stack.isEmpty() ? 0 : fromForgeMillibuckets(stack.getAmount());
    }

    public static long roundDownToForgeUnit(long droplets) {
        return fromForgeMillibuckets(toForgeMillibuckets(droplets));
    }

    public static long toForgeCapacity(long droplets) {
        return toForgeMillibuckets(droplets);
    }
}
