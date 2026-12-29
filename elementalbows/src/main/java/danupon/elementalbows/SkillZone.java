package danupon.elementalbows;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The place where Eclipse Rain, Meteor Shot or Whirlpool happens. Its position is the middle of the area. */
public class SkillZone extends Entity {
	private static final EntityDataAccessor<Byte> ELEMENT = SynchedEntityData.defineId(SkillZone.class, EntityDataSerializers.BYTE);
	/** How far above the zone falling things start: lower under a roof. */
	private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(SkillZone.class, EntityDataSerializers.FLOAT);
	/** Game time of the start, so a player who arrives late sees the right moment. */
	private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(SkillZone.class, EntityDataSerializers.LONG);

	public static final int RAIN_WAVES = 4;
	public static final int RAIN_INTERVAL = 10;
	public static final float RAIN_DAMAGE = 7.0F;
	public static final int METEOR_DELAY = 20;
	public static final float METEOR_DAMAGE = 28.0F;
	public static final double METEOR_HEIGHT = 20.0;
	private static final double METEOR_LAUNCH = 0.75;
	public static final int WHIRL_TICKS = 60;
	public static final int WHIRL_INTERVAL = 20;
	public static final float WHIRL_DAMAGE = 5.0F;
	private static final double WHIRL_PULL = 0.28;
	/** The visuals fade out after the last blow. */
	private static final int AFTERGLOW = 8;

	private UUID shooter;

	public SkillZone(EntityType<? extends SkillZone> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	static void start(ServerLevel level, ServerPlayer shooter, Element element, Vec3 at) {
		SkillZone zone = new SkillZone(ModRegistry.SKILL_ZONE, level);
		zone.shooter = shooter.getUUID();
		zone.setPos(at);
		double roof = Targets.wall(level, zone, at, at.add(0.0, METEOR_HEIGHT, 0.0)).getLocation().y - at.y;
		zone.entityData.set(ELEMENT, (byte) element.ordinal());
		zone.entityData.set(HEIGHT, (float) roof);
		zone.entityData.set(START, level.getGameTime());
		level.addFreshEntity(zone);
		if (element == Element.WATER) {
			ModSounds.play(level, at, element, ModSounds.Kind.IMPACT, 1.0F);
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(ELEMENT, (byte) 0);
		builder.define(HEIGHT, 0.0F);
		builder.define(START, 0L);
	}

	public Element element() {
		return Element.byId(this.entityData.get(ELEMENT));
	}

	public float height() {
		return this.entityData.get(HEIGHT);
	}

	/** Ticks since the arrow landed, for the renderer. */
	public float age(float partialTick) {
		return this.level().getGameTime() - this.entityData.get(START) + partialTick;
	}

	public static float radius(Element element) {
		return element == Element.EARTH ? 3.0F : 4.0F;
	}

	/** The tick of the last blow. */
	public static int duration(Element element) {
		return switch (element) {
			case EARTH -> METEOR_DELAY;
			case WATER -> WHIRL_TICKS;
			default -> RAIN_WAVES * RAIN_INTERVAL;
		};
	}

	@Override
	public void tick() {
		super.tick();
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}
		ServerPlayer owner = Targets.shooter(level, this.shooter);
		Element element = this.element();
		if (owner == null || this.tickCount > duration(element) + AFTERGLOW) {
			this.discard();
			return;
		}
		if (this.tickCount <= duration(element)) {
			switch (element) {
				case EARTH -> this.meteor(level, owner);
				case WATER -> this.whirl(level, owner);
				default -> this.rain(level, owner);
			}
		}
	}

	private void rain(ServerLevel level, ServerPlayer owner) {
		if (this.tickCount % RAIN_INTERVAL != 0) {
			return;
		}
		for (LivingEntity target : Targets.inRadius(owner, level, this, this.position(), radius(Element.ECLIPSE))) {
			Targets.hurt(owner, this, target, ModRegistry.ECLIPSE_RAIN, RAIN_DAMAGE);
		}
		ModSounds.play(level, this.position(), Element.ECLIPSE, ModSounds.Kind.IMPACT, 1.0F);
		Payloads.burst(level, Element.ECLIPSE, this.position(), radius(Element.ECLIPSE));
	}

	private void meteor(ServerLevel level, ServerPlayer owner) {
		if (this.tickCount != METEOR_DELAY) {
			return;
		}
		for (LivingEntity target : Targets.inRadius(owner, level, this, this.position(), radius(Element.EARTH))) {
			if (Targets.hurt(owner, this, target, ModRegistry.METEOR, METEOR_DAMAGE)) {
				Vec3 motion = target.getDeltaMovement();
				double lift = METEOR_LAUNCH * Targets.pushable(target);
				Targets.setMotion(target, new Vec3(motion.x, Math.max(motion.y, lift), motion.z));
			}
		}
		ModSounds.play(level, this.position(), Element.EARTH, ModSounds.Kind.IMPACT, 1.5F);
		Payloads.burst(level, Element.EARTH, this.position(), radius(Element.EARTH));
	}

	private void whirl(ServerLevel level, ServerPlayer owner) {
		boolean blow = this.tickCount % WHIRL_INTERVAL == 0;
		for (LivingEntity target : Targets.inRadius(owner, level, this, this.position(), radius(Element.WATER))) {
			if (!target.getType().is(ModRegistry.WHIRLPOOL_IMMUNE)) {
				this.pull(target);
			}
			if (blow) {
				Targets.hurt(owner, this, target, ModRegistry.WHIRLPOOL, WHIRL_DAMAGE);
			}
		}
	}

	private void pull(LivingEntity target) {
		double strength = Targets.pushable(target);
		if (strength <= 0.0) {
			return;
		}
		Vec3 way = this.position().subtract(target.position()).multiply(1.0, 0.0, 1.0);
		double distance = way.length();
		double speed = Math.min(WHIRL_PULL, distance * 0.3) * strength;
		Vec3 wanted = distance < 0.05 ? Vec3.ZERO : way.scale(speed / distance);
		Vec3 motion = target.getDeltaMovement();
		// Down, but not up: nobody is thrown out of the pool.
		Targets.setMotion(target, new Vec3(motion.x * (1.0 - strength) + wanted.x, Math.min(motion.y, 0.1), motion.z * (1.0 - strength) + wanted.z));
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return this.getBoundingBox().inflate(5.0, 1.0, 5.0).expandTowards(0.0, this.height(), 0.0);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 128.0 * 128.0;
	}

	@Override
	public PushReaction getPistonPushReaction() {
		return PushReaction.IGNORE;
	}

	@Override
	public boolean isIgnoringBlockTriggers() {
		return true;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
