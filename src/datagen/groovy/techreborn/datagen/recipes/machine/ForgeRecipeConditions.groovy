package techreborn.datagen.recipes.machine

import com.google.gson.JsonObject
import net.minecraft.registry.tag.TagKey
import net.minecraft.item.Item

/** Native Forge recipe condition JSON builders (no Fabric resource-condition API). */
final class ForgeRecipeConditions {
    private ForgeRecipeConditions() {}

    static JsonObject tagPopulated(TagKey<Item> tag) {
        JsonObject condition = new JsonObject()
        condition.addProperty("type", "forge:not")
        JsonObject empty = new JsonObject()
        empty.addProperty("type", "forge:tag_empty")
        empty.addProperty("tag", tag.id().toString())
        condition.add("value", empty)
        return condition
    }
}
