package reborncore.forge.api.transfer.v1.storage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/** Forge-side registry for querying RebornCore resource storage on block entities. */
public class StorageLookup<R> {
    @FunctionalInterface
    public interface Fallback<R> {
        @Nullable Storage<R> find(World world, BlockPos pos, BlockState state, @Nullable BlockEntity blockEntity, @Nullable Direction side);
    }
    @FunctionalInterface
    public interface BlockEntityProvider<B extends BlockEntity, R> {
        @Nullable Storage<R> find(B blockEntity, @Nullable Direction side);
    }

    private final Map<BlockEntityType<?>, BlockEntityProvider<?, R>> providers = new IdentityHashMap<>();
    private final List<Fallback<R>> fallbacks = new ArrayList<>();

    @SafeVarargs
    public final <B extends BlockEntity> void registerForBlockEntity(BlockEntityProvider<B, R> provider, BlockEntityType<? extends B>... types) {
        for (BlockEntityType<? extends B> type : types) providers.put(type, provider);
    }

    public void registerFallback(Fallback<R> fallback) { fallbacks.add(fallback); }

    @SuppressWarnings("unchecked")
    @Nullable
    public Storage<R> lookup(World world, BlockPos pos, BlockState state, @Nullable BlockEntity blockEntity, @Nullable Direction side) {
        if (blockEntity != null) {
            BlockEntityProvider<BlockEntity, R> provider = (BlockEntityProvider<BlockEntity, R>) providers.get(blockEntity.getType());
            if (provider != null) {
                Storage<R> result = provider.find(blockEntity, side);
                if (result != null) return result;
            }
        }
        for (Fallback<R> fallback : fallbacks) {
            Storage<R> result = fallback.find(world, pos, state, blockEntity, side);
            if (result != null) return result;
        }
        return null;
    }
}
