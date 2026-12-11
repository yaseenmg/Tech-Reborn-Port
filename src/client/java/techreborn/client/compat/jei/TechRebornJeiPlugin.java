package techreborn.client.compat.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.forge.ForgeTypes;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.runtime.IClickableIngredient;
import mezz.jei.api.runtime.IIngredientManager;
import net.minecraft.client.util.math.Rect2i;
import net.minecraft.fluid.Fluid;
import net.minecraftforge.fluids.FluidStack;
import reborncore.client.gui.GuiBase;
import reborncore.common.fluid.RebornFluidConstants;
import java.util.Optional;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.RecipeManager;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import reborncore.common.crafting.RebornRecipe;
import reborncore.common.crafting.RebornRecipeType;
import reborncore.common.util.IdentifierUtil;
import techreborn.init.ModRecipes;
import techreborn.init.TRContent.Machine;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Full JEI integration for Tech Reborn (Forge port).
 * Mirrors the REI category set: every machine recipe type + catalysts.
 */
@JeiPlugin
public class TechRebornJeiPlugin implements IModPlugin {
	public static final Identifier UID = IdentifierUtil.of("techreborn", "jei_plugin");

	private final List<MachineRecipeCategory<?>> categories = new ArrayList<>();

	@Override
	public Identifier getPluginUid() {
		return UID;
	}

	/**
	 * Lets the player click (or press R/U over) a fluid tank in a TechReborn machine GUI to see the recipes of
	 * that fluid. The tanks are recorded by GuiBuilder#drawTank every frame.
	 */
	@Override
	@SuppressWarnings({"unchecked", "rawtypes"})
	public void registerGuiHandlers(IGuiHandlerRegistration registration) {
		IIngredientManager ingredients = registration.getJeiHelpers().getIngredientManager();
		Class<GuiBase<?>> guiClass = (Class<GuiBase<?>>) (Class<?>) GuiBase.class;
		registration.addGuiContainerHandler(guiClass, new IGuiContainerHandler<GuiBase<?>>() {
			@Override
			public Optional<IClickableIngredient<?>> getClickableIngredientUnderMouse(GuiBase<?> screen, double mouseX, double mouseY) {
				for (GuiBase.TankArea tank : screen.getTankAreas()) {
					if (tank.fluid() == null || tank.fluid().isEmpty()) {
						continue;
					}
					if (mouseX < tank.x() || mouseX >= tank.x() + tank.width() || mouseY < tank.y() || mouseY >= tank.y() + tank.height()) {
						continue;
					}
					Fluid fluid = tank.fluid().getFluid();
					// FluidValue is in droplets; Forge fluid stacks are in millibuckets.
					long millibuckets = Math.max(1L, tank.fluid().getAmount().getRawValue() / RebornFluidConstants.DROPLETS_PER_MILLIBUCKET);
					FluidStack stack = new FluidStack(fluid, (int) Math.min(millibuckets, Integer.MAX_VALUE));
					Optional<ITypedIngredient<FluidStack>> typed = ingredients.createTypedIngredient(ForgeTypes.FLUID_STACK, stack);
					if (typed.isEmpty()) {
						return Optional.empty();
					}
					return Optional.<IClickableIngredient<?>>of(new ClickableFluid(typed.get(), new Rect2i(tank.x(), tank.y(), tank.width(), tank.height())));
				}
				return Optional.empty();
			}
		});
	}

	private record ClickableFluid(ITypedIngredient<FluidStack> typedIngredient, Rect2i area) implements IClickableIngredient<FluidStack> {
		/**
		 * Deprecated for removal in JEI 15.20, but still abstract in this API version (there is no
		 * ClickableIngredientFactory yet), so it must stay. getIngredientType/getIngredient below are the
		 * replacements newer JEI versions will require.
		 */
		@Override
		@SuppressWarnings("removal")
		public ITypedIngredient<FluidStack> getTypedIngredient() {
			return typedIngredient;
		}

		@Override
		public IIngredientType<FluidStack> getIngredientType() {
			return typedIngredient.getType();
		}

		@Override
		public FluidStack getIngredient() {
			return typedIngredient.getIngredient();
		}

		@Override
		public Rect2i getArea() {
			return area;
		}
	}

	@Override
	public void registerCategories(IRecipeCategoryRegistration registration) {
		IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
		categories.clear();

		add(gui, ModRecipes.ALLOY_SMELTER, stack(Machine.ALLOY_SMELTER), Text.translatable(Machine.ALLOY_SMELTER.asItem().getTranslationKey()));
		add(gui, ModRecipes.ASSEMBLING_MACHINE, stack(Machine.ASSEMBLY_MACHINE), Text.translatable(Machine.ASSEMBLY_MACHINE.asItem().getTranslationKey()));
		add(gui, ModRecipes.BLAST_FURNACE, stack(Machine.INDUSTRIAL_BLAST_FURNACE), Text.translatable(Machine.INDUSTRIAL_BLAST_FURNACE.asItem().getTranslationKey()));
		add(gui, ModRecipes.CENTRIFUGE, stack(Machine.INDUSTRIAL_CENTRIFUGE), Text.translatable(Machine.INDUSTRIAL_CENTRIFUGE.asItem().getTranslationKey()));
		add(gui, ModRecipes.CHEMICAL_REACTOR, stack(Machine.CHEMICAL_REACTOR), Text.translatable(Machine.CHEMICAL_REACTOR.asItem().getTranslationKey()));
		add(gui, ModRecipes.COMPRESSOR, stack(Machine.COMPRESSOR), Text.translatable(Machine.COMPRESSOR.asItem().getTranslationKey()));
		add(gui, ModRecipes.DISTILLATION_TOWER, stack(Machine.DISTILLATION_TOWER), Text.translatable(Machine.DISTILLATION_TOWER.asItem().getTranslationKey()));
		add(gui, ModRecipes.EXTRACTOR, stack(Machine.EXTRACTOR), Text.translatable(Machine.EXTRACTOR.asItem().getTranslationKey()));
		add(gui, ModRecipes.FLUID_REPLICATOR, stack(Machine.FLUID_REPLICATOR), Text.translatable(Machine.FLUID_REPLICATOR.asItem().getTranslationKey()));
		add(gui, ModRecipes.FUSION_REACTOR, stack(Machine.FUSION_CONTROL_COMPUTER), Text.translatable("block.techreborn.fusion_control_computer"));
		add(gui, ModRecipes.GRINDER, stack(Machine.GRINDER), Text.translatable(Machine.GRINDER.asItem().getTranslationKey()));
		add(gui, ModRecipes.IMPLOSION_COMPRESSOR, stack(Machine.IMPLOSION_COMPRESSOR), Text.translatable(Machine.IMPLOSION_COMPRESSOR.asItem().getTranslationKey()));
		add(gui, ModRecipes.INDUSTRIAL_ELECTROLYZER, stack(Machine.INDUSTRIAL_ELECTROLYZER), Text.translatable(Machine.INDUSTRIAL_ELECTROLYZER.asItem().getTranslationKey()));
		add(gui, ModRecipes.INDUSTRIAL_GRINDER, stack(Machine.INDUSTRIAL_GRINDER), Text.translatable(Machine.INDUSTRIAL_GRINDER.asItem().getTranslationKey()));
		add(gui, ModRecipes.INDUSTRIAL_SAWMILL, stack(Machine.INDUSTRIAL_SAWMILL), Text.translatable(Machine.INDUSTRIAL_SAWMILL.asItem().getTranslationKey()));
		add(gui, ModRecipes.ROLLING_MACHINE, stack(Machine.ROLLING_MACHINE), Text.translatable(Machine.ROLLING_MACHINE.asItem().getTranslationKey()));
		add(gui, ModRecipes.SCRAPBOX, stack(Machine.SCRAPBOXINATOR), Text.translatable(Machine.SCRAPBOXINATOR.asItem().getTranslationKey()));
		add(gui, ModRecipes.SOLID_CANNING_MACHINE, stack(Machine.SOLID_CANNING_MACHINE), Text.translatable(Machine.SOLID_CANNING_MACHINE.asItem().getTranslationKey()));
		add(gui, ModRecipes.VACUUM_FREEZER, stack(Machine.VACUUM_FREEZER), Text.translatable(Machine.VACUUM_FREEZER.asItem().getTranslationKey()));
		add(gui, ModRecipes.WIRE_MILL, stack(Machine.WIRE_MILL), Text.translatable(Machine.WIRE_MILL.asItem().getTranslationKey()));

		for (MachineRecipeCategory<?> cat : categories) {
			registration.addRecipeCategories(cat);
		}
	}

	private <R extends RebornRecipe> void add(IGuiHelper gui, RebornRecipeType<R> type, ItemStack icon, Text title) {
		categories.add(new MachineRecipeCategory<>(gui, type, icon, title));
	}

	private static ItemStack stack(Machine machine) {
		return new ItemStack(machine);
	}

	@Override
	public void registerRecipes(IRecipeRegistration registration) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null) {
			return;
		}
		RecipeManager manager = client.world.getRecipeManager();

		for (MachineRecipeCategory<?> category : categories) {
			registerType(registration, manager, category);
		}
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private void registerType(IRecipeRegistration registration, RecipeManager manager, MachineRecipeCategory category) {
		RebornRecipeType type = category.getRebornType();
		RecipeType jeiType = category.getRecipeType();
		Collection recipes = manager.listAllOfType(type);
		List list = new ArrayList(recipes);
		if (!list.isEmpty()) {
			registration.addRecipes(jeiType, list);
		}
	}

	@Override
	public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
		addCatalyst(registration, ModRecipes.ALLOY_SMELTER, Machine.ALLOY_SMELTER, Machine.IRON_ALLOY_FURNACE);
		addCatalyst(registration, ModRecipes.ASSEMBLING_MACHINE, Machine.ASSEMBLY_MACHINE);
		addCatalyst(registration, ModRecipes.BLAST_FURNACE, Machine.INDUSTRIAL_BLAST_FURNACE);
		addCatalyst(registration, ModRecipes.CENTRIFUGE, Machine.INDUSTRIAL_CENTRIFUGE);
		addCatalyst(registration, ModRecipes.CHEMICAL_REACTOR, Machine.CHEMICAL_REACTOR);
		addCatalyst(registration, ModRecipes.COMPRESSOR, Machine.COMPRESSOR);
		addCatalyst(registration, ModRecipes.DISTILLATION_TOWER, Machine.DISTILLATION_TOWER);
		addCatalyst(registration, ModRecipes.EXTRACTOR, Machine.EXTRACTOR);
		addCatalyst(registration, ModRecipes.FLUID_REPLICATOR, Machine.FLUID_REPLICATOR);
		addCatalyst(registration, ModRecipes.FUSION_REACTOR, Machine.FUSION_CONTROL_COMPUTER);
		addCatalyst(registration, ModRecipes.GRINDER, Machine.GRINDER);
		addCatalyst(registration, ModRecipes.IMPLOSION_COMPRESSOR, Machine.IMPLOSION_COMPRESSOR);
		addCatalyst(registration, ModRecipes.INDUSTRIAL_ELECTROLYZER, Machine.INDUSTRIAL_ELECTROLYZER);
		addCatalyst(registration, ModRecipes.INDUSTRIAL_GRINDER, Machine.INDUSTRIAL_GRINDER);
		addCatalyst(registration, ModRecipes.INDUSTRIAL_SAWMILL, Machine.INDUSTRIAL_SAWMILL);
		addCatalyst(registration, ModRecipes.ROLLING_MACHINE, Machine.ROLLING_MACHINE);
		addCatalyst(registration, ModRecipes.SCRAPBOX, Machine.SCRAPBOXINATOR);
		addCatalyst(registration, ModRecipes.SOLID_CANNING_MACHINE, Machine.SOLID_CANNING_MACHINE);
		addCatalyst(registration, ModRecipes.VACUUM_FREEZER, Machine.VACUUM_FREEZER);
		addCatalyst(registration, ModRecipes.WIRE_MILL, Machine.WIRE_MILL);
	}

	private void addCatalyst(IRecipeCatalystRegistration registration, RebornRecipeType<?> type, Machine... machines) {
		RecipeType<?> jeiType = MachineRecipeCategory.typeOf(type);
		for (Machine machine : machines) {
			registration.addRecipeCatalyst(new ItemStack(machine), jeiType);
		}
	}
}
