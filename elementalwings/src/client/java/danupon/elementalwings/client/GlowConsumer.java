package danupon.elementalwings.client;

import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * Entity shaders darken a face by its direction, even at full light. Glowing parts should not be darkened,
 * so every normal is passed on as "up", which the shader leaves at full brightness.
 */
final class GlowConsumer implements VertexConsumer {
	static final GlowConsumer INSTANCE = new GlowConsumer();
	private VertexConsumer target;

	private GlowConsumer() {
	}

	GlowConsumer to(VertexConsumer target) {
		this.target = target;
		return this;
	}

	@Override
	public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
		this.target.addVertex(x, y, z, color, u, v, overlay, light, 0, 1, 0);
	}

	@Override
	public VertexConsumer addVertex(float x, float y, float z) {
		this.target.addVertex(x, y, z);
		return this;
	}

	@Override
	public VertexConsumer setColor(int r, int g, int b, int a) {
		this.target.setColor(r, g, b, a);
		return this;
	}

	@Override
	public VertexConsumer setUv(float u, float v) {
		this.target.setUv(u, v);
		return this;
	}

	@Override
	public VertexConsumer setUv1(int u, int v) {
		this.target.setUv1(u, v);
		return this;
	}

	@Override
	public VertexConsumer setUv2(int u, int v) {
		this.target.setUv2(u, v);
		return this;
	}

	@Override
	public VertexConsumer setNormal(float x, float y, float z) {
		this.target.setNormal(0, 1, 0);
		return this;
	}
}
