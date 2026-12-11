package techreborn.datagen

import net.minecraft.data.DataProvider
import net.minecraft.data.DataWriter

import java.util.concurrent.CompletableFuture

/**
 * Gives an existing provider its own name.
 *
 * The vanilla RecipeProvider.getName() is final and returns "Recipes", and the data generator refuses two
 * providers with the same name ("Duplicate provider"). TechReborn has one recipe provider per machine, so
 * each one is registered through this wrapper with a distinct name.
 */
class NamedDataProvider implements DataProvider {
	private final DataProvider delegate
	private final String providerName

	NamedDataProvider(DataProvider delegate, String providerName) {
		this.delegate = delegate
		this.providerName = providerName
	}

	@Override
	CompletableFuture<?> run(DataWriter writer) {
		return delegate.run(writer)
	}

	@Override
	String getName() {
		return providerName
	}
}
