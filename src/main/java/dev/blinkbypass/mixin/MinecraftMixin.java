package dev.blinkbypass.mixin;

import dev.blinkbypass.BlinkCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class MinecraftMixin {
	@Shadow
	public HitResult hitResult;

	@Shadow
	public LocalPlayer player;

	@Shadow
	public MultiPlayerGameMode gameMode;

	@Unique
	private boolean blinkbypass$keepsBlock() {
		return BlinkCore.isOn() && player != null && hitResult != null && hitResult.getType() == HitResult.Type.BLOCK;
	}

	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void blinkbypass$click(CallbackInfoReturnable<Boolean> cir) {
		if (blinkbypass$keepsBlock()) {
			player.swing(InteractionHand.MAIN_HAND);
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
	private void blinkbypass$mine(boolean down, CallbackInfo ci) {
		if (blinkbypass$keepsBlock()) {
			if (gameMode != null) {
				gameMode.stopDestroyBlock();
			}
			ci.cancel();
		}
	}
}
