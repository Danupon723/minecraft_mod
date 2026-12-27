package danupon.eclipsearmor;

import com.mojang.math.Transformation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A pillar made of a block display: looks like stone, touches no blocks, is never saved and removes itself. */
public class StonePillar extends Display.BlockDisplay {
	private static final Block[] BLOCKS = {Blocks.STONE, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.TUFF};
	private static final int RISE = 4;
	private static final int STAY = 24;
	private static final int SINK = 8;

	private final float width;
	private final float height;
	private final Quaternionf tilt;
	private int age;

	private StonePillar(ServerLevel level, float width, float height, Quaternionf tilt) {
		super(EntityType.BLOCK_DISPLAY, level);
		this.width = width;
		this.height = height;
		this.tilt = tilt;
		this.shape(0.01F, 0);
	}

	static void spawnRing(ServerLevel level, Vec3 center, double radius, int count) {
		RandomSource random = level.random;
		for (int i = 0; i < count; i++) {
			double angle = Math.PI * 2 * i / count + radius;
			double x = center.x + Math.cos(angle) * radius;
			double z = center.z + Math.sin(angle) * radius;
			double y = groundAt(level, x, center.y, z);
			// In a chunk that does not tick, a pillar could never sink again.
			if (Double.isNaN(y) || !level.isPositionEntityTicking(BlockPos.containing(x, y, z))) {
				continue;
			}
			// Leaning outwards a little, like spikes pushed out of the ground.
			Quaternionf tilt = new Quaternionf().rotationAxis(0.25F, new Vector3f((float) Math.sin(angle), 0, (float) -Math.cos(angle)));
			StonePillar pillar = new StonePillar(level, 0.45F + random.nextFloat() * 0.3F, 1.1F + random.nextFloat() * 1.1F, tilt);
			pillar.setBlockState(BLOCKS[random.nextInt(BLOCKS.length)].defaultBlockState());
			pillar.setPos(x, y + 0.05, z); // Above ground, because the light is taken from here.
			level.addFreshEntity(pillar);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, pillar.getBlockState()), x, y + 0.2, z, 14, 0.25, 0.2, 0.25, 0.15);
		}
	}

	/** Top of the first solid block between one above and four below the player's feet. */
	private static double groundAt(ServerLevel level, double x, double startY, double z) {
		BlockPos.MutableBlockPos pos = BlockPos.containing(x, startY + 1, z).mutable();
		for (int i = 0; i < 6; i++, pos.move(0, -1, 0)) {
			var shape = level.getBlockState(pos).getCollisionShape(level, pos);
			if (!shape.isEmpty()) {
				return pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
			}
		}
		return Double.NaN;
	}

	private void shape(float currentHeight, int duration) {
		Vector3f corner = new Vector3f(-this.width / 2, 0, -this.width / 2).rotate(this.tilt).sub(0, 0.2F, 0);
		this.setTransformationInterpolationDelay(0);
		this.setTransformationInterpolationDuration(duration);
		this.setTransformation(new Transformation(corner, this.tilt, new Vector3f(this.width, currentHeight, this.width), null));
	}

	@Override
	public void tick() {
		super.tick();
		this.age++;
		if (this.age == 2) {
			this.shape(this.height, RISE);
		} else if (this.age == RISE + STAY) {
			this.shape(0.01F, SINK);
		} else if (this.age >= RISE + STAY + SINK) {
			this.discard();
		}
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}
}
