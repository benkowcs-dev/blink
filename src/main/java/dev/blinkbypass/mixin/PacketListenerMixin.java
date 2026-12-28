package dev.blinkbypass.mixin;

import dev.blinkbypass.BlinkCore;
import dev.blinkbypass.PacketLine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.network.protocol.game.ClientboundStartConfigurationPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class PacketListenerMixin {
	@Unique
	private static void blinkbypass$release() {
		if (Minecraft.getInstance().isSameThread()) {
			PacketLine.stop();
		}
	}

	@Inject(method = "handleMovePlayer", at = @At("HEAD"))
	private void blinkbypass$before(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
		blinkbypass$release();
	}

	@Inject(method = "handleMovePlayer", at = @At("TAIL"))
	private void blinkbypass$after(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
		LocalPlayer p = Minecraft.getInstance().player;
		if (p != null) {
			BlinkCore.onSetback(p);
		}
	}

	@Inject(method = "handleRespawn", at = @At("HEAD"))
	private void blinkbypass$respawn(ClientboundRespawnPacket packet, CallbackInfo ci) {
		blinkbypass$release();
	}

	@Inject(method = "handlePlayerCombatKill", at = @At("HEAD"))
	private void blinkbypass$death(ClientboundPlayerCombatKillPacket packet, CallbackInfo ci) {
		blinkbypass$release();
	}

	@Inject(method = "handleConfigurationStart", at = @At("HEAD"))
	private void blinkbypass$configure(ClientboundStartConfigurationPacket packet, CallbackInfo ci) {
		blinkbypass$release();
	}
}
