package danupon.eclipsetools;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** A normal shaped recipe, except that the enchantments of the netherite tool move to the new one. */
public class KeepEnchantmentsRecipe extends ShapedRecipe {
	public static final RecipeSerializer<KeepEnchantmentsRecipe> SERIALIZER = new Serializer();
	private final ShapedRecipePattern shape;
	private final ItemStack output;

	public KeepEnchantmentsRecipe(String group, CraftingBookCategory category, ShapedRecipePattern shape, ItemStack output) {
		super(group, category, shape, output);
		this.shape = shape;
		this.output = output;
	}

	@Override
	public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
		ItemStack result = super.assemble(input, registries);
		for (ItemStack stack : input.items()) {
			ItemEnchantments enchantments = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
			if (!enchantments.isEmpty()) {
				result.set(DataComponents.ENCHANTMENTS, enchantments);
			}
		}
		return result;
	}

	@Override
	public RecipeSerializer<?> getSerializer() {
		return SERIALIZER;
	}

	private static final class Serializer implements RecipeSerializer<KeepEnchantmentsRecipe> {
		private static final MapCodec<KeepEnchantmentsRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				Codec.STRING.optionalFieldOf("group", "").forGetter(ShapedRecipe::getGroup),
				CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC).forGetter(ShapedRecipe::category),
				ShapedRecipePattern.MAP_CODEC.forGetter(recipe -> recipe.shape),
				ItemStack.STRICT_CODEC.fieldOf("result").forGetter(recipe -> recipe.output)
		).apply(instance, KeepEnchantmentsRecipe::new));
		private static final StreamCodec<RegistryFriendlyByteBuf, KeepEnchantmentsRecipe> STREAM_CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8, ShapedRecipe::getGroup,
				CraftingBookCategory.STREAM_CODEC, ShapedRecipe::category,
				ShapedRecipePattern.STREAM_CODEC, recipe -> recipe.shape,
				ItemStack.STREAM_CODEC, recipe -> recipe.output,
				KeepEnchantmentsRecipe::new);

		@Override
		public MapCodec<KeepEnchantmentsRecipe> codec() {
			return CODEC;
		}

		@Override
		public StreamCodec<RegistryFriendlyByteBuf, KeepEnchantmentsRecipe> streamCodec() {
			return STREAM_CODEC;
		}
	}
}
