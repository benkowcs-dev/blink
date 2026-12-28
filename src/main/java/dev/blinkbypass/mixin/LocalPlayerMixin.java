package dev.blinkbypass.mixin;

import dev.blinkbypass.BlinkCore;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
	@Inject(method = "tick", at = @At("HEAD"))
	private void blinkbypass$tick(CallbackInfo ci) {
		BlinkCore.onTick((LocalPlayer) (Object) this);
	}
}
