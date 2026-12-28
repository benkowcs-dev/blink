package dev.glassui.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.glassui.Liquid;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiRenderer.class)
public class GlassRendererMixin {
	@Inject(method = "render", at = @At("HEAD"))
	private void glassui$panels(GpuBufferSlice fog, CallbackInfo ci) {
		Liquid.draw();
	}
}
