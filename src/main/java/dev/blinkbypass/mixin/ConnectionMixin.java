package dev.blinkbypass.mixin;

import dev.blinkbypass.PacketLine;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Connection.class)
public abstract class ConnectionMixin {
	@Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;Z)V", at = @At("HEAD"), cancellable = true)
	private void blinkbypass$send(Packet<?> packet, ChannelFutureListener listener, boolean flush, CallbackInfo ci) {
		if (PacketLine.onSend((Connection) (Object) this, packet, listener, flush)) {
			ci.cancel();
		}
	}

	@Inject(method = "disconnect(Lnet/minecraft/network/DisconnectionDetails;)V", at = @At("HEAD"))
	private void blinkbypass$disconnect(DisconnectionDetails details, CallbackInfo ci) {
		PacketLine.drop((Connection) (Object) this);
	}

	@Inject(method = "channelInactive", at = @At("HEAD"))
	private void blinkbypass$inactive(ChannelHandlerContext ctx, CallbackInfo ci) {
		PacketLine.drop((Connection) (Object) this);
	}
}
