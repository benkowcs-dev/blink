package dev.glassui;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class GlassGhost {
	private static final Logger LOG = LoggerFactory.getLogger("glassui");
	private static final int DATA = 128 + 16 * 31;
	private static final float PIXEL = 0.9375F / 16.0F;
	private static final float[][] PARTS = {
		{0, 28, 0, 4, 4, 4, 24},
		{0, 18, 0, 4, 6, 2, 24},
		{-6, 18, 0, 2, 6, 2, 22},
		{6, 18, 0, 2, 6, 2, 22},
		{-2, 6, 0, 2, 6, 2, 12},
		{2, 6, 0, 2, 6, 2, 12}
	};
	private static final RenderPipeline PIPELINE = Liquid.base("ghost")
		.withUniform("BodyData", UniformType.UNIFORM_BUFFER)
		.withSampler("SceneColor")
		.withSampler("SceneDepth")
		.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
		.withDepthWrite(true)
		.withoutBlend()
		.build();

	private static final float[] boxes = new float[96];
	private static final Spring warn = new Spring(0.0F, 90.0F, 1.0F);
	private static final Spring seen = new Spring(0.0F, 320.0F, 1.0F);
	private static final Spring size = new Spring(1.0F, 420.0F, 0.55F);
	private static Vec3 at;
	private static float yaw;
	private static float stride;
	private static float swing;
	private static boolean visible;
	private static boolean red;
	private static float ripple;
	private static float time;
	private static long last;
	private static TextureTarget scene;
	private static GpuBuffer data;
	private static ByteBuffer block;
	private static boolean broken;

	private GlassGhost() {
	}

	public static void jump() {
		ripple = 1.0F;
		size.value = 0.90F;
		size.velocity = 0.0F;
	}

	public static void show(Vec3 position, float facing, boolean on, boolean warning, float walk, float speed) {
		red = warning;
		visible = on && position != null;
		if (position != null && (at == null || at.distanceToSqr(position) > 1.0E-6)) {
			at = position;
			yaw = facing;
			stride = walk;
			swing = Math.min(1.0F, speed);
		}
	}

	public static boolean isBroken() {
		return broken;
	}

	private static void pose(Vec3 camera) {
		double angle = Math.toRadians(yaw);
		float sin = (float) Math.sin(angle);
		float cos = (float) Math.cos(angle);
		float scale = PIXEL * size.value;
		float bx = (float) (at.x - camera.x);
		float by = (float) (at.y - camera.y);
		float bz = (float) (at.z - camera.z);
		float step = Mth.cos(stride * 0.6662F) * swing;
		float[] turns = {0.0F, 0.0F, -step, step, step * 1.4F, -step * 1.4F};
		for (int i = 0; i < PARTS.length; i++) {
			float[] part = PARTS[i];
			float s = (float) Math.sin(turns[i]);
			float c = (float) Math.cos(turns[i]);
			float up = part[1] - part[6];
			float px = part[0];
			float py = part[6] + up * c - part[2] * s;
			float pz = up * s + part[2] * c;
			int k = i * 16;
			k = put(k, cos, 0.0F, sin, part[3] * scale);
			k = put(k, -s * sin, c, s * cos, part[4] * scale);
			k = put(k, -c * sin, -s, c * cos, part[5] * scale);
			put(k, bx + (px * cos - pz * sin) * scale, by + py * scale, bz + (px * sin + pz * cos) * scale, (i == 0 ? 0.085F : 0.058F) * size.value);
		}
	}

	private static int put(int k, float x, float y, float z, float w) {
		boxes[k] = x;
		boxes[k + 1] = y;
		boxes[k + 2] = z;
		boxes[k + 3] = w;
		return k + 4;
	}

	public static void draw(Matrix4f view, Matrix4f projection, LevelRenderState state, Vec3 camera) {
		long now = Util.getNanos();
		float dt = last == 0L ? 0.0F : Math.min(0.1F, (now - last) / 1.0E9F);
		last = now;
		time = (time + dt) % 3600.0F;
		ripple *= (float) Math.exp(-dt * 6.0F);
		warn.target = red ? 1.0F : 0.0F;
		warn.update(dt);
		seen.target = visible ? 1.0F : 0.0F;
		seen.update(dt);
		size.target = 1.0F;
		size.update(dt);
		if (at == null || broken) {
			return;
		}
		double away = at.add(0.0, 1.0, 0.0).distanceTo(camera);
		float opacity = Mth.clamp(seen.value, 0.0F, 1.0F) * (float) Mth.clamp((away - 0.9) / 0.9, 0.0, 1.0);
		if (opacity < 0.02F || away > 64.0) {
			return;
		}
		pose(camera);
		try {
			paint(view, projection, state, opacity);
		} catch (RuntimeException e) {
			broken = true;
			LOG.error("ghost", e);
		}
	}

	private static void paint(Matrix4f view, Matrix4f projection, LevelRenderState state, float opacity) {
		GpuDevice device = RenderSystem.getDevice();
		if (!device.precompilePipeline(PIPELINE, Liquid::source).isValid()) {
			throw new IllegalStateException("ghost shader");
		}
		RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
		if (scene == null) {
			scene = new TextureTarget("glassui ghost", main.width, main.height, true);
			block = MemoryUtil.memAlloc(DATA);
			data = device.createBuffer(() -> "glassui ghost", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, DATA);
		} else if (scene.width != main.width || scene.height != main.height) {
			scene.resize(main.width, main.height);
		}
		write(new Matrix4f(projection).mul(view), state, opacity);
		CommandEncoder encoder = device.createCommandEncoder();
		encoder.writeToBuffer(data.slice(), block);
		encoder.copyTextureToTexture(main.getColorTexture(), scene.getColorTexture(), 0, 0, 0, 0, 0, main.width, main.height);
		scene.copyDepthFrom(main);
		try (RenderPass pass = encoder.createRenderPass(() -> "glassui ghost", main.getColorTextureView(), OptionalInt.empty(), main.getDepthTextureView(), OptionalDouble.empty())) {
			pass.setPipeline(PIPELINE);
			pass.setUniform("BodyData", data);
			pass.bindTexture("SceneColor", scene.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
			pass.bindTexture("SceneDepth", scene.getDepthTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
			pass.draw(0, 3);
		}
	}

	private static void write(Matrix4f viewProjection, LevelRenderState state, float opacity) {
		LocalPlayer p = Minecraft.getInstance().player;
		float light = Math.max(p.level().getBrightness(LightLayer.SKY, p.blockPosition()) / 15.0F, 0.12F);
		int sky = state.skyRenderState.skyColor;
		float r = ((sky >> 16) & 0xFF) / 255.0F;
		float g = ((sky >> 8) & 0xFF) / 255.0F;
		float b = (sky & 0xFF) / 255.0F;
		float day = Mth.clamp(r * 0.3F + g * 0.55F + b * 0.35F, 0.0F, 1.0F);
		float sunY = Mth.cos(state.skyRenderState.sunAngle);
		float w = warn.value;
		block.clear();
		Std140Builder out = Std140Builder.intoBuffer(block);
		out.putMat4f(viewProjection);
		out.putMat4f(new Matrix4f(viewProjection).invert());
		out.putVec4(-Mth.sin(state.skyRenderState.sunAngle), sunY, 0.0F, Mth.clamp(sunY * 4.0F, 0.0F, 1.0F) * light);
		out.putVec4(r, g, b, light * (0.25F + 0.75F * day));
		out.putVec4(Mth.lerp(w, 0.35F, 1.0F), Mth.lerp(w, 0.85F, 0.22F), Mth.lerp(w, 1.0F, 0.20F), 1.0F);
		out.putVec4(time, ripple, 0.0F, opacity);
		float[] mid = new float[3];
		for (int i = 0; i < 6; i++) {
			for (int k = 0; k < 3; k++) {
				mid[k] += boxes[i * 16 + 12 + k] / 6.0F;
			}
		}
		float reach = 0.0F;
		for (int i = 0; i < 6; i++) {
			float x = boxes[i * 16 + 12] - mid[0];
			float y = boxes[i * 16 + 13] - mid[1];
			float z = boxes[i * 16 + 14] - mid[2];
			float hx = boxes[i * 16 + 3];
			float hy = boxes[i * 16 + 7];
			float hz = boxes[i * 16 + 11];
			reach = Math.max(reach, (float) (Math.sqrt(x * x + y * y + z * z) + Math.sqrt(hx * hx + hy * hy + hz * hz)));
		}
		out.putVec4(mid[0], mid[1], mid[2], reach + 0.12F);
		out.putVec4(0.0F, 90.0F, 0.0F, 0.0F);
		out.putVec4(0.0F, 0.0F, 0.0F, 0.0F);
		for (int i = 0; i < 24; i++) {
			out.putVec4(boxes[i * 4], boxes[i * 4 + 1], boxes[i * 4 + 2], boxes[i * 4 + 3]);
		}
		block.position(0).limit(DATA);
	}
}
