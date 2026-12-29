package danupon.elementalbows;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

public final class ModRegistry {
	private static final Map<Element, ElementalBowItem> BOWS = new EnumMap<>(Element.class);

	public static final EntityType<ElementalArrow> ARROW = Registry.register(BuiltInRegistries.ENTITY_TYPE, ElementalBows.id("arrow"),
			EntityType.Builder.<ElementalArrow>of(ElementalArrow::new, MobCategory.MISC)
					.sized(0.5F, 0.5F).eyeHeight(0.13F).clientTrackingRange(6).updateInterval(20).build("arrow"));
	public static final EntityType<SkillZone> SKILL_ZONE = skillEntity("skill_zone",
			EntityType.Builder.<SkillZone>of(SkillZone::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(8).updateInterval(20));
	public static final EntityType<GaleArrow> GALE_ARROW = skillEntity("gale_arrow",
			EntityType.Builder.<GaleArrow>of(GaleArrow::new, MobCategory.MISC).sized(0.4F, 0.4F).clientTrackingRange(8).updateInterval(1));
	public static final EntityType<Phoenix> PHOENIX = skillEntity("phoenix",
			EntityType.Builder.<Phoenix>of(Phoenix::new, MobCategory.MISC).sized(1.0F, 1.0F).clientTrackingRange(8).updateInterval(2));

	/** Bosses the whirlpool damages but cannot drag. */
	public static final TagKey<EntityType<?>> WHIRLPOOL_IMMUNE = TagKey.create(Registries.ENTITY_TYPE, ElementalBows.id("whirlpool_immune"));

	public static final Holder<MobEffect> BLEEDING = Registry.registerForHolder(
			BuiltInRegistries.MOB_EFFECT, ElementalBows.id("bleeding"), new BleedingEffect());

	/** A white pixel, tinted by the client. Sent by nobody: the client makes them itself. */
	public static final SimpleParticleType MOTE = Registry.register(
			BuiltInRegistries.PARTICLE_TYPE, ElementalBows.id("mote"), FabricParticleTypes.simple());

	public static final ResourceKey<DamageType> ECLIPSE_RAIN = damage("eclipse_rain");
	public static final ResourceKey<DamageType> METEOR = damage("meteor");
	public static final ResourceKey<DamageType> WHIRLPOOL = damage("whirlpool");
	public static final ResourceKey<DamageType> SPLIT_GALE = damage("split_gale");
	public static final ResourceKey<DamageType> PHOENIX_SHOT = damage("phoenix_shot");
	public static final ResourceKey<DamageType> BLEEDING_DAMAGE = damage("bleeding");

	private ModRegistry() {
	}

	public static ElementalBowItem bow(Element element) {
		return BOWS.get(element);
	}

	public static List<ElementalBowItem> bows() {
		return List.copyOf(BOWS.values());
	}

	private static ResourceKey<DamageType> damage(String name) {
		return ResourceKey.create(Registries.DAMAGE_TYPE, ElementalBows.id(name));
	}

	/** Skills live for seconds, so they are never written to the world. */
	private static <T extends Entity> EntityType<T> skillEntity(String name, EntityType.Builder<T> builder) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ElementalBows.id(name), builder.noSave().noSummon().fireImmune().build(name));
	}

	static void init() {
		for (Element element : Element.values()) {
			BOWS.put(element, Registry.register(BuiltInRegistries.ITEM, ElementalBows.id(element.key + "_bow"),
					new ElementalBowItem(element, new Item.Properties().durability(1200).rarity(Rarity.EPIC).fireResistant())));
		}
		CreativeModeTab tab = FabricItemGroup.builder()
				.title(Component.translatable("itemGroup.elementalbows"))
				.icon(() -> new ItemStack(bow(Element.ECLIPSE)))
				.displayItems((parameters, output) -> BOWS.values().forEach(output::accept))
				.build();
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, ElementalBows.id("bows"), tab);
	}
}
