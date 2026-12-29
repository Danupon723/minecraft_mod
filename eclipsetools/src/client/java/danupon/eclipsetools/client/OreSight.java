package danupon.eclipsetools.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Coloured ore outlines through walls. The server only says when, this looks for the ores in the loaded world. */
final class OreSight {
	private static final int SCAN_EVERY = 20;
	/** Layers of the search cube per tick, so that one search is spread over several ticks. */
	private static final int LAYERS_PER_TICK = 4;
	private static final int MAX_OUTLINES = 400;
	private static final int FADE_TICKS = 20;
	private static final int OTHER_ORE = 0xD9A6FF;
	private static final int DEBRIS = 0xFF7A3C;
	private static final Map<TagKey<Block>, Integer> COLORS = new LinkedHashMap<>();

	static {
		color("coal", 0x8A8A9A);
		color("iron", 0xF0B08A);
		color("copper", 0xFF8A50);
		color("gold", 0xFFD83A);
		color("redstone", 0xFF3030);
		color("lapis", 0x3F6BFF);
		color("diamond", 0x4DF2EE);
		color("emerald", 0x32F06A);
		color("quartz", 0xFFF4E6);
		color("netherite_scrap", DEBRIS);
	}

	/** Vanilla's line type without the depth test, which is what makes it show through walls. */
	static final RenderType LINES = RenderType.create("eclipsetools_ore_sight", DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES, 1536,
			RenderType.CompositeState.builder()
					.setShaderState(RenderStateShard.RENDERTYPE_LINES_SHADER)
					.setLineState(new RenderStateShard.LineStateShard(OptionalDouble.of(2.5)))
					.setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
					.setDepthTestState(RenderStateShard.NO_DEPTH_TEST)
					.setWriteMaskState(RenderStateShard.COLOR_WRITE)
					.setCullState(RenderStateShard.NO_CULL)
					.createCompositeState(false));

	record Ore(BlockPos pos, int color) {
	}

	private static Level level;
	private static int radius;
	private static int ticksLeft;
	private static int untilScan;
	private static Scan scan;
	private static List<Ore> ores = List.of();

	private OreSight() {
	}

	private static void color(String ore, int rgb) {
		COLORS.put(TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "ores/" + ore)), rgb);
	}

	/** -1 for everything that is not an ore. */
	static int colorOf(BlockState state) {
		if (state.is(Blocks.ANCIENT_DEBRIS)) {
			return DEBRIS;
		}
		if (!state.is(ConventionalBlockTags.ORES)) {
			return -1;
		}
		for (Map.Entry<TagKey<Block>, Integer> entry : COLORS.entrySet()) {
			if (state.is(entry.getKey())) {
				return entry.getValue();
			}
		}
		return OTHER_ORE;
	}

	static void start(int newRadius, int ticks) {
		stop();
		level = Minecraft.getInstance().level;
		radius = Math.clamp(newRadius, 1, 32);
		ticksLeft = ticks;
	}

	static void stop() {
		level = null;
		ticksLeft = 0;
		untilScan = 0;
		scan = null;
		ores = List.of();
	}

	static void tick(Minecraft client) {
		if (ticksLeft <= 0) {
			return;
		}
		if (--ticksLeft == 0 || client.level == null || client.level != level || client.player == null) {
			stop();
			return;
		}
		if (untilScan-- <= 0) {
			untilScan = SCAN_EVERY - 1;
			scan = new Scan(client.player.blockPosition(), radius);
		}
		if (scan != null && scan.advance(level, LAYERS_PER_TICK)) {
			ores = scan.result();
			scan = null;
		}
	}

	/** One search of the ball around a position, a few layers at a time. */
	static final class Scan {
		private final BlockPos centre;
		private final int radius;
		private final List<Ore> found = new ArrayList<>();
		private int x;

		Scan(BlockPos centre, int radius) {
			this.centre = centre;
			this.radius = radius;
			this.x = -radius;
		}

		/** True once everything was looked at. */
		boolean advance(Level level, int layers) {
			BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
			for (int end = Math.min(this.radius, this.x + layers - 1); this.x <= end; this.x++) {
				for (int z = -this.radius; z <= this.radius; z++) {
					if (!level.hasChunkAt(this.centre.getX() + this.x, this.centre.getZ() + z)) {
						continue;
					}
					for (int y = -this.radius; y <= this.radius; y++) {
						if (this.x * this.x + y * y + z * z > this.radius * this.radius) {
							continue;
						}
						pos.setWithOffset(this.centre, this.x, y, z);
						BlockState state = level.getBlockState(pos);
						int color = state.isAir() ? -1 : colorOf(state);
						if (color != -1) {
							this.found.add(new Ore(pos.immutable(), color));
						}
					}
				}
			}
			return this.x > this.radius;
		}

		/** Nearest first, and no more than can be drawn without trouble. */
		List<Ore> result() {
			this.found.sort(Comparator.comparingDouble(ore -> ore.pos.distSqr(this.centre)));
			return List.copyOf(this.found.subList(0, Math.min(MAX_OUTLINES, this.found.size())));
		}
	}

	static void render(WorldRenderContext context) {
		if (ores.isEmpty() || context.world() != level || context.matrixStack() == null) {
			return;
		}
		Vec3 camera = context.camera().getPosition();
		// Drawn right away and not through the shared buffers: Iris decides itself when to flush those.
		BufferBuilder lines = Tesselator.getInstance().begin(LINES.mode(), LINES.format());
		float alpha = Math.min(1, ticksLeft / (float) FADE_TICKS);
		for (Ore ore : ores) {
			// Mined since the last search.
			if (level.getBlockState(ore.pos).isAir()) {
				continue;
			}
			AABB box = new AABB(ore.pos).deflate(0.03).move(-camera.x, -camera.y, -camera.z);
			LevelRenderer.renderLineBox(context.matrixStack(), lines, box,
					(ore.color >> 16 & 255) / 255F, (ore.color >> 8 & 255) / 255F, (ore.color & 255) / 255F, alpha);
		}
		MeshData mesh = lines.build();
		if (mesh != null) {
			LINES.draw(mesh);
		}
	}
}
