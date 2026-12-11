package techreborn.forge.fluid;

import net.minecraft.util.Identifier;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.fluids.FluidType;

import java.util.function.Consumer;

/**
 * Forge FluidType carrying the original RebornCore still/flowing sprites.
 * A distinct instance is used for every TechReborn fluid so fluid rendering
 * and Forge's dynamic fluid-container model keep the correct texture.
 */
public final class TechRebornFluidType extends FluidType {
    private final Identifier stillTexture;
    private final Identifier flowingTexture;

    public TechRebornFluidType(Identifier id, Identifier stillTexture, Identifier flowingTexture) {
        super(FluidType.Properties.create()
                .descriptionId("fluid_type.techreborn." + id.getPath())
                .canConvertToSource(false));
        this.stillTexture = stillTexture;
        this.flowingTexture = flowingTexture;
    }

    @Override
    public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
        consumer.accept(new IClientFluidTypeExtensions() {
            @Override
            public Identifier getStillTexture() {
                return stillTexture;
            }

            @Override
            public Identifier getFlowingTexture() {
                return flowingTexture;
            }

            @Override
            public int getTintColor() {
                return 0xFFFFFFFF;
            }
        });
    }
}
