package dev.blinkbypass;

import io.netty.channel.ChannelFutureListener;
import java.util.ArrayDeque;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.phys.Vec3;

public final class PacketLine {
	private record Held(Packet<?> packet, ChannelFutureListener listener, boolean flush) {
	}

	private static final int MAX_HELD = 2000;
	private static final ArrayDeque<Held> line = new ArrayDeque<>();
	private static Connection owner;
	private static boolean holding;
	private static boolean everything;
	private static boolean releasing;
	private static long since;
	private static Vec3 known;
	private static float knownYaw;

	private PacketLine() {
	}

	public static synchronized boolean onSend(Connection connection, Packet<?> packet, ChannelFutureListener listener, boolean flush) {
		if (!(connection.getPacketListener() instanceof ClientPacketListener)) {
			return false;
		}
		if (owner != connection) {
			line.clear();
			owner = connection;
			holding = false;
			known = null;
		}
		if (releasing) {
			note(packet);
			return false;
		}
		if (!holding || urgent(packet) || line.size() >= MAX_HELD) {
			release();
			note(packet);
			return false;
		}
		if (!everything && !(packet instanceof ServerboundMovePlayerPacket)) {
			return false;
		}
		if (line.isEmpty()) {
			since = System.nanoTime();
		}
		line.addLast(new Held(packet, listener, flush));
		return true;
	}

	private static boolean urgent(Packet<?> packet) {
		return packet.isTerminal()
			|| packet instanceof ServerboundAcceptTeleportationPacket
			|| packet instanceof ServerboundInteractPacket
			|| packet instanceof ServerboundUseItemOnPacket
			|| packet instanceof ServerboundUseItemPacket
			|| packet instanceof ServerboundPlayerActionPacket;
	}

	private static void note(Packet<?> packet) {
		if (packet instanceof ServerboundMovePlayerPacket move) {
			if (move.hasPosition()) {
				known = new Vec3(move.getX(0.0), move.getY(0.0), move.getZ(0.0));
			}
			if (move.hasRotation()) {
				knownYaw = move.getYRot(0.0F);
			}
		}
	}

	public static synchronized void hold(boolean all) {
		if (holding && everything != all) {
			release();
		}
		holding = true;
		everything = all;
	}

	public static synchronized void stop() {
		holding = false;
		release();
	}

	public static synchronized int release() {
		if (releasing || line.isEmpty()) {
			return 0;
		}
		Connection connection = owner;
		int sent = 0;
		releasing = true;
		try {
			while (!line.isEmpty()) {
				Held held = line.pollFirst();
				connection.send(held.packet, held.listener, held.flush);
				sent++;
			}
		} finally {
			releasing = false;
		}
		return sent;
	}

	public static synchronized void drop(Connection connection) {
		if (owner == connection) {
			line.clear();
			holding = false;
			owner = null;
			known = null;
		}
	}

	public static synchronized void moved(Vec3 position) {
		known = position;
	}

	public static synchronized long heldMillis() {
		return line.isEmpty() ? 0L : (System.nanoTime() - since) / 1_000_000L;
	}

	public static synchronized Vec3 known() {
		return known;
	}

	public static synchronized float knownYaw() {
		return knownYaw;
	}

	public static synchronized boolean isReleasing() {
		return releasing;
	}

	public static synchronized int size() {
		return line.size();
	}
}
