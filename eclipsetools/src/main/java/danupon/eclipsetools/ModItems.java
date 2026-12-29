package danupon.eclipsetools;

import danupon.eclipsetools.item.EclipseAxeItem;
import danupon.eclipsetools.item.EclipseHammerItem;
import danupon.eclipsetools.item.EclipseHoeItem;
import danupon.eclipsetools.item.EclipsePickaxeItem;
import danupon.eclipsetools.item.EclipseShovelItem;
import java.util.List;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Tier;

public final class ModItems {
	private static final Tier FAST = new ToolTier(Balance.FAST_SPEED);
	private static final Tier HEAVY = new ToolTier(Balance.HAMMER_SPEED);

	public static final Item PICKAXE = register("eclipse_pickaxe",
			new EclipsePickaxeItem(FAST, properties(FAST, Balance.PICKAXE_DAMAGE, Balance.PICKAXE_ATTACK_SPEED)));
	public static final Item AXE = register("eclipse_axe",
			new EclipseAxeItem(FAST, properties(FAST, Balance.AXE_DAMAGE, Balance.AXE_ATTACK_SPEED)));
	public static final Item SHOVEL = register("eclipse_shovel",
			new EclipseShovelItem(FAST, properties(FAST, Balance.SHOVEL_DAMAGE, Balance.SHOVEL_ATTACK_SPEED)));
	public static final Item HOE = register("eclipse_hoe",
			new EclipseHoeItem(FAST, properties(FAST, Balance.HOE_DAMAGE, Balance.HOE_ATTACK_SPEED)));
	public static final Item HAMMER = register("eclipse_hammer",
			new EclipseHammerItem(HEAVY, properties(HEAVY, Balance.HAMMER_DAMAGE, Balance.HAMMER_ATTACK_SPEED)));
	public static final List<Item> ALL = List.of(PICKAXE, AXE, SHOVEL, HOE, HAMMER);

	private ModItems() {
	}

	/** A player's bare hand has 1 damage and 4 attack speed, the item adds the rest. */
	private static Item.Properties properties(Tier tier, float shownDamage, float shownSpeed) {
		return new Item.Properties().fireResistant().rarity(Rarity.EPIC)
				.attributes(DiggerItem.createAttributes(tier, shownDamage - 1, shownSpeed - 4));
	}

	private static Item register(String name, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, EclipseTools.id(name), item);
	}

	public static void addTooltip(List<Component> lines, ItemStack stack, int count, Object... numbers) {
		for (int i = 1; i <= count; i++) {
			// Every line gets the same numbers, so the text says which one it wants with %1$s, %2$s...
			lines.add(Component.translatable("tooltip." + stack.getDescriptionId().substring("item.".length()) + "." + i, numbers).withStyle(ChatFormatting.GRAY));
		}
	}

	static void init() {
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, EclipseTools.id("tools"), FabricItemGroup.builder()
				.title(Component.translatable("itemGroup.eclipsetools"))
				.icon(() -> new ItemStack(PICKAXE))
				.displayItems((parameters, output) -> ALL.forEach(output::accept)).build());
	}
}
