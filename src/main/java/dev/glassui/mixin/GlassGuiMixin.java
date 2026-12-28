package dev.glassui.mixin;

import dev.glassui.GlassHud;
import dev.glassui.GlassScreen;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class GlassGuiMixin {
	@Inject(method = "render", at = @At("TAIL"))
	private void glassui$hud(GuiGraphics g, DeltaTracker tracker, CallbackInfo ci) {
		if (!Minecraft.getInstance().options.hideGui) {
			GlassHud.render(g);
		}
	}

	@Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
	private void glassui$crosshair(GuiGraphics g, DeltaTracker tracker, CallbackInfo ci) {
		if (Minecraft.getInstance().screen instanceof GlassScreen) {
			ci.cancel();
		}
	}
}
