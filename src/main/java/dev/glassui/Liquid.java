package dev.glassui;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Liquid {
	public static final int MAX = 8;
	private static final Logger LOG = LoggerFactory.getLogger("glassui");
	private static final int DATA = 16 * (5 + MAX * 2);
	private static final int PANELS = 4;
	private static final int LEVELS = 2;
	private static final RenderPipeline DOWN = blur("down");
	private static final RenderPipeline UP = blur("up");
	private static final RenderPipeline GLASS = base("liquid")
		.withUniform("LiquidData", UniformType.UNIFORM_BUFFER)
		.withSampler("Frost")
		.withBlend(BlendFunction.TRANSLUCENT)
		.build();

	private static final List<Panel> queue = new ArrayList<>();
	private static final Map<String, String> sources = new HashMap<>();
	private static final TextureTarget[] levels = new TextureTarget[LEVELS + 1];
	private static final GpuBuffer[] buffers = new GpuBuffer[PANELS];
	private static ByteBuffer block;
	private static boolean broken;

	private Liquid() {
	}

	static RenderPipeline.Builder base(String name) {
		return RenderPipeline.builder()
			.withLocation(id("pipeline/" + name))
			.withVertexShader(id("screen"))
			.withFragmentShader(id(name))
			.withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES)
			.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
			.withDepthWrite(false)
			.withCull(false);
	}

	private static RenderPipeline blur(String name) {
		return base(name).withSampler("Source").withoutBlend().build();
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("glassui", path);
	}

	public static void add(Panel panel) {
		if (queue.size() < PANELS) {
			queue.add(panel);
		}
	}

	public static void draw() {
		if (queue.isEmpty()) {
			return;
		}
		List<Panel> panels = new ArrayList<>(queue);
		queue.clear();
		if (broken) {
			return;
		}
		try {
			paint(panels);
		} catch (RuntimeException e) {
			broken = true;
			LOG.error("glass", e);
		}
	}

	static String source(Identifier id, ShaderType type) {
		return sources.computeIfAbsent(id.getPath() + (type == ShaderType.VERTEX ? ".vsh" : ".fsh"), name -> {
			try (InputStream in = Liquid.class.getResourceAsStream("/assets/glassui/shaders/" + name)) {
				return new String(in.readAllBytes(), StandardCharsets.UTF_8);
			} catch (IOException e) {
				throw new IllegalStateException(name, e);
			}
		});
	}

	private static void paint(List<Panel> panels) {
		GpuDevice device = RenderSystem.getDevice();
		for (RenderPipeline pipeline : new RenderPipeline[] {DOWN, UP, GLASS}) {
			if (!device.precompilePipeline(pipeline, Liquid::source).isValid()) {
				throw new IllegalStateException(pipeline.toString());
			}
		}
		if (block == null) {
			block = MemoryUtil.memAlloc(DATA);
			for (int i = 0; i < PANELS; i++) {
				buffers[i] = device.createBuffer(() -> "glassui data", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, DATA);
			}
		}
		Minecraft mc = Minecraft.getInstance();
		RenderTarget main = mc.getMainRenderTarget();
		for (int i = 0; i < levels.length; i++) {
			int w = Math.max(1, main.width >> i);
			int h = Math.max(1, main.height >> i);
			if (levels[i] == null) {
				levels[i] = new TextureTarget("glassui " + i, w, h, false);
			} else if (levels[i].width != w || levels[i].height != h) {
				levels[i].resize(w, h);
			}
		}
		CommandEncoder encoder = device.createCommandEncoder();
		encoder.copyTextureToTexture(main.getColorTexture(), levels[0].getColorTexture(), 0, 0, 0, 0, 0, main.width, main.height);
		GpuSampler smooth = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
		for (int i = 0; i < LEVELS; i++) {
			pass(encoder, DOWN, levels[i], levels[i + 1], smooth);
		}
		for (int i = LEVELS; i > 1; i--) {
			pass(encoder, UP, levels[i], levels[i - 1], smooth);
		}
		float s = mc.getWindow().getGuiScale();
		for (int i = 0; i < panels.size(); i++) {
			Panel p = panels.get(i);
			write(p, main, s);
			encoder.writeToBuffer(buffers[i].slice(), block);
			int left = clamp((int) ((p.x - 34.0F) * s), main.width);
			int right = clamp((int) ((p.x + p.w + 34.0F) * s), main.width);
			int top = clamp((int) ((p.y - 34.0F) * s), main.height);
			int bottom = clamp((int) ((p.y + p.h + 40.0F) * s), main.height);
			if (right <= left || bottom <= top) {
				continue;
			}
			try (RenderPass pass = encoder.createRenderPass(() -> "glassui panel", main.getColorTextureView(), OptionalInt.empty())) {
				pass.setPipeline(GLASS);
				pass.setUniform("LiquidData", buffers[i]);
				pass.bindTexture("Frost", levels[1].getColorTextureView(), smooth);
				pass.enableScissor(left, main.height - bottom, right - left, bottom - top);
				pass.draw(0, 3);
			}
		}
	}

	private static int clamp(int value, int max) {
		return Math.max(0, Math.min(max, value));
	}

	private static void pass(CommandEncoder encoder, RenderPipeline pipeline, TextureTarget from, TextureTarget to, GpuSampler sampler) {
		try (RenderPass pass = encoder.createRenderPass(() -> "glassui blur", to.getColorTextureView(), OptionalInt.empty())) {
			pass.setPipeline(pipeline);
			pass.bindTexture("Source", from.getColorTextureView(), sampler);
			pass.draw(0, 3);
		}
	}

	private static void write(Panel p, RenderTarget main, float s) {
		block.clear();
		Std140Builder out = Std140Builder.intoBuffer(block);
		out.putVec4(main.width, main.height, s, 0.0F);
		out.putVec4(p.x * s, p.y * s, p.w * s, p.h * s);
		out.putVec4(p.corner * s, p.bezel * s, p.alpha, 0.0F);
		out.putVec4(p.controls.size(), p.content, 0.0F, p.hoverW * s);
		out.putVec4(p.hoverX * s, p.hoverY * s, p.hover * p.content, p.hoverH * s);
		for (int i = 0; i < MAX; i++) {
			Panel.Control c = i < p.controls.size() ? p.controls.get(i) : null;
			out.putVec4(c == null ? 0.0F : c.x() * s, c == null ? 0.0F : c.y() * s, c == null ? 0.0F : c.w() * s, c == null ? 0.0F : c.h() * s);
		}
		for (int i = 0; i < MAX; i++) {
			Panel.Control c = i < p.controls.size() ? p.controls.get(i) : null;
			out.putVec4(c == null ? 0.0F : c.head() * s, c == null ? 0.0F : c.tail() * s, c == null ? 0.0F : c.press(), c == null ? 0.0F : c.radius() * s);
		}
		block.position(0).limit(DATA);
	}
}
