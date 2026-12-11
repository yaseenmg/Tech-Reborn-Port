package techreborn.forge.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContext;
import net.minecraft.loot.condition.LootCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import techreborn.init.ModLoot;

/** Native Forge GLM adapter retaining Tech Reborn's original loot pools. */
public final class TechRebornLootModifier extends LootModifier {
    public static final Codec<TechRebornLootModifier> CODEC = RecordCodecBuilder.create(
            instance -> LootModifier.codecStart(instance).apply(instance, TechRebornLootModifier::new));

    public TechRebornLootModifier(LootCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        ModLoot.addLoot(context.getQueriedLootTableId(), context, generatedLoot);
        return generatedLoot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
