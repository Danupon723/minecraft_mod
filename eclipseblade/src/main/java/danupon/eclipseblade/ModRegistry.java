package danupon.eclipseblade;

import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public final class ModRegistry {
	// Particles come first: the swords refer to them.
	public static final SimpleParticleType ECLIPSE_SLASH = particle("eclipse_slash", true);
	public static final SimpleParticleType ECLIPSE_SMASH = particle("eclipse_smash", true);
	public static final SimpleParticleType ECLIPSE_HIT = particle("eclipse_hit", false);
	public static final SimpleParticleType EARTH_SLASH = particle("earth_slash", true);
	public static final SimpleParticleType EARTH_HIT = particle("earth_hit", false);
	public static final SimpleParticleType WATER_SLASH = particle("water_slash", true);
	public static final SimpleParticleType WATER_HIT = particle("water_hit", false);
	public static final SimpleParticleType WIND_SLASH = particle("wind_slash", true);
	public static final SimpleParticleType WIND_HIT = particle("wind_hit", false);
	public static final SimpleParticleType FIRE_SLASH = particle("fire_slash", true);
	public static final SimpleParticleType FIRE_HIT = particle("fire_hit", false);
	public static final SimpleParticleType BLOOD_DROP = particle("blood_drop", false);

	public static final ComboSwordItem ECLIPSE_BLADE = Registry.register(
			BuiltInRegistries.ITEM, EclipseBlade.id("eclipse_blade"), new EclipseBladeItem(new Item.Properties()));

	public static final ElementalSwordItem EARTH_BLADE = Registry.register(
			BuiltInRegistries.ITEM, EclipseBlade.id("earth_blade"), new EarthBladeItem(new Item.Properties()));
	public static final ElementalSwordItem WATER_BLADE = Registry.register(
			BuiltInRegistries.ITEM, EclipseBlade.id("water_blade"), new WaterBladeItem(new Item.Properties()));
	public static final ElementalSwordItem WIND_BLADE = Registry.register(
			BuiltInRegistries.ITEM, EclipseBlade.id("wind_blade"), new WindBladeItem(new Item.Properties()));
	public static final ElementalSwordItem FIRE_BLADE = Registry.register(
			BuiltInRegistries.ITEM, EclipseBlade.id("fire_blade"), new FireBladeItem(new Item.Properties()));

	public static final List<ComboSwordItem> SWORDS = List.of(ECLIPSE_BLADE, EARTH_BLADE, WATER_BLADE, WIND_BLADE, FIRE_BLADE);

	public static final EntityType<StoneSpikeEntity> STONE_SPIKE = entity("stone_spike",
			EntityType.Builder.<StoneSpikeEntity>of(StoneSpikeEntity::new, MobCategory.MISC).sized(0.8F, 1.8F).clientTrackingRange(6).updateInterval(20));
	public static final EntityType<WaterPrisonEntity> WATER_PRISON = entity("water_prison",
			EntityType.Builder.<WaterPrisonEntity>of(WaterPrisonEntity::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(6).updateInterval(5));
	public static final EntityType<FireDragonEntity> FIRE_DRAGON = entity("fire_dragon",
			EntityType.Builder.<FireDragonEntity>of(FireDragonEntity::new, MobCategory.MISC).sized(0.9F, 0.9F).clientTrackingRange(6).updateInterval(10));

	public static final TagKey<EntityType<?>> WATER_PRISON_IMMUNE = TagKey.create(Registries.ENTITY_TYPE, EclipseBlade.id("water_prison_immune"));

	public static final Holder<MobEffect> BLEEDING = Registry.registerForHolder(
			BuiltInRegistries.MOB_EFFECT, EclipseBlade.id("bleeding"), new BleedingEffect());

	public static final Holder<MobEffect> IMPRISONED = Registry.registerForHolder(
			BuiltInRegistries.MOB_EFFECT, EclipseBlade.id("water_prison"), new Imprisoned());

	/** Where a target of the water prison is held. */
	public static final AttachmentType<Vec3> HELD_AT = AttachmentRegistry.create(EclipseBlade.id("held_at"));

	public static final AttachmentType<Bleeding.Wound> WOUND = AttachmentRegistry.create(
			EclipseBlade.id("wound"), builder -> builder.initializer(Bleeding.Wound::new).persistent(Bleeding.Wound.CODEC));

	public static final ResourceKey<DamageType> BLEEDING_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, EclipseBlade.id("bleeding"));
	public static final ResourceKey<DamageType> WAVE_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, EclipseBlade.id("crescent_wave"));
	public static final ResourceKey<DamageType> EARTH_SLAM_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, EclipseBlade.id("earth_slam"));
	public static final ResourceKey<DamageType> FIRE_RING_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, EclipseBlade.id("fire_ring"));
	public static final ResourceKey<DamageType> WATER_WAVE_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, EclipseBlade.id("water_wave"));
	public static final ResourceKey<DamageType> WIND_BLADES_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, EclipseBlade.id("wind_blades"));
	public static final ResourceKey<DamageType> STONE_SPEARS_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, EclipseBlade.id("stone_spears"));
	public static final ResourceKey<DamageType> FIRE_DRAGON_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, EclipseBlade.id("fire_dragon"));
	public static final ResourceKey<DamageType> GALE_STEP_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, EclipseBlade.id("gale_step"));

	private ModRegistry() {
	}

	private static SimpleParticleType particle(String name, boolean alwaysShow) {
		return Registry.register(BuiltInRegistries.PARTICLE_TYPE, EclipseBlade.id(name), FabricParticleTypes.simple(alwaysShow));
	}

	private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, EclipseBlade.id(name), builder.noSave().noSummon().fireImmune().build(name));
	}

	static void init() {
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT)
				.register(entries -> entries.addAfter(Items.NETHERITE_SWORD, SWORDS.toArray(new ComboSwordItem[0])));
	}
}
