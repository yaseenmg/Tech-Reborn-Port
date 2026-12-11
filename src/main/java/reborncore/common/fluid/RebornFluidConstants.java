package reborncore.common.fluid;

/**
 * RebornCore's historical internal fluid-unit scale.
 *
 * <p>TechReborn stores one millibucket as 81 droplets, so one bucket is
 * 81,000 internal units. This is intentionally distinct from Forge's
 * IFluidHandler millibucket values (1,000 per bucket); Forge adapters perform
 * the conversion at the capability boundary.
 */
public final class RebornFluidConstants {
    public static final long DROPLETS_PER_MILLIBUCKET = 81L;
    public static final long BUCKET = 1_000L * DROPLETS_PER_MILLIBUCKET;

    private RebornFluidConstants() {
    }
}
