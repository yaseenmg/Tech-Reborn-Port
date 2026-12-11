package techreborn.client.compat.jei;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import reborncore.common.crafting.RebornFluidRecipe;
import reborncore.common.crafting.RebornRecipe;
import reborncore.common.crafting.RebornRecipeType;
import reborncore.common.crafting.ingredient.RebornIngredient;
import reborncore.common.fluid.RebornFluidConstants;
import reborncore.common.fluid.container.FluidInstance;
import techreborn.api.recipe.recipes.BlastFurnaceRecipe;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Generic JEI category for Tech Reborn machine recipes.
 * Registers both item stacks and fluid stacks so clicking a fluid in JEI
 * finds recipes that use fluid cells / fluid inputs.
 */
public class MachineRecipeCategory<R extends RebornRecipe> implements IRecipeCategory<R> {
	private static final int WIDTH = 150;
	private static final int HEIGHT = 66;

	private final RecipeType<R> recipeType;
	private final RebornRecipeType<R> rebornType;
	private final IDrawable icon;
	private final Text title;

	@SuppressWarnings("unchecked")
	public MachineRecipeCategory(IGuiHelper guiHelper, RebornRecipeType<R> rebornType, ItemStack iconStack, Text title) {
		this.rebornType = rebornType;
		this.recipeType = (RecipeType<R>) RecipeType.create(
				rebornType.name().getNamespace(),
				rebornType.name().getPath(),
				RebornRecipe.class
		);
		ItemStack icon = (iconStack == null || iconStack.isEmpty()) ? new ItemStack(Items.FURNACE) : iconStack;
		this.icon = guiHelper.createDrawableItemStack(icon);
		this.title = title;
	}

	@Override
	public RecipeType<R> getRecipeType() {
		return recipeType;
	}

	@Override
	public Text getTitle() {
		return title;
	}

	// IRecipeCategory#getBackground is deprecated for removal; the category size is now declared directly.
	// The old background was a blank drawable, so there is nothing extra to draw.
	@Override
	public int getWidth() {
		return WIDTH;
	}

	@Override
	public int getHeight() {
		return HEIGHT;
	}

	@Override
	public IDrawable getIcon() {
		return icon;
	}

	@Override
	public void setRecipe(IRecipeLayoutBuilder builder, R recipe, IFocusGroup focuses) {
		List<RebornIngredient> inputs = recipe.getRebornIngredients();
		List<ItemStack> outputs = recipe.getOutputs(null);
		Set<Fluid> seenFluids = new HashSet<>();

		int inputCount = inputs.size();
		for (int i = 0; i < inputCount; i++) {
			List<ItemStack> stacks = inputs.get(i).getPreviewStacks();
			if (stacks == null) {
				stacks = List.of();
			}
			builder.addSlot(RecipeIngredientRole.INPUT, 8 + i * 18, 20)
					.addItemStacks(stacks);
			for (ItemStack stack : stacks) {
				Fluid fluid = fluidFromStack(stack);
				if (fluid != null && fluid != Fluids.EMPTY && seenFluids.add(fluid)) {
					// Invisible-but-indexed fluid so JEI "recipes for fluid" works
					builder.addSlot(RecipeIngredientRole.INPUT, 8 + i * 18, 42)
							.addFluidStack(fluid, 1000L);
				}
			}
		}

		int outCount = outputs.size();
		int outStart = WIDTH - 8 - Math.max(1, outCount) * 18;
		for (int i = 0; i < outCount; i++) {
			ItemStack out = outputs.get(i);
			if (out == null || out.isEmpty()) {
				continue;
			}
			builder.addSlot(RecipeIngredientRole.OUTPUT, outStart + i * 18, 20)
					.addItemStack(out);
			Fluid fluid = fluidFromStack(out);
			if (fluid != null && fluid != Fluids.EMPTY && seenFluids.add(fluid)) {
				builder.addSlot(RecipeIngredientRole.OUTPUT, outStart + i * 18, 42)
						.addFluidStack(fluid, 1000L);
			}
		}

		if (recipe instanceof RebornFluidRecipe fluidRecipe) {
			FluidInstance fi = fluidRecipe.getFluidInstance();
			if (fi != null && !fi.isEmpty()) {
				Fluid fluid = fi.getFluid();
				if (fluid != null && fluid != Fluids.EMPTY && seenFluids.add(fluid)) {
					// FluidValue is in droplets (81 per mB, 81000 per bucket); JEI on Forge takes millibuckets.
					long mb = Math.max(1L, fi.getAmount().getRawValue() / RebornFluidConstants.DROPLETS_PER_MILLIBUCKET);
					builder.addSlot(RecipeIngredientRole.INPUT, 8, 42)
							.addFluidStack(fluid, mb);
				}
			}
		}
	}

	/**
	 * TechReborn cells and buckets store fluid as NBT {@code fluid: "namespace:path"}.
	 */
	private static Fluid fluidFromStack(ItemStack stack) {
		if (stack == null || stack.isEmpty() || !stack.hasNbt()) {
			return null;
		}
		NbtCompound nbt = stack.getNbt();
		if (nbt == null) {
			return null;
		}
		String id = null;
		if (nbt.contains("fluid", 8)) {
			id = nbt.getString("fluid");
		} else if (nbt.contains("Fluid", 8)) {
			id = nbt.getString("Fluid");
		} else if (nbt.contains("FluidName", 8)) {
			id = nbt.getString("FluidName");
		}
		if (id == null || id.isEmpty() || "empty".equals(id)) {
			return null;
		}
		Identifier identifier = Identifier.tryParse(id);
		if (identifier == null) {
			return null;
		}
		return Registries.FLUID.get(identifier);
	}

	@Override
	public void draw(R recipe, IRecipeSlotsView recipeSlotsView, DrawContext graphics, double mouseX, double mouseY) {
		TextRenderer font = MinecraftClient.getInstance().textRenderer;
		String info = recipe.getPower() + " E/t  •  " + String.format("%.1f", recipe.getTime() / 20.0) + " s";
		graphics.drawText(font, info, 8, 4, 0xFF404040, false);

		if (recipe instanceof BlastFurnaceRecipe blast) {
			graphics.drawText(font, "Heat: " + blast.getHeat(), 8, 54, 0xFF8B0000, false);
		}
	}

	public RebornRecipeType<R> getRebornType() {
		return rebornType;
	}

	@SuppressWarnings("unchecked")
	public static <R extends RebornRecipe> RecipeType<R> typeOf(RebornRecipeType<R> rebornType) {
		return (RecipeType<R>) RecipeType.create(
				rebornType.name().getNamespace(),
				rebornType.name().getPath(),
				RebornRecipe.class
		);
	}
}
