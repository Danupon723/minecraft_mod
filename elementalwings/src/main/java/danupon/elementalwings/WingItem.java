package danupon.elementalwings;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public class WingItem extends Item {
	private static final Map<Element, WingItem> ITEMS = new EnumMap<>(Element.class);
	public final Element element;

	private WingItem(Element element, Properties properties) {
		super(properties);
		this.element = element;
	}

	public static WingItem get(Element element) {
		return ITEMS.get(element);
	}

	static void init() {
		for (Element element : Element.values()) {
			ITEMS.put(element, Registry.register(BuiltInRegistries.ITEM, ElementalWings.id(element.id + "_wings"),
					new WingItem(element, new Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC))));
		}
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, ElementalWings.id("wings"), FabricItemGroup.builder()
				.title(Component.translatable("itemGroup.elementalwings"))
				.icon(() -> new ItemStack(get(Element.FIRE)))
				.displayItems((parameters, output) -> ITEMS.values().forEach(output::accept))
				.build());
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		// The client changes nothing itself: the server sends back the new hand and back slot.
		return player instanceof ServerPlayer serverPlayer ? WingSlot.wearFromHand(serverPlayer, held) : InteractionResultHolder.success(held);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("tooltip.elementalwings.wear").withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable("tooltip.elementalwings.key", Component.keybind("key.elementalwings.toggle")).withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable("tooltip.elementalwings.glide").withStyle(ChatFormatting.GRAY));
	}
}
